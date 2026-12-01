import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { HttpsError, onCall } from "firebase-functions/v2/https";
import { onDocumentCreated, onDocumentUpdated } from "firebase-functions/v2/firestore";
import { onSchedule } from "firebase-functions/v2/scheduler";

initializeApp();

// Target the named Firestore database provisioned for Apni Sawari
const DATABASE_ID = "ai-studio-android-apnisawa-6826f5ab-04dd-4931-8b50-0ba1f4437a58";
const db = getFirestore(DATABASE_ID);
const COMMISSION_RATE = 0.10;
const BOOTSTRAPPED_ADMIN_EMAIL = "ashaashok030622@gmail.com";
const PKT_TIMEZONE = "Asia/Karachi";
const SETTLEMENT_METHODS = ["JAZZCASH", "EASYPAISA", "BANK_TRANSFER", "OWNER_CASH"] as const;

function getKarachiDateKey(date: Date = new Date()): string {
  return new Intl.DateTimeFormat("en-CA", {
    timeZone: PKT_TIMEZONE,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(date);
}

function settlementDocId(driverUid: string, operatingDate: string): string {
  return `${driverUid}_${operatingDate}`;
}

function normalizeCityId(rawCity: unknown): string {
  const lower = String(rawCity ?? "").trim().toLowerCase();
  if (lower.includes("karachi")) return "karachi";
  if (lower.includes("islamabad")) return "islamabad";
  return "lahore";
}

async function assertAdmin(uid: string, email?: string, emailVerified?: boolean): Promise<void> {
  if (emailVerified && email === BOOTSTRAPPED_ADMIN_EMAIL) return;
  const adminSnap = await db.collection("admins").doc(uid).get();
  if (!adminSnap.exists || adminSnap.data()?.active !== true) {
    throw new HttpsError("permission-denied", "Owner admin privileges required.");
  }
}

async function resolvePrimaryOwnerUid(): Promise<string | null> {
  const activeAdminsSnap = await db.collection("admins").where("active", "==", true).limit(1).get();
  if (!activeAdminsSnap.empty) {
    return activeAdminsSnap.docs[0].id;
  }
  const ownerUserSnap = await db
    .collection("users")
    .where("email", "==", BOOTSTRAPPED_ADMIN_EMAIL)
    .limit(1)
    .get();
  return ownerUserSnap.empty ? null : ownerUserSnap.docs[0].id;
}

async function fetchUserTokens(uids: string[]): Promise<Array<{ uid: string; token: string }>> {
  const uniqueUids = Array.from(new Set(uids.filter((u) => typeof u === "string" && u.length > 0)));
  if (uniqueUids.length === 0) return [];
  const snaps = await Promise.all(uniqueUids.map((uid) => db.collection("users").doc(uid).get()));
  const pairs: Array<{ uid: string; token: string }> = [];
  for (const snap of snaps) {
    const token = snap.data()?.fcmToken;
    if (typeof token === "string" && token.length > 0) {
      pairs.push({ uid: snap.id, token });
    }
  }
  return pairs;
}

async function sendNotificationToUsers(
  uids: string[],
  title: string,
  body: string,
  data: Record<string, string>
): Promise<void> {
  const targets = await fetchUserTokens(uids);
  if (targets.length === 0) return;

  const response = await getMessaging().sendEachForMulticast({
    tokens: targets.map((t) => t.token),
    notification: { title, body },
    android: {
      priority: "high",
      notification: {
        channelId: "apni_sawari_rides",
        sound: "default",
      },
    },
    data,
  });

  // Clean up stale/unregistered FCM tokens
  const cleanupTasks: Promise<unknown>[] = [];
  response.responses.forEach((res, idx) => {
    const code = res.error?.code;
    if (
      !res.success &&
      (code === "messaging/registration-token-not-registered" ||
        code === "messaging/invalid-registration-token")
    ) {
      cleanupTasks.push(
        db
          .collection("users")
          .doc(targets[idx].uid)
          .update({ fcmToken: FieldValue.delete(), updatedAt: FieldValue.serverTimestamp() })
          .catch(() => undefined)
      );
    }
  });
  if (cleanupTasks.length > 0) {
    await Promise.all(cleanupTasks);
  }
}

/**
 * Idempotent server-side atomic 10% commission settlement & wallet ledger posting.
 * Safe to invoke from both `onTripUpdatedSettlement` trigger and `completeTripWithSettlement` callable;
 * `commission_ledger/{tripId}` prevents any duplicate credit.
 */
async function settleTripCommissionAtomic(
  tripId: string,
  expectedDriverUid?: string
): Promise<{ alreadySettled: boolean }> {
  const tripRef = db.collection("trips").doc(tripId);
  const commissionRef = db.collection("commission_ledger").doc(tripId);
  const primaryOwnerUid = await resolvePrimaryOwnerUid();
  let alreadySettled = false;

  await db.runTransaction(async (tx) => {
    const [tripSnap, existingLedgerSnap] = await Promise.all([
      tx.get(tripRef),
      tx.get(commissionRef),
    ]);
    if (existingLedgerSnap.exists) {
      alreadySettled = true;
      return;
    }

    const trip = tripSnap.data();
    if (!trip) throw new HttpsError("not-found", "Trip not found.");
    if (expectedDriverUid && trip.driverUid !== expectedDriverUid) {
      throw new HttpsError("permission-denied", "Only assigned driver can complete trip.");
    }
    if (trip.status !== "IN_PROGRESS" && trip.status !== "COMPLETED") {
      throw new HttpsError("failed-precondition", "Trip must be IN_PROGRESS or COMPLETED.");
    }

    const grossFare = Number(trip.agreedFarePkr);
    const commissionPkr = Math.round(grossFare * COMMISSION_RATE);
    const netDriverPkr = grossFare - commissionPkr;
    const operatingDate = getKarachiDateKey();
    const now = FieldValue.serverTimestamp();

    const driverRef = db.collection("drivers").doc(trip.driverUid);
    const passengerRef = db.collection("passengers").doc(trip.passengerUid);
    const driverWalletRef = db.collection("wallets").doc(trip.driverUid);
    const passengerWalletRef = db.collection("wallets").doc(trip.passengerUid);
    const driverTxRef = db.collection("transactions").doc();
    const summaryRef = db.collection("owner_administration").doc("commission_summary");
    const dailyRef = db
      .collection("daily_settlements")
      .doc(settlementDocId(String(trip.driverUid), operatingDate));

    const [paxWalletSnap, dailySnap, driverSnap] = await Promise.all([
      trip.paymentMethod === "DEMO_WALLET" ? tx.get(passengerWalletRef) : Promise.resolve(null),
      tx.get(dailyRef),
      tx.get(driverRef),
    ]);

    const paxBal = paxWalletSnap && paxWalletSnap.exists ? Number(paxWalletSnap.data()?.balancePkr ?? 0) : 0;
    const commissionAlreadyDeducted =
      trip.paymentMethod === "DEMO_WALLET" && paxWalletSnap !== null && paxWalletSnap.exists && paxBal >= grossFare;
    const cashCollectedDelta = commissionAlreadyDeducted ? 0 : grossFare;
    const digitalCollectedDelta = commissionAlreadyDeducted ? grossFare : 0;
    const owedCommissionDelta = commissionAlreadyDeducted ? 0 : commissionPkr;
    const preDeductedDelta = commissionAlreadyDeducted ? commissionPkr : 0;

    if (trip.status !== "COMPLETED") {
      tx.update(tripRef, { status: "COMPLETED", updatedAt: now });
    }
    tx.update(driverRef, {
      totalTrips: FieldValue.increment(1),
      earningsPkr: FieldValue.increment(netDriverPkr),
      outstandingCommissionPkr: FieldValue.increment(owedCommissionDelta),
      updatedAt: now,
    });
    tx.set(
      passengerRef,
      {
        totalRides: FieldValue.increment(1),
        totalSpentPkr: FieldValue.increment(grossFare),
        updatedAt: now,
      },
      { merge: true }
    );
    tx.set(
      driverWalletRef,
      {
        userId: trip.driverUid,
        role: "DRIVER",
        balancePkr: FieldValue.increment(netDriverPkr),
        currency: "PKR",
        updatedAt: now,
      },
      { merge: true }
    );

    if (commissionAlreadyDeducted && paxWalletSnap) {
      tx.update(passengerWalletRef, {
        balancePkr: FieldValue.increment(-grossFare),
        updatedAt: now,
      });
      tx.set(db.collection("transactions").doc(), {
        userId: trip.passengerUid,
        tripId,
        titleEn: `Ride Payment: ${trip.pickup} → ${trip.dropoff}`,
        titleUr: `سفر کی ادائیگی: ${trip.pickup} ← ${trip.dropoff}`,
        amountPkr: grossFare,
        credit: false,
        methodLabel: trip.paymentMethod,
        createdAt: now,
      });
    }

    const prevDaily = dailySnap.exists ? dailySnap.data() : null;
    const prevVerifiedPaid = Number(prevDaily?.verifiedPaidPkr ?? 0);
    const nextCashCommissionOwed = Number(prevDaily?.cashCommissionOwedPkr ?? 0) + owedCommissionDelta;
    const nextRemaining = Math.max(0, nextCashCommissionOwed - prevVerifiedPaid);
    const driverData = driverSnap.data();

    tx.set(dailyRef, {
      driverUid: String(trip.driverUid),
      driverName: String(driverData?.fullName ?? trip.driverName ?? "Driver"),
      driverPlate: String(driverData?.plateNumber ?? trip.driverPlate ?? "PK"),
      operatingDate,
      completedRidesCount: Number(prevDaily?.completedRidesCount ?? 0) + 1,
      totalCashCollectedPkr: Number(prevDaily?.totalCashCollectedPkr ?? 0) + cashCollectedDelta,
      totalDigitalPaymentsPkr: Number(prevDaily?.totalDigitalPaymentsPkr ?? 0) + digitalCollectedDelta,
      totalCommissionOwedPkr: Number(prevDaily?.totalCommissionOwedPkr ?? 0) + commissionPkr,
      preDeductedDigitalCommissionPkr: Number(prevDaily?.preDeductedDigitalCommissionPkr ?? 0) + preDeductedDelta,
      cashCommissionOwedPkr: nextCashCommissionOwed,
      verifiedPaidPkr: prevVerifiedPaid,
      remainingPayablePkr: nextRemaining,
      status: nextRemaining === 0 ? "SETTLED" : String(prevDaily?.status ?? "OPEN") === "SETTLED" ? "OPEN" : String(prevDaily?.status ?? "OPEN"),
      settlementBlocked: Boolean(prevDaily?.settlementBlocked ?? false),
      createdAt: prevDaily?.createdAt ?? now,
      updatedAt: now,
    });

    tx.set(commissionRef, {
      tripId,
      driverUid: trip.driverUid,
      passengerUid: trip.passengerUid,
      grossFarePkr: grossFare,
      commissionRate: COMMISSION_RATE,
      commissionPkr,
      netDriverPkr,
      paymentMethod: String(trip.paymentMethod ?? "CASH"),
      operatingDate,
      commissionAlreadyDeducted,
      owedCommissionPkr: owedCommissionDelta,
      createdAt: now,
    });
    tx.set(driverTxRef, {
      userId: trip.driverUid,
      tripId,
      titleEn: `Trip Net Earning (90%): ${trip.pickup} → ${trip.dropoff}`,
      titleUr: `سفر کی خالص آمدنی (90%): ${trip.pickup} ← ${trip.dropoff}`,
      amountPkr: netDriverPkr,
      credit: true,
      methodLabel: trip.paymentMethod,
      createdAt: now,
    });
    tx.set(
      summaryRef,
      {
        configKey: "commission_summary",
        commissionRate: COMMISSION_RATE,
        grossRevenuePkr: FieldValue.increment(grossFare),
        commissionTotalPkr: FieldValue.increment(commissionPkr),
        netDriverPayoutsPkr: FieldValue.increment(netDriverPkr),
        completedTripsCount: FieldValue.increment(1),
        updatedAt: now,
      },
      { merge: true }
    );

    // Only credit Owner wallet immediately when the platform pre-deducted commission from a digital wallet ride.
    // Cash ride 10% commissions are credited to the Owner wallet when the driver's daily settlement payment is verified.
    if (primaryOwnerUid && commissionAlreadyDeducted && commissionPkr > 0) {
      const ownerWalletRef = db.collection("wallets").doc(primaryOwnerUid);
      const ownerTxRef = db.collection("transactions").doc();
      tx.set(
        ownerWalletRef,
        {
          userId: primaryOwnerUid,
          role: "OWNER",
          balancePkr: FieldValue.increment(commissionPkr),
          currency: "PKR",
          updatedAt: now,
        },
        { merge: true }
      );
      tx.set(ownerTxRef, {
        userId: primaryOwnerUid,
        tripId,
        titleEn: `Commission 10% (Digital) • ${trip.pickup} → ${trip.dropoff}`,
        titleUr: `کمیشن 10% (ڈیجیٹل) • ${trip.pickup} ← ${trip.dropoff}`,
        amountPkr: commissionPkr,
        credit: true,
        methodLabel: "COMMISSION_DIGITAL",
        createdAt: now,
      });
    }
  });

  return { alreadySettled };
}

/**
 * 1. Push notification ONLY to eligible approved online drivers in the SAME city & vehicle category.
 */
export const onBookingCreatedNotifyDrivers = onDocumentCreated(
  { document: "bookings/{bookingId}", database: DATABASE_ID },
  async (event) => {
    const booking = event.data?.data();
    if (!booking || booking.status !== "SEARCHING") return;

    const targetCityId = normalizeCityId(booking.cityId);
    const driversSnap = await db
      .collection("drivers")
      .where("cityId", "==", targetCityId)
      .where("vehicleType", "==", booking.vehicleType)
      .where("verificationStatus", "==", "APPROVED")
      .where("online", "==", true)
      .limit(50)
      .get();

    const eligibleUids = driversSnap.docs
      .map((d) => d.id)
      .filter((uid) => uid !== booking.passengerUid);

    await sendNotificationToUsers(
      eligibleUids,
      "New Apni Sawari Ride Request • نئی سواری درخواست",
      `${booking.pickup} → ${booking.dropoff} • Rs. ${booking.offeredFarePkr}`,
      {
        eventType: "BOOKING_CREATED",
        bookingId: event.params.bookingId,
        cityId: targetCityId,
        vehicleType: String(booking.vehicleType),
      }
    );
  }
);

/**
 * 2. Push notification when a SEARCHING booking is cancelled.
 */
export const onBookingCancelledNotify = onDocumentUpdated(
  { document: "bookings/{bookingId}", database: DATABASE_ID },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after || before.status === after.status) return;
    if (after.status !== "CANCELLED") return;

    const offerSnap = await db
      .collection("fare_offers")
      .where("bookingId", "==", event.params.bookingId)
      .get();

    const targetUids = [
      String(after.passengerUid ?? ""),
      String(after.driverUid ?? ""),
      ...offerSnap.docs.map((d) => String(d.data()?.driverUid ?? "")),
    ];

    await sendNotificationToUsers(
      targetUids,
      "Booking Cancelled • بکنگ منسوخ",
      `${after.pickup} → ${after.dropoff} was cancelled.`,
      {
        eventType: "BOOKING_CANCELLED",
        bookingId: event.params.bookingId,
        status: "CANCELLED",
      }
    );
  }
);

