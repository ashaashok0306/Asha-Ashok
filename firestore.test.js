const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PASSENGER_UID = "passenger_ali_1";
const DRIVER_UID = "driver_bilal_2";
const OTHER_UID = "stranger_zain_3";
const ADMIN_UID = "owner_admin_4";
const ADMIN_EMAIL = "ashaashok030622@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: cannot read or write any Apni Sawari collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate();

  await assertFails(unauthDb.collection("bookings").get());
  await assertFails(unauthDb.collection("fare_configs").get());
  await assertFails(unauthDb.collection("drivers").doc(DRIVER_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      displayName: "Anon",
      email: "a@b.com",
      role: "PASSENGER",
      language: "ENGLISH",
      cityId: "lahore",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Email spoofing & role escalation: unverified admin email and OWNER self-assignment fail", async () => {
  const spoofedDb = testEnv
    .authenticatedContext(OTHER_UID, {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();

  await assertFails(spoofedDb.collection("owner_administration").doc("cfg").get());
  await assertFails(spoofedDb.collection("passengers").get());

  const userDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const ts = pastDate();
  await assertFails(
    userDb.collection("users").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      displayName: "Ali",
      email: "ali@example.com",
      role: "OWNER",
      language: "ENGLISH",
      cityId: "lahore",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    userDb.collection("users").doc(PASSENGER_UID).set({
      id: PASSENGER_UID, // Forbidden @DocumentId key
      userId: PASSENGER_UID,
      displayName: "Ali",
      email: "ali@example.com",
      role: "PASSENGER",
      language: "ENGLISH",
      cityId: "lahore",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Passengers & Drivers: PII isolation and strict KYC self-approval blocking", async () => {
  const ts = pastDate();
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    passengerDb.collection("passengers").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      fullName: "Ali Hassan",
      phone: "0300-5551234",
      city: "Lahore",
      totalRides: 0,
      totalSpentPkr: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Stranger cannot read Passenger PII
  await assertFails(strangerDb.collection("passengers").doc(PASSENGER_UID).get());
  // Passenger cannot inflate ride stats
  await assertFails(
    passengerDb.collection("passengers").doc(PASSENGER_UID).update({
      totalRides: 99,
      updatedAt: pastDate(1000),
    })
  );

  // Driver cannot self-approve or go online before approval
  await assertFails(
    driverDb.collection("drivers").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      fullName: "Bilal Khan",
      city: "Lahore",
      phone: "0321-9991122",
      cnic: "35202-1234567-1",
      licenseNumber: "LHR-9901",
      vehicleType: "RICKSHAW",
      vehicleModel: "Sazgar",
      plateNumber: "LE-2024",
      verificationStatus: "APPROVED",
      rating: 5.0,
      totalTrips: 0,
      earningsPkr: 0,
      online: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid PENDING driver registration succeeds
  await assertSucceeds(
    driverDb.collection("drivers").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      fullName: "Bilal Khan",
      city: "Lahore",
      phone: "0321-9991122",
      cnic: "35202-1234567-1",
      licenseNumber: "LHR-9901",
      vehicleType: "RICKSHAW",
      vehicleModel: "Sazgar",
      plateNumber: "LE-2024",
      verificationStatus: "PENDING",
      rating: 5.0,
      totalTrips: 0,
      earningsPkr: 0,
      online: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Passenger cannot read Driver CNIC/license PII
  await assertFails(passengerDb.collection("drivers").doc(DRIVER_UID).get());

  // Pending driver cannot toggle online = true
  await assertFails(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      online: true,
      updatedAt: pastDate(1000),
    })
  );

  // Owner Admin approves driver, then driver can go online
  await assertSucceeds(
    adminDb.collection("drivers").doc(DRIVER_UID).update({
      verificationStatus: "APPROVED",
      updatedAt: pastDate(900),
    })
  );
  await assertSucceeds(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      online: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Multi-device Booking -> Driver Accept -> Trip Lifecycle -> Rating works and enforces query alignment", async () => {
  const ts = pastDate(15000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("drivers").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      fullName: "Bilal Khan",
      city: "Lahore",
      phone: "0321-9991122",
      cnic: "35202-1234567-1",
      licenseNumber: "LHR-9901",
      vehicleType: "RICKSHAW",
      vehicleModel: "Sazgar",
      plateNumber: "LE-2024",
      verificationStatus: "APPROVED",
      rating: 4.9,
      totalTrips: 0,
      earningsPkr: 0,
      online: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  const bookingId = "booking_101";
  const tripId = "trip_101";

  // Passenger creates booking (no ridePin exposed in bookings)
  await assertSucceeds(
    passengerDb.collection("bookings").doc(bookingId).set({
      passengerUid: PASSENGER_UID,
      passengerName: "Ali Hassan",
      cityId: "lahore",
      pickup: "Liberty Market",
      dropoff: "DHA Phase 5",
      distanceKm: 8.4,
      vehicleType: "RICKSHAW",
      offeredFarePkr: 340,
      paymentMethod: "CASH",
      status: "SEARCHING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unfiltered bookings list query MUST fail; matching city+vehicle filtered queries MUST succeed
  await assertFails(driverDb.collection("bookings").get());
  await assertSucceeds(
    driverDb
      .collection("bookings")
      .where("status", "==", "SEARCHING")
      .where("cityId", "==", "lahore")
      .where("vehicleType", "==", "RICKSHAW")
      .get()
  );
  await assertSucceeds(
    passengerDb.collection("bookings").where("passengerUid", "==", PASSENGER_UID).get()
  );

  // Driver atomically accepts booking & creates trip in a batch
  const batch = driverDb.batch();
  batch.set(driverDb.collection("trips").doc(tripId), {
    bookingId,
    passengerUid: PASSENGER_UID,
    passengerName: "Ali Hassan",
    driverUid: DRIVER_UID,
    driverName: "Bilal Khan",
    driverPlate: "LE-2024",
    driverRating: 4.9,
    cityId: "lahore",
    pickup: "Liberty Market",
    dropoff: "DHA Phase 5",
    distanceKm: 8.4,
    vehicleType: "RICKSHAW",
    agreedFarePkr: 340,
    paymentMethod: "CASH",
    ridePin: "4829",
    status: "DRIVER_ASSIGNED",
    ratingGiven: 0,
    createdAt: pastDate(4000),
    updatedAt: pastDate(4000),
  });
  batch.update(driverDb.collection("bookings").doc(bookingId), {
    status: "DRIVER_ASSIGNED",
    driverUid: DRIVER_UID,
    driverName: "Bilal Khan",
    driverPlate: "LE-2024",
    driverRating: 4.9,
    tripId,
    updatedAt: pastDate(4000),
  });
  await assertSucceeds(batch.commit());

  // Stranger cannot read Trip (protects 4-digit ridePin)
  await assertFails(strangerDb.collection("trips").doc(tripId).get());

  // State shortcutting (DRIVER_ASSIGNED -> COMPLETED directly) MUST fail
  await assertFails(
    driverDb.collection("trips").doc(tripId).update({
      status: "COMPLETED",
      updatedAt: pastDate(2000),
    })
  );

  // Valid forward transitions succeed
  await assertSucceeds(
    driverDb.collection("trips").doc(tripId).update({
      status: "DRIVER_ARRIVED",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    driverDb.collection("trips").doc(tripId).update({
      status: "IN_PROGRESS",
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    driverDb.collection("trips").doc(tripId).update({
      status: "COMPLETED",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal locking: driver cannot re-open COMPLETED trip
  await assertFails(
    driverDb.collection("trips").doc(tripId).update({
      status: "IN_PROGRESS",
      updatedAt: pastDate(500),
    })
  );

  // Passenger submits star rating once
  await assertSucceeds(
    passengerDb.collection("trips").doc(tripId).update({
      ratingGiven: 5,
      updatedAt: pastDate(400),
    })
  );
});

test("Financial collections & OwnerAdministration: clients cannot forge wallets, ledgers, or transactions", async () => {
  const ts = pastDate();
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  await assertFails(
    passengerDb.collection("wallets").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      role: "PASSENGER",
      availableBalancePkr: 99999,
      pendingBalancePkr: 0,
      currency: "PKR",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    driverDb.collection("transactions").doc("tx_fake").set({
      userId: DRIVER_UID,
      titleEn: "Fake",
      titleUr: "جعلی",
      amountPkr: 5000,
      credit: true,
      methodLabel: "FAKE",
      createdAt: ts,
    })
  );

  await assertFails(
    driverDb.collection("commission_ledger").doc("comm_1").set({
      tripId: "t1",
      driverUid: DRIVER_UID,
      passengerUid: PASSENGER_UID,
      grossFarePkr: 100,
      commissionRate: 0.1,
      commissionPkr: 10,
      netDriverPkr: 90,
      createdAt: ts,
    })
  );

  // Driver can create REQUESTED withdrawal, cannot mark APPROVED/PAID
  await assertSucceeds(
    driverDb.collection("withdrawals").doc("w_1").set({
      userId: DRIVER_UID,
      role: "DRIVER",
      amountPkr: 500,
      methodLabel: "Easypaisa",
      accountReference: "0321-9991122",
      status: "REQUESTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    driverDb.collection("withdrawals").doc("w_1").update({
      status: "PAID",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    adminDb.collection("withdrawals").doc("w_1").update({
      status: "APPROVED",
      updatedAt: pastDate(300),
    })
  );

  // Public users cannot access owner_administration or edit fare_configs
  await assertFails(passengerDb.collection("owner_administration").doc("main").get());
  await assertFails(
    driverDb.collection("fare_configs").doc("BIKE").set({
      vehicleType: "BIKE",
      baseFarePkr: 999,
      perKmPkr: 99,
      minFarePkr: 999,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("fare_configs").doc("BIKE").set({
      vehicleType: "BIKE",
      baseFarePkr: 60,
      perKmPkr: 18,
      minFarePkr: 90,
      updatedAt: ts,
    })
  );
  await assertSucceeds(passengerDb.collection("fare_configs").doc("BIKE").get());
});

test("Driver city/vehicle/online matching & double-accept race condition prevention", async () => {
  const ts = pastDate(20000);
  const DRIVER_MATCH_2 = "driver_match_2";
  const DRIVER_WRONG_CITY = "driver_karachi_3";
  const DRIVER_WRONG_VEHICLE = "driver_bike_4";
  const DRIVER_OFFLINE = "driver_offline_5";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const baseDriver = {
      fullName: "Test Driver",
      phone: "0300-1112233",
      cnic: "35202-1111111-1",
      licenseNumber: "LHR-1000",
      vehicleModel: "Vehicle",
      plateNumber: "LE-1000",
      verificationStatus: "APPROVED",
      rating: 4.8,
      totalTrips: 0,
      earningsPkr: 0,
      createdAt: ts,
      updatedAt: ts,
    };
    await db.collection("drivers").doc(DRIVER_UID).set({
      ...baseDriver,
      userId: DRIVER_UID,
      city: "Lahore",
      cityId: "lahore",
      vehicleType: "RICKSHAW",
      online: true,
    });
    await db.collection("drivers").doc(DRIVER_MATCH_2).set({
      ...baseDriver,
      userId: DRIVER_MATCH_2,
      city: "Lahore",
      cityId: "lahore",
      vehicleType: "RICKSHAW",
      online: true,
    });
    await db.collection("drivers").doc(DRIVER_WRONG_CITY).set({
      ...baseDriver,
      userId: DRIVER_WRONG_CITY,
      city: "Karachi",
      cityId: "karachi",
      vehicleType: "RICKSHAW",
      online: true,
    });
    await db.collection("drivers").doc(DRIVER_WRONG_VEHICLE).set({
      ...baseDriver,
      userId: DRIVER_WRONG_VEHICLE,
      city: "Lahore",
      cityId: "lahore",
      vehicleType: "BIKE",
      online: true,
    });
    await db.collection("drivers").doc(DRIVER_OFFLINE).set({
      ...baseDriver,
      userId: DRIVER_OFFLINE,
      city: "Lahore",
      cityId: "lahore",
      vehicleType: "RICKSHAW",
      online: false,
    });
  });

  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driver1Db = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const driver2Db = testEnv.authenticatedContext(DRIVER_MATCH_2).firestore();
  const wrongCityDb = testEnv.authenticatedContext(DRIVER_WRONG_CITY).firestore();
  const wrongVehicleDb = testEnv.authenticatedContext(DRIVER_WRONG_VEHICLE).firestore();
  const offlineDb = testEnv.authenticatedContext(DRIVER_OFFLINE).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  const bookingId = "booking_match_201";
  await assertSucceeds(
    passengerDb.collection("bookings").doc(bookingId).set({
      passengerUid: PASSENGER_UID,
      passengerName: "Ali Hassan",
      cityId: "lahore",
      pickup: "Liberty Market",
      dropoff: "DHA Phase 5",
      distanceKm: 8.4,
      vehicleType: "RICKSHAW",
      offeredFarePkr: 340,
      paymentMethod: "CASH",
      status: "SEARCHING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Matching approved online driver can read booking; wrong city, wrong vehicle, offline, or unapproved CANNOT
  await assertSucceeds(driver1Db.collection("bookings").doc(bookingId).get());
  await assertFails(wrongCityDb.collection("bookings").doc(bookingId).get());
  await assertFails(wrongVehicleDb.collection("bookings").doc(bookingId).get());
  await assertFails(offlineDb.collection("bookings").doc(bookingId).get());
  await assertFails(strangerDb.collection("bookings").doc(bookingId).get());
  await assertFails(
    strangerDb.collection("bookings").where("status", "==", "SEARCHING").get()
  );

  // Wrong-city / wrong-vehicle / offline drivers CANNOT counter-offer
  await assertFails(
    wrongCityDb.collection("fare_offers").doc("offer_bad_city").set({
      bookingId,
      passengerUid: PASSENGER_UID,
      driverUid: DRIVER_WRONG_CITY,
      driverName: "Karachi Driver",
      driverPlate: "KHI-1",
      driverRating: 4.8,
      proposedFarePkr: 370,
      status: "PENDING",
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );
  await assertFails(
    wrongVehicleDb.collection("fare_offers").doc("offer_bad_veh").set({
      bookingId,
      passengerUid: PASSENGER_UID,
      driverUid: DRIVER_WRONG_VEHICLE,
      driverName: "Bike Driver",
      driverPlate: "LE-2",
      driverRating: 4.8,
      proposedFarePkr: 370,
      status: "PENDING",
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );
  await assertFails(
    offlineDb.collection("fare_offers").doc("offer_offline").set({
      bookingId,
      passengerUid: PASSENGER_UID,
      driverUid: DRIVER_OFFLINE,
      driverName: "Offline Driver",
      driverPlate: "LE-3",
      driverRating: 4.8,
      proposedFarePkr: 370,
      status: "PENDING",
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );

  // Driver 2 creates a counter-offer; Passenger rejects it
  await assertSucceeds(
    driver2Db.collection("fare_offers").doc("offer_valid_2").set({
      bookingId,
      passengerUid: PASSENGER_UID,
      driverUid: DRIVER_MATCH_2,
      driverName: "Driver Two",
      driverPlate: "LE-222",
      driverRating: 4.8,
      proposedFarePkr: 370,
      status: "PENDING",
      createdAt: pastDate(3500),
      updatedAt: pastDate(3500),
    })
  );
  await assertSucceeds(
    passengerDb.collection("fare_offers").doc("offer_valid_2").update({
      status: "REJECTED",
      updatedAt: pastDate(3000),
    })
  );

  // Driver 1 atomically accepts booking
  const batch1 = driver1Db.batch();
  batch1.set(driver1Db.collection("trips").doc("trip_201_a"), {
    bookingId,
    passengerUid: PASSENGER_UID,
    passengerName: "Ali Hassan",
    driverUid: DRIVER_UID,
    driverName: "Bilal Khan",
    driverPlate: "LE-2024",
    driverRating: 4.8,
    cityId: "lahore",
    pickup: "Liberty Market",
    dropoff: "DHA Phase 5",
    distanceKm: 8.4,
    vehicleType: "RICKSHAW",
    agreedFarePkr: 340,
    paymentMethod: "CASH",
    ridePin: "5182",
    status: "DRIVER_ASSIGNED",
    ratingGiven: 0,
    createdAt: pastDate(2500),
    updatedAt: pastDate(2500),
  });
  batch1.update(driver1Db.collection("bookings").doc(bookingId), {
    status: "DRIVER_ASSIGNED",
    driverUid: DRIVER_UID,
    driverName: "Bilal Khan",
    driverPlate: "LE-2024",
    driverRating: 4.8,
    tripId: "trip_201_a",
    updatedAt: pastDate(2500),
  });
  await assertSucceeds(batch1.commit());

  // Second matching driver trying to accept the already-assigned booking MUST FAIL (no double-assign)
  const batch2 = driver2Db.batch();
  batch2.set(driver2Db.collection("trips").doc("trip_201_b"), {
    bookingId,
    passengerUid: PASSENGER_UID,
    passengerName: "Ali Hassan",
    driverUid: DRIVER_MATCH_2,
    driverName: "Driver Two",
    driverPlate: "LE-222",
    driverRating: 4.8,
    cityId: "lahore",
    pickup: "Liberty Market",
    dropoff: "DHA Phase 5",
    distanceKm: 8.4,
    vehicleType: "RICKSHAW",
    agreedFarePkr: 340,
    paymentMethod: "CASH",
    ridePin: "9999",
    status: "DRIVER_ASSIGNED",
    ratingGiven: 0,
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  });
  batch2.update(driver2Db.collection("bookings").doc(bookingId), {
    status: "DRIVER_ASSIGNED",
    driverUid: DRIVER_MATCH_2,
    driverName: "Driver Two",
    driverPlate: "LE-222",
    driverRating: 4.8,
    tripId: "trip_201_b",
    updatedAt: pastDate(2000),
  });
  await assertFails(batch2.commit());
});

test("FCM token sync: user can update own fcmToken on /users/{uid} and cannot overwrite another user's token", async () => {
  const ts = pastDate(5000);
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      displayName: "Ali Hassan",
      email: "ali@example.com",
      role: "PASSENGER",
      language: "URDU",
      cityId: "lahore",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).update({
      fcmToken: "fcm_token_sample_1234567890",
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    strangerDb.collection("users").doc(PASSENGER_UID).update({
      fcmToken: "hijacked_token",
      updatedAt: pastDate(500),
    })
  );
});

test("Owner Admin provisioning: primary owner can provision & revoke secondary admins, inactive admins lose access", async () => {
  const ts = pastDate(5000);
  const DELEGATED_UID = "delegated_owner_5";
  const primaryAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const delegatedDb = testEnv.authenticatedContext(DELEGATED_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  // Stranger cannot self-provision into /admins
  await assertFails(
    strangerDb.collection("admins").doc(OTHER_UID).set({
      uid: OTHER_UID,
      email: "stranger@example.com",
      displayName: "Fake Owner",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Primary owner provisions delegated admin
  await assertSucceeds(
    primaryAdminDb.collection("admins").doc(DELEGATED_UID).set({
      uid: DELEGATED_UID,
      email: "coowner@example.com",
      displayName: "Co-Owner",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(delegatedDb.collection("admins").get());

  // Deactivating delegated admin immediately revokes admin privileges
  await assertSucceeds(
    primaryAdminDb.collection("admins").doc(DELEGATED_UID).update({
      active: false,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(delegatedDb.collection("admins").get());
});

test("Driver withdrawals & Owner payout review: min Rs.100, own list only, and admin-only PAID status", async () => {
  const ts = pastDate(5000);
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  // Amount below Rs. 100 must fail
  await assertFails(
    driverDb.collection("withdrawals").doc("w_small").set({
      userId: DRIVER_UID,
      role: "DRIVER",
      amountPkr: 50,
      methodLabel: "JazzCash",
      accountReference: "0300-1234567",
      status: "REQUESTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Driver cannot submit directly as PAID
  await assertFails(
    driverDb.collection("withdrawals").doc("w_forged_paid").set({
      userId: DRIVER_UID,
      role: "DRIVER",
      amountPkr: 500,
      methodLabel: "JazzCash",
      accountReference: "0300-1234567",
      status: "PAID",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid driver withdrawal request succeeds
  await assertSucceeds(
    driverDb.collection("withdrawals").doc("w_valid_1").set({
      userId: DRIVER_UID,
      role: "DRIVER",
      amountPkr: 750,
      methodLabel: "JazzCash",
      accountReference: "0300-1234567",
      status: "REQUESTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Driver can query own withdrawals; stranger cannot read or query driver withdrawals
  await assertSucceeds(driverDb.collection("withdrawals").where("userId", "==", DRIVER_UID).get());
  await assertFails(strangerDb.collection("withdrawals").doc("w_valid_1").get());
  await assertFails(strangerDb.collection("withdrawals").where("userId", "==", DRIVER_UID).get());

  // Admin can list all withdrawals and mark APPROVED -> PAID, but cannot tamper with amountPkr
  await assertSucceeds(adminDb.collection("withdrawals").get());
  await assertFails(
    adminDb.collection("withdrawals").doc("w_valid_1").update({
      amountPkr: 9999,
      status: "PAID",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("withdrawals").doc("w_valid_1").update({
      status: "PAID",
      updatedAt: pastDate(1000),
    })
  );
});

test("Daily cash commission settlement: blocked driver cannot go online or accept rides, cannot self-verify, and Admin verify unlocks", async () => {
  const ts = pastDate(10000);
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("drivers").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      fullName: "Bilal Khan",
      city: "Lahore",
      cityId: "lahore",
      phone: "0321-9991122",
      cnic: "35202-1234567-1",
      licenseNumber: "LHR-9901",
      vehicleType: "RICKSHAW",
      vehicleModel: "Sazgar",
      plateNumber: "LE-2024",
      verificationStatus: "APPROVED",
      rating: 4.9,
      totalTrips: 4,
      earningsPkr: 900,
      online: false,
      settlementBlocked: true,
      outstandingCommissionPkr: 100,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("bookings").doc("booking_locked_test").set({
      passengerUid: PASSENGER_UID,
      passengerName: "Ali Hassan",
      cityId: "lahore",
      pickup: "Liberty Market",
      dropoff: "DHA Phase 5",
      distanceKm: 5.0,
      vehicleType: "RICKSHAW",
      offeredFarePkr: 300,
      paymentMethod: "CASH",
      status: "SEARCHING",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("daily_settlements").doc(`${DRIVER_UID}_2026-11-24`).set({
      driverUid: DRIVER_UID,
      driverName: "Bilal Khan",
      driverPlate: "LE-2024",
      operatingDate: "2026-11-24",
      completedRidesCount: 2,
      totalCashCollectedPkr: 1000,
      totalDigitalPaymentsPkr: 0,
      totalCommissionOwedPkr: 100,
      preDeductedDigitalCommissionPkr: 0,
      cashCommissionOwedPkr: 100,
      verifiedPaidPkr: 0,
      remainingPayablePkr: 100,
      status: "DUE",
      settlementBlocked: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Blocked driver CANNOT toggle online or read/accept SEARCHING bookings or forge settlement/self-unlock
  await assertFails(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      online: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      settlementBlocked: false,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(driverDb.collection("bookings").doc("booking_locked_test").get());

  // Driver cannot write to daily_settlements directly
  await assertFails(
    driverDb.collection("daily_settlements").doc(`${DRIVER_UID}_2026-11-24`).update({
      remainingPayablePkr: 0,
      status: "SETTLED",
      settlementBlocked: false,
      updatedAt: pastDate(1000),
    })
  );

  // Driver CANNOT self-approve a commission payment as VERIFIED
  await assertFails(
    driverDb.collection("commission_payments").doc("pay_forged_1").set({
      paymentId: "pay_forged_1",
      driverUid: DRIVER_UID,
      driverName: "Bilal Khan",
      driverPlate: "LE-2024",
      operatingDate: "2026-11-24",
      amountPkr: 100,
      method: "JAZZCASH",
      referenceNumber: "TID-998877",
      idempotencyKey: "idem_key_12345678",
      status: "VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Driver CAN submit PENDING_VERIFICATION commission proof
  await assertSucceeds(
    driverDb.collection("commission_payments").doc("pay_valid_1").set({
      paymentId: "pay_valid_1",
      driverUid: DRIVER_UID,
      driverName: "Bilal Khan",
      driverPlate: "LE-2024",
      operatingDate: "2026-11-24",
      amountPkr: 100,
      method: "JAZZCASH",
      referenceNumber: "TID-998877",
      idempotencyKey: "idem_valid_12345678",
      status: "PENDING_VERIFICATION",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Stranger cannot read or update driver's payment proof
  await assertFails(strangerDb.collection("commission_payments").doc("pay_valid_1").get());
  await assertFails(
    strangerDb.collection("commission_payments").doc("pay_valid_1").update({
      status: "VERIFIED",
      updatedAt: pastDate(500),
    })
  );

  // Admin verifies payment, updates daily_settlement, credits wallet, and unlocks driver
  await assertSucceeds(
    adminDb.collection("commission_payments").doc("pay_valid_1").update({
      status: "VERIFIED",
      reviewedByUid: ADMIN_UID,
      reviewedAt: pastDate(500),
      adminNote: "Verified JazzCash TID-998877",
      updatedAt: pastDate(500),
    })
  );
  // Once VERIFIED, terminal immutability blocks re-editing or tampering with verified payment
  await assertFails(
    adminDb.collection("commission_payments").doc("pay_valid_1").update({
      status: "REJECTED",
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(
    adminDb.collection("daily_settlements").doc(`${DRIVER_UID}_2026-11-24`).update({
      verifiedPaidPkr: 100,
      remainingPayablePkr: 0,
      status: "SETTLED",
      settlementBlocked: false,
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    adminDb.collection("drivers").doc(DRIVER_UID).update({
      settlementBlocked: false,
      outstandingCommissionPkr: 0,
      updatedAt: pastDate(400),
    })
  );

  // Unlocked driver can now go online and inspect open booking
  await assertSucceeds(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      online: true,
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(driverDb.collection("bookings").doc("booking_locked_test").get());
});

test("AC_SEDAN and FAMILY_VAN vehicle categories pass Firestore rules while unknown categories fail", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    adminDb.collection("fare_configs").doc("AC_SEDAN").set({
      vehicleType: "AC_SEDAN",
      baseFarePkr: 260,
      perKmPkr: 62,
      minFarePkr: 380,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("fare_configs").doc("FAMILY_VAN").set({
      vehicleType: "FAMILY_VAN",
      baseFarePkr: 340,
      perKmPkr: 75,
      minFarePkr: 480,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    passengerDb.collection("bookings").doc("booking_van_1").set({
      passengerUid: PASSENGER_UID,
      passengerName: "Family Rider",
      cityId: "lahore",
      pickup: "Model Town",
      dropoff: "Lahore Railway Station",
      distanceKm: 7.5,
      vehicleType: "FAMILY_VAN",
      offeredFarePkr: 850,
      paymentMethod: "CASH",
      status: "SEARCHING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    passengerDb.collection("bookings").doc("booking_bad_vehicle").set({
      passengerUid: PASSENGER_UID,
      passengerName: "Bad Vehicle",
      cityId: "lahore",
      pickup: "Model Town",
      dropoff: "Mall Road",
      distanceKm: 5.0,
      vehicleType: "HELICOPTER",
      offeredFarePkr: 1500,
      paymentMethod: "CASH",
      status: "SEARCHING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Driver profile photo, vehicle model/photo, and private phone obey Firestore security rules", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const ts = pastDate(5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("drivers").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      fullName: "Imran Driver",
      city: "Lahore",
      cityId: "lahore",
      phone: "0300-7778899",
      cnic: "35202-7778899-1",
      licenseNumber: "LHR-5511",
      vehicleType: "SEDAN",
      vehicleModel: "Toyota Corolla 2020",
      plateNumber: "LEC-7788",
      driverPhotoUrl: "https://example.com/imran.jpg",
      photoUri: "file:///data/user/0/com.aistudio.apnisawari.pkrtst/files/picked_media/vehicle.jpg",
      verificationStatus: "APPROVED",
      rating: 4.9,
      totalTrips: 3,
      earningsPkr: 2400,
      online: true,
      settlementBlocked: false,
      outstandingCommissionPkr: 0,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("bookings").doc("booking_photo_test").set({
      passengerUid: PASSENGER_UID,
      passengerName: "Ayesha",
      cityId: "lahore",
      pickup: "Gulberg",
      dropoff: "Airport",
      distanceKm: 11.0,
      vehicleType: "SEDAN",
      offeredFarePkr: 900,
      paymentMethod: "CASH",
      status: "SEARCHING",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Driver CAN submit a counter-offer including private driverPhone + vehicleModel + photos
  await assertSucceeds(
    driverDb.collection("fare_offers").doc("offer_photo_test").set({
      bookingId: "booking_photo_test",
      passengerUid: PASSENGER_UID,
      driverUid: DRIVER_UID,
      driverName: "Imran Driver",
      driverPlate: "LEC-7788",
      driverPhone: "0300-7778899",
      driverVehicleModel: "Toyota Corolla 2020",
      driverPhotoUrl: "https://example.com/imran.jpg",
      driverVehiclePhotoUri: "file:///vehicle.jpg",
      driverRating: 4.9,
      proposedFarePkr: 950,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Driver CANNOT expose driverPhone directly on public bookings doc
  await assertFails(
    driverDb.collection("bookings").doc("booking_photo_test").update({
      status: "DRIVER_ASSIGNED",
      driverUid: DRIVER_UID,
      driverName: "Imran Driver",
      driverPlate: "LEC-7788",
      driverPhone: "0300-7778899",
      driverRating: 4.9,
      tripId: "trip_photo_test",
      updatedAt: pastDate(1000),
    })
  );

  // Driver CAN create private trip record with driverPhone + vehicleModel + photos and accept booking without phone
  await assertSucceeds(
    driverDb.collection("trips").doc("trip_photo_test").set({
      bookingId: "booking_photo_test",
      passengerUid: PASSENGER_UID,
      passengerName: "Ayesha",
      driverUid: DRIVER_UID,
      driverName: "Imran Driver",
      driverPlate: "LEC-7788",
      driverPhone: "0300-7778899",
      driverVehicleModel: "Toyota Corolla 2020",
      driverPhotoUrl: "https://example.com/imran.jpg",
      driverVehiclePhotoUri: "file:///vehicle.jpg",
      driverRating: 4.9,
      cityId: "lahore",
      pickup: "Gulberg",
      dropoff: "Airport",
      distanceKm: 11.0,
      vehicleType: "SEDAN",
      agreedFarePkr: 900,
      paymentMethod: "CASH",
      ridePin: "4821",
      status: "DRIVER_ASSIGNED",
      ratingGiven: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    driverDb.collection("bookings").doc("booking_photo_test").update({
      status: "DRIVER_ASSIGNED",
      driverUid: DRIVER_UID,
      driverName: "Imran Driver",
      driverPlate: "LEC-7788",
      driverVehicleModel: "Toyota Corolla 2020",
      driverPhotoUrl: "https://example.com/imran.jpg",
      driverVehiclePhotoUri: "file:///vehicle.jpg",
      driverRating: 4.9,
      tripId: "trip_photo_test",
      updatedAt: pastDate(1000),
    })
  );

  // Passenger can reject the counter-offer cleanly
  await assertSucceeds(
    passengerDb.collection("fare_offers").doc("offer_photo_test").update({
      status: "REJECTED",
      updatedAt: pastDate(500),
    })
  );
});