/**
 * 3. Push notification to Passenger when a driver sends a fare counter-offer.
 */
export const onFareOfferCreatedNotifyPassenger = onDocumentCreated(
  { document: "fare_offers/{offerId}", database: DATABASE_ID },
  async (event) => {
    const offer = event.data?.data();
    if (!offer || offer.status !== "PENDING") return;

    await sendNotificationToUsers(
      [String(offer.passengerUid)],
      "Driver Fare Counter-Offer • ڈرائیور کی جوابی پیشکش",
      `${offer.driverName} offered Rs. ${offer.proposedFarePkr}`,
      {
        eventType: "COUNTER_OFFER_CREATED",
        offerId: event.params.offerId,
        bookingId: String(offer.bookingId),
        proposedFarePkr: String(offer.proposedFarePkr),
      }
    );
  }
);

/**
 * 4. Push notification to Driver when passenger accepts or rejects a counter-offer.
 */
export const onFareOfferRespondedNotifyDriver = onDocumentUpdated(
  { document: "fare_offers/{offerId}", database: DATABASE_ID },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after || before.status === after.status) return;
    if (after.status !== "ACCEPTED" && after.status !== "REJECTED") return;

    const accepted = after.status === "ACCEPTED";
    await sendNotificationToUsers(
      [String(after.driverUid)],
      accepted
        ? "Counter-Offer Accepted! • پیشکش قبول ہو گئی"
        : "Counter-Offer Declined • پیشکش مسترد",
      accepted
        ? `Passenger accepted Rs. ${after.proposedFarePkr}. Open Driver Requests to proceed.`
        : `Passenger declined your Rs. ${after.proposedFarePkr} offer.`,
      {
        eventType: accepted ? "COUNTER_OFFER_ACCEPTED" : "COUNTER_OFFER_REJECTED",
        offerId: event.params.offerId,
        bookingId: String(after.bookingId),
        status: String(after.status),
      }
    );
  }
);

/**
 * 5. Push notification to Passenger & Driver immediately when booking is accepted (trip created).
 */
export const onTripCreatedNotifyAccept = onDocumentCreated(
  { document: "trips/{tripId}", database: DATABASE_ID },
  async (event) => {
    const trip = event.data?.data();
    if (!trip) return;

    await sendNotificationToUsers(
      [String(trip.passengerUid), String(trip.driverUid)],
      "Ride Confirmed • سواری قبول ہو گئی",
      `${trip.driverName} (${trip.driverPlate}) • ${trip.pickup} → ${trip.dropoff} • Rs. ${trip.agreedFarePkr}`,
      {
        eventType: "TRIP_ACCEPTED",
        tripId: event.params.tripId,
        bookingId: String(trip.bookingId ?? ""),
        status: String(trip.status ?? "DRIVER_ASSIGNED"),
      }
    );
  }
);

/**
 * 6. Push notification on Trip status transitions + automatic idempotent 10% commission settlement on COMPLETED.
 */
export const onTripUpdatedNotifyParticipants = onDocumentUpdated(
  { document: "trips/{tripId}", database: DATABASE_ID },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after || before.status === after.status) return;

    if (after.status === "COMPLETED") {
      await settleTripCommissionAtomic(event.params.tripId);
    }

    const status = String(after.status);
    let title = `Ride Status: ${status}`;
    if (status === "DRIVER_ARRIVED") {
      title = "Driver Arrived • ڈرائیور پہنچ گیا";
    } else if (status === "IN_PROGRESS") {
      title = "Trip Started • سفر شروع ہو گیا";
    } else if (status === "COMPLETED") {
      title = "Trip Completed • سفر مکمل ہو گیا";
    } else if (status === "CANCELLED") {
      title = "Trip Cancelled • سفر منسوخ ہو گیا";
    }

    await sendNotificationToUsers(
      [String(after.passengerUid), String(after.driverUid)],
      title,
      `${after.pickup} → ${after.dropoff} (Rs. ${after.agreedFarePkr})`,
      {
        eventType: "TRIP_STATUS_UPDATED",
        tripId: event.params.tripId,
        status,
      }
    );
  }
);

/**
 * 7. Server-side atomic booking acceptance + strict city/vehicle eligibility + 4-digit ride PIN creation.
 */
export const acceptBookingServer = onCall({ enforceAppCheck: true }, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Google Sign-In required.");

  const { bookingId, agreedFarePkr } = request.data as { bookingId: string; agreedFarePkr?: number };
  if (!bookingId) throw new HttpsError("invalid-argument", "bookingId is required.");

  const driverRef = db.collection("drivers").doc(uid);
  const bookingRef = db.collection("bookings").doc(bookingId);
  const tripRef = db.collection("trips").doc();
  const todayDate = getKarachiDateKey();

  const priorSettlementsSnap = await db
    .collection("daily_settlements")
    .where("driverUid", "==", uid)
    .get();
  const hasOverdueSettlement = priorSettlementsSnap.docs.some((d) => {
    const s = d.data();
    return String(s.operatingDate ?? "") < todayDate && Number(s.remainingPayablePkr ?? 0) > 0;
  });

  await db.runTransaction(async (tx) => {
    const [drvSnap, bookSnap] = await Promise.all([tx.get(driverRef), tx.get(bookingRef)]);
    const driver = drvSnap.data();
    const booking = bookSnap.data();

    if (!driver || driver.verificationStatus !== "APPROVED") {
      throw new HttpsError("permission-denied", "Approved driver account required.");
    }
    if (driver.settlementBlocked === true || hasOverdueSettlement) {
      throw new HttpsError(
        "failed-precondition",
        "Previous operating day cash commission settlement required before accepting new rides."
      );
    }
    if (!driver.online) {
      throw new HttpsError("failed-precondition", "Driver must be online to accept bookings.");
    }
    if (!booking || booking.status !== "SEARCHING") {
      throw new HttpsError("failed-precondition", "Booking was already assigned or cancelled.");
    }
    const driverCityId = driver.cityId ? normalizeCityId(driver.cityId) : normalizeCityId(driver.city);
    if (driverCityId !== booking.cityId || driver.vehicleType !== booking.vehicleType) {
      throw new HttpsError("permission-denied", "Booking city or vehicle category does not match driver.");
    }

    const finalFare =
      typeof agreedFarePkr === "number" && agreedFarePkr >= 50 ? agreedFarePkr : booking.offeredFarePkr;
    const ridePin = String(Math.floor(1000 + Math.random() * 9000));
    const now = FieldValue.serverTimestamp();

    tx.set(tripRef, {
      bookingId,
      passengerUid: booking.passengerUid,
      passengerName: booking.passengerName,
      driverUid: uid,
      driverName: driver.fullName,
      driverPlate: driver.plateNumber,
      driverRating: driver.rating ?? 4.9,
      cityId: booking.cityId,
      pickup: booking.pickup,
      dropoff: booking.dropoff,
      distanceKm: booking.distanceKm,
      vehicleType: booking.vehicleType,
      agreedFarePkr: finalFare,
      paymentMethod: booking.paymentMethod,
      ridePin,
      status: "DRIVER_ASSIGNED",
      ratingGiven: 0,
      createdAt: now,
      updatedAt: now,
    });

    tx.update(bookingRef, {
      status: "DRIVER_ASSIGNED",
      driverUid: uid,
      driverName: driver.fullName,
      driverPlate: driver.plateNumber,
      driverRating: driver.rating ?? 4.9,
      tripId: tripRef.id,
      offeredFarePkr: finalFare,
      updatedAt: now,
    });
  });

  return { tripId: tripRef.id };
});

/**
 * 8. Server-side Ride PIN verification to start trip.
 */
export const verifyRidePinAndStart = onCall({ enforceAppCheck: true }, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Authentication required.");

  const { tripId, pin } = request.data as { tripId: string; pin: string };
  const tripRef = db.collection("trips").doc(tripId);

  await db.runTransaction(async (tx) => {
    const tripSnap = await tx.get(tripRef);
    const trip = tripSnap.data();
    if (!trip) throw new HttpsError("not-found", "Trip not found.");
    if (trip.driverUid !== uid) throw new HttpsError("permission-denied", "Only assigned driver can start trip.");
    if (trip.status !== "DRIVER_ARRIVED") throw new HttpsError("failed-precondition", "Driver must arrive first.");
    if (String(pin).trim() !== String(trip.ridePin)) {
      throw new HttpsError("invalid-argument", "Invalid 4-digit ride PIN.");
    }
    tx.update(tripRef, {
      status: "IN_PROGRESS",
      updatedAt: FieldValue.serverTimestamp(),
    });
  });

  return { status: "IN_PROGRESS" };
});

/**
 * 9. Server-side trip completion callable (shares idempotent atomic 10% commission settlement).
 */
export const completeTripWithSettlement = onCall({ enforceAppCheck: true }, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Authentication required.");

  const { tripId } = request.data as { tripId: string };
  if (!tripId) throw new HttpsError("invalid-argument", "tripId is required.");

  await settleTripCommissionAtomic(tripId, uid);
  return { status: "COMPLETED" };
});

/**
 * 10. Owner Admin withdrawal approval/payout processing.
 */
export const processWithdrawalAdmin = onCall({ enforceAppCheck: true }, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Authentication required.");
  await assertAdmin(uid, request.auth?.token.email, request.auth?.token.email_verified);

  const { withdrawalId, nextStatus } = request.data as {
    withdrawalId: string;
    nextStatus: "APPROVED" | "PAID" | "REJECTED";
  };
  if (!["APPROVED", "PAID", "REJECTED"].includes(nextStatus)) {
    throw new HttpsError("invalid-argument", "Invalid withdrawal status.");
  }

  const wRef = db.collection("withdrawals").doc(withdrawalId);
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(wRef);
    const w = snap.data();
    if (!w) throw new HttpsError("not-found", "Withdrawal request not found.");
    const now = FieldValue.serverTimestamp();
    if (nextStatus === "PAID" && w.status !== "PAID") {
      const walletRef = db.collection("wallets").doc(w.userId);
      const walletSnap = await tx.get(walletRef);
      const balance = Number(walletSnap.data()?.balancePkr ?? 0);
      if (balance < w.amountPkr) throw new HttpsError("failed-precondition", "Insufficient wallet balance.");
      tx.update(walletRef, { balancePkr: FieldValue.increment(-w.amountPkr), updatedAt: now });
      tx.set(db.collection("transactions").doc(), {
        userId: w.userId,
        titleEn: `Withdrawal (${w.methodLabel})`,
        titleUr: `رقم نکلوانا (${w.methodLabel})`,
        amountPkr: w.amountPkr,
        credit: false,
        methodLabel: w.methodLabel,
        createdAt: now,
      });
    }
    tx.update(wRef, { status: nextStatus, updatedAt: now });
  });

  return { withdrawalId, status: nextStatus };
});

/**
 * 11. Daily Midnight Rollover (00:05 Asia/Karachi): locks drivers who owe prior-day cash commission.
 */
export const finalizeDailyCommissionSettlements = onSchedule(
  { schedule: "5 0 * * *", timeZone: PKT_TIMEZONE },
  async () => {
    const todayDate = getKarachiDateKey();
    const unsettledSnap = await db
      .collection("daily_settlements")
      .where("remainingPayablePkr", ">", 0)
      .get();

    const overdueByDriver = new Map<string, number>();
    const batch = db.batch();
    const now = FieldValue.serverTimestamp();

    for (const doc of unsettledSnap.docs) {
      const s = doc.data();
      const opDate = String(s.operatingDate ?? "");
      const remaining = Number(s.remainingPayablePkr ?? 0);
      if (opDate < todayDate && remaining > 0 && s.status !== "SETTLED" && s.status !== "WAIVED") {
        const driverUid = String(s.driverUid);
        overdueByDriver.set(driverUid, (overdueByDriver.get(driverUid) ?? 0) + remaining);
        batch.update(doc.ref, {
          status: s.status === "DISPUTED" ? "DISPUTED" : "DUE",
          settlementBlocked: true,
          updatedAt: now,
        });
      }
    }

    for (const [driverUid, totalOverdue] of overdueByDriver.entries()) {
      batch.update(db.collection("drivers").doc(driverUid), {
        settlementBlocked: true,
        online: false,
        outstandingCommissionPkr: totalOverdue,
        updatedAt: now,
      });
    }

    await batch.commit();

    if (overdueByDriver.size > 0) {
      await Promise.all(
        Array.from(overdueByDriver.entries()).map(([driverUid, amt]) =>
          sendNotificationToUsers(
            [driverUid],
            "Daily Commission Due • روزانہ کمیشن باقی ہے",
            `Settle Rs. ${amt} cash commission to unlock ride acceptance.`,
            { eventType: "COMMISSION_SETTLEMENT_DUE", amountPkr: String(amt) }
          )
        )
      );
    }
  }
);

/**
 * 12. Driver commission settlement proof submission (with duplicate-reference & overpayment checks).
 */
export const submitCommissionPaymentServer = onCall({ enforceAppCheck: true }, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Authentication required.");

  const {
    paymentId,
    operatingDate,
    amountPkr,
    method,
    referenceNumber,
    proofUri,
    driverNote,
    idempotencyKey,
  } = request.data as {
    paymentId: string;
    operatingDate: string;
    amountPkr: number;
    method: string;
    referenceNumber: string;
    proofUri?: string;
    driverNote?: string;
    idempotencyKey: string;
  };

  if (!paymentId || !operatingDate || !idempotencyKey) {
    throw new HttpsError("invalid-argument", "paymentId, operatingDate, and idempotencyKey are required.");
  }
  if (!SETTLEMENT_METHODS.includes(method as (typeof SETTLEMENT_METHODS)[number])) {
    throw new HttpsError("invalid-argument", "Unsupported settlement method.");
  }
  const cleanRef = String(referenceNumber ?? "").trim();
  if (cleanRef.length < 3 || amountPkr < 1) {
    throw new HttpsError("invalid-argument", "Valid amount and reference number required.");
  }

  // Idempotency & duplicate reference protection
  const existingPaymentsSnap = await db
    .collection("commission_payments")
    .where("driverUid", "==", uid)
    .get();
  for (const doc of existingPaymentsSnap.docs) {
    const p = doc.data();
    if (p.idempotencyKey === idempotencyKey || doc.id === paymentId) {
      return { paymentId: doc.id, status: p.status, duplicate: true };
    }
    if (
      String(p.referenceNumber ?? "").trim().toUpperCase() === cleanRef.toUpperCase() &&
      String(p.method) === method &&
      String(p.status) !== "REJECTED"
    ) {
      throw new HttpsError("already-exists", "Duplicate transaction reference already submitted.");
    }
  }

  const driverSnap = await db.collection("drivers").doc(uid).get();
  const driver = driverSnap.data();
  if (!driver) throw new HttpsError("failed-precondition", "Driver profile required.");

  const settlementRef = db.collection("daily_settlements").doc(settlementDocId(uid, operatingDate));
  const settlementSnap = await settlementRef.get();
  const remaining = Number(settlementSnap.data()?.remainingPayablePkr ?? 0);
  if (settlementSnap.exists && amountPkr > remaining) {
    throw new HttpsError("failed-precondition", "Payment exceeds remaining payable commission.");
  }

  const now = FieldValue.serverTimestamp();
  const paymentRef = db.collection("commission_payments").doc(paymentId);
  await paymentRef.set({
    paymentId,
    driverUid: uid,
    driverName: String(driver.fullName ?? "Driver"),
    driverPlate: String(driver.plateNumber ?? "PK"),
    operatingDate,
    amountPkr: Math.round(amountPkr),
    method,
    referenceNumber: cleanRef,
    ...(proofUri ? { proofUri: String(proofUri).slice(0, 500) } : {}),
    ...(driverNote ? { driverNote: String(driverNote).slice(0, 240) } : {}),
    idempotencyKey,
    status: "PENDING_VERIFICATION",
    createdAt: now,
    updatedAt: now,
  });

  if (settlementSnap.exists && settlementSnap.data()?.status !== "SETTLED") {
    await settlementRef.update({ status: "PENDING_VERIFICATION", updatedAt: now });
  }

  const ownerUid = await resolvePrimaryOwnerUid();
  if (ownerUid) {
    await sendNotificationToUsers(
      [ownerUid],
      "Commission Proof Submitted • کمیشن رسید موصول",
      `${driver.fullName} submitted Rs. ${amountPkr} (${method}) for ${operatingDate}.`,
      { eventType: "COMMISSION_PROOF_SUBMITTED", paymentId, driverUid: uid }
    );
  }

  return { paymentId, status: "PENDING_VERIFICATION" };
});

async function finalizeVerifiedCommissionPaymentAtomic(
  paymentId: string,
  reviewerUid: string,
  nextStatus: "VERIFIED" | "DISPUTED" | "REJECTED",
  adminNote?: string
): Promise<void> {
  const paymentRef = db.collection("commission_payments").doc(paymentId);
  const ownerUid = await resolvePrimaryOwnerUid();
  const todayDate = getKarachiDateKey();
  let notifiedDriverUid = "";
  let driverUnlocked = false;
  let paymentAmount = 0;

  await db.runTransaction(async (tx) => {
    const paySnap = await tx.get(paymentRef);
    const payment = paySnap.data();
    if (!payment) throw new HttpsError("not-found", "Commission payment not found.");
    if (payment.status === "VERIFIED") return; // Terminal idempotency guard

    const driverUid = String(payment.driverUid);
    const operatingDate = String(payment.operatingDate);
    paymentAmount = Number(payment.amountPkr ?? 0);
    notifiedDriverUid = driverUid;

    const settlementRef = db
      .collection("daily_settlements")
      .doc(settlementDocId(driverUid, operatingDate));
    const driverRef = db.collection("drivers").doc(driverUid);
    const allDriverSettlementsSnap = await tx.get(
      db.collection("daily_settlements").where("driverUid", "==", driverUid)
    );
    const driverSnap = await tx.get(driverRef);
    const now = FieldValue.serverTimestamp();

    if (nextStatus === "VERIFIED") {
      let totalRemainingAcrossDays = 0;
      let previousDaysRemaining = 0;
      let targetSettlementData: FirebaseFirestore.DocumentData | null = null;

      for (const sDoc of allDriverSettlementsSnap.docs) {
        const sData = sDoc.data();
        const opDate = String(sData.operatingDate ?? "");
        const cashOwed = Number(sData.cashCommissionOwedPkr ?? 0);
        const prevPaid = Number(sData.verifiedPaidPkr ?? 0);
        if (opDate === operatingDate) {
          targetSettlementData = sData;
          const nextPaid = prevPaid + paymentAmount;
          const nextRem = Math.max(0, cashOwed - nextPaid);
          totalRemainingAcrossDays += nextRem;
          if (opDate < todayDate) previousDaysRemaining += nextRem;
        } else {
          const rem = Number(sData.remainingPayablePkr ?? 0);
          totalRemainingAcrossDays += rem;
          if (opDate < todayDate) previousDaysRemaining += rem;
        }
      }

      const nextVerifiedPaid = Number(targetSettlementData?.verifiedPaidPkr ?? 0) + paymentAmount;
      const cashOwed = Number(targetSettlementData?.cashCommissionOwedPkr ?? paymentAmount);
      const nextRemaining = Math.max(0, cashOwed - nextVerifiedPaid);
      const shouldUnlock = previousDaysRemaining === 0;
      driverUnlocked = shouldUnlock;

      if (targetSettlementData) {
        tx.update(settlementRef, {
          verifiedPaidPkr: nextVerifiedPaid,
          remainingPayablePkr: nextRemaining,
          status: nextRemaining === 0 ? "SETTLED" : "DUE",
          settlementBlocked: !shouldUnlock && nextRemaining > 0 && operatingDate < todayDate,
          updatedAt: now,
        });
      }

      if (driverSnap.exists) {
        tx.update(driverRef, {
          settlementBlocked: !shouldUnlock,
          outstandingCommissionPkr: totalRemainingAcrossDays,
          updatedAt: now,
        });
      }

      if (ownerUid && paymentAmount > 0) {
        const ownerWalletRef = db.collection("wallets").doc(ownerUid);
        const ownerTxRef = db.collection("transactions").doc(`comm_settle_${paymentId}`);
        tx.set(
          ownerWalletRef,
          {
            userId: ownerUid,
            role: "OWNER",
            balancePkr: FieldValue.increment(paymentAmount),
            currency: "PKR",
            updatedAt: now,
          },
          { merge: true }
        );
        tx.set(ownerTxRef, {
          userId: ownerUid,
          paymentId,
          titleEn: `Commission Settled (${payment.method}) • ${payment.driverName} (${operatingDate})`,
          titleUr: `کمیشن وصول (${payment.method}) • ${payment.driverName} (${operatingDate})`,
          amountPkr: paymentAmount,
          credit: true,
          methodLabel: String(payment.method),
          createdAt: now,
        });
      }
    } else if (nextStatus === "DISPUTED") {
      tx.set(
        settlementRef,
        {
          status: "DISPUTED",
          updatedAt: now,
        },
        { merge: true }
      );
    }

    tx.update(paymentRef, {
      status: nextStatus,
      ...(adminNote ? { adminNote: adminNote.slice(0, 240) } : {}),
      reviewedByUid: reviewerUid,
      reviewedAt: now,
      updatedAt: now,
    });
  });

  if (notifiedDriverUid) {
    const title =
      nextStatus === "VERIFIED"
        ? driverUnlocked
          ? "Commission Verified • Ride Acceptance Unlocked"
          : "Commission Payment Verified • کمیشن تصدیق شدہ"
        : nextStatus === "DISPUTED"
        ? "Commission Proof Disputed • کمیشن پر اعتراض"
        : "Commission Proof Rejected • کمیشن مسترد";
    const body =
      nextStatus === "VERIFIED"
        ? `Rs. ${paymentAmount} verified.`
        : adminNote || "Please review and resubmit payment proof.";
    await sendNotificationToUsers([notifiedDriverUid], title, body, {
      eventType: "COMMISSION_PAYMENT_REVIEWED",
      paymentId,
      status: nextStatus,
    });
  }
}

export const reviewCommissionPaymentAdmin = onCall({ enforceAppCheck: true }, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Authentication required.");
  await assertAdmin(uid, request.auth?.token.email, request.auth?.token.email_verified);

  const { paymentId, nextStatus, adminNote } = request.data as {
    paymentId: string;
    nextStatus: "VERIFIED" | "DISPUTED" | "REJECTED";
    adminNote?: string;
  };
  if (!paymentId || !["VERIFIED", "DISPUTED", "REJECTED"].includes(nextStatus)) {
    throw new HttpsError("invalid-argument", "Invalid commission review arguments.");
  }

  await finalizeVerifiedCommissionPaymentAtomic(paymentId, uid, nextStatus, adminNote);
  return { paymentId, status: nextStatus };
});

export const onCommissionPaymentUpdatedTrigger = onDocumentUpdated(
  { document: "commission_payments/{paymentId}", database: DATABASE_ID },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after || before.status === after.status) return;
    if (after.status === "VERIFIED" && before.status !== "VERIFIED") {
      // Idempotent guard inside transactions ledger prevents double-credit if already processed via callable/Admin client
      const txRef = db.collection("transactions").doc(`comm_settle_${event.params.paymentId}`);
      const existingTx = await txRef.get();
      if (!existingTx.exists) {
        await finalizeVerifiedCommissionPaymentAtomic(
          event.params.paymentId,
          String(after.reviewedByUid ?? "system"),
          "VERIFIED",
          typeof after.adminNote === "string" ? after.adminNote : undefined
        );
      }
    }
  }
);

/**
 * 13. Google Play Account & Data Deletion callable (removes user PII while preserving immutable audit ledgers).
 */
export const deleteMyAccountServer = onCall({ enforceAppCheck: true }, async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Google Sign-In required.");

  const batch = db.batch();
  batch.delete(db.collection("users").doc(uid));
  batch.delete(db.collection("passengers").doc(uid));
  batch.delete(db.collection("drivers").doc(uid));

  const vehiclesSnap = await db.collection("vehicles").where("driverUid", "==", uid).get();
  vehiclesSnap.docs.forEach((doc) => batch.delete(doc.ref));

  await batch.commit();
  await getAuth().deleteUser(uid);
  return { deletedUid: uid };
});
