package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.DriverEntity
import com.example.data.local.FareConfigEntity
import com.example.data.local.OwnerWalletTransactionEntity
import com.example.data.local.PassengerEntity
import com.example.data.local.RideEntity
import com.example.data.local.WalletTransactionEntity
import com.example.model.AppLanguage
import com.example.model.CommissionPaymentItem
import com.example.model.CommissionPaymentStatus
import com.example.model.DailyDriverSettlementSummary
import com.example.model.DailySettlementRecordSnapshot
import com.example.model.DailySettlementStatus
import com.example.model.PakistanCities
import com.example.model.PakistanTime
import com.example.model.PaymentMethod
import com.example.model.RideStatus
import com.example.model.SettlementPaymentMethod
import com.example.model.SettlementRideFact
import com.example.model.UserRole
import com.example.model.VehicleType
import com.example.model.VerificationStatus
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Real-time Cloud Firestore repository synchronized 1:1 with /firestore.rules.
 * Always connects to the provisioned enterprise database via R.string.firestore_database_id.
 */
class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)),
        auth = FirebaseAuth.getInstance()
    )

    companion object {
        private const val TAG = "FirestoreRepository"
        private const val BOOTSTRAPPED_ADMIN_EMAIL = "ashaashok030622@gmail.com"
    }

    // Bidirectional collision-free ID registry for projecting Firestore String IDs into existing UI entities
    private val nextNumericId = AtomicLong(10_000L)
    private val docIdToStableLong = ConcurrentHashMap<String, Long>()
    private val stableLongToDocId = ConcurrentHashMap<Long, String>()

    fun stableLongFor(kind: String, docId: String): Long {
        val composite = "$kind:$docId"
        return docIdToStableLong.computeIfAbsent(composite) {
            val id = nextNumericId.getAndIncrement()
            stableLongToDocId[id] = docId
            id
        }
    }

    fun docIdFor(stableLong: Long): String? = stableLongToDocId[stableLong]

    fun isTransientError(error: Throwable?): Boolean {
        var cur: Throwable? = error
        while (cur != null) {
            if (cur is IOException) return true
            if (cur is FirebaseFirestoreException) {
                return cur.code in setOf(
                    FirebaseFirestoreException.Code.UNAVAILABLE,
                    FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                    FirebaseFirestoreException.Code.ABORTED,
                    FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
                )
            }
            cur = cur.cause
        }
        return false
    }

    private fun currentUid(): String? = auth.currentUser?.uid

    fun normalizeCityId(rawCity: String): String {
        val lower = rawCity.trim().lowercase()
        return when {
            lower.contains("karachi") -> "karachi"
            lower.contains("islamabad") -> "islamabad"
            lower.contains("lahore") -> "lahore"
            else -> PakistanCities.all.firstOrNull {
                it.id == lower || it.nameEn.equals(rawCity.trim(), true)
            }?.id ?: "lahore"
        }
    }

    // -----------------------------------------------------------------------
    // User Identity Sync
    // -----------------------------------------------------------------------
    suspend fun ensureUserAccount(
        user: FirebaseUser,
        role: UserRole,
        language: AppLanguage,
        cityId: String
    ): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val ref = db.collection("users").document(user.uid)
            val snap = ref.get().await()
            val safeRole = if (role == UserRole.DRIVER) "DRIVER" else "PASSENGER"
            val safeLang = if (language == AppLanguage.URDU) "URDU" else "ENGLISH"
            val safeCity = normalizeCityId(cityId)
            val displayName = (user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "Apni Sawari User").take(100)
            val email = (user.email ?: "").take(150)

            if (!snap.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", user.uid)
                    put("displayName", displayName)
                    put("email", email)
                    put("role", safeRole)
                    put("language", safeLang)
                    put("cityId", safeCity)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "displayName" to displayName,
                    "role" to safeRole,
                    "language" to safeLang,
                    "cityId" to safeCity,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "ensureUserAccount failed for $path", e)
            Result.failure(e)
        }
    }

    suspend fun updateUserFcmToken(uid: String, token: String): Result<Unit> {
        val cleanToken = token.trim()
        if (cleanToken.isEmpty() || cleanToken.length > 512) return Result.success(Unit)
        return try {
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "fcmToken" to cleanToken,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "updateUserFcmToken skipped: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun syncCurrentFcmToken(uid: String) {
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (!token.isNullOrBlank()) {
                updateUserFcmToken(uid, token)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "FCM token retrieval deferred: ${e.message}")
        }
    }

    sealed class AccountDeleteOutcome {
        data object Success : AccountDeleteOutcome()
        data object RequiresRecentLogin : AccountDeleteOutcome()
        data class Failed(val reason: String?) : AccountDeleteOutcome()
    }

    suspend fun deleteCurrentAccount(user: FirebaseUser): AccountDeleteOutcome {
        return try {
            runCatching {
                db.collection("users").document(user.uid).delete().await()
            }
            user.delete().await()
            AccountDeleteOutcome.Success
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseAuthRecentLoginRequiredException) {
            AccountDeleteOutcome.RequiresRecentLogin
        } catch (e: Exception) {
            Log.e(TAG, "deleteCurrentAccount failed", e)
            AccountDeleteOutcome.Failed(e.localizedMessage)
        }
    }

    // -----------------------------------------------------------------------
    // Passenger Profile & Observations
    // -----------------------------------------------------------------------
    fun observeMyPassengerProfile(uid: String): Flow<PassengerEntity?> = callbackFlow {
        val path = "passengers/$uid"
        val reg = db.collection("passengers").document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val doc = snap?.toObject(PassengerProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                trySend(doc?.takeIf { snap.exists() }?.toEntity())
            }
        awaitClose { reg.remove() }
    }

    suspend fun savePassengerProfile(
        uid: String,
        fullName: String,
        phone: String,
        city: String
    ): Result<Unit> {
        val path = "passengers/$uid"
        return try {
            val ref = db.collection("passengers").document(uid)
            val snap = ref.get().await()
            val cleanName = fullName.trim().take(100)
            val cleanPhone = phone.trim().take(30)
            val cleanCity = city.trim().ifBlank { "Lahore" }.take(50)
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "city" to cleanCity,
                    "totalRides" to 0,
                    "totalSpentPkr" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "city" to cleanCity,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    fun observePassengerBookings(uid: String): Flow<List<BookingRequestDoc>> = callbackFlow {
        val reg = db.collection("bookings")
            .whereEqualTo("passengerUid", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(BookingRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                }?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observePassengerTrips(uid: String): Flow<List<TripRecordDoc>> = callbackFlow {
        val reg = db.collection("trips")
            .whereEqualTo("passengerUid", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(TripRecordDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                }?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observePassengerFareOffers(uid: String): Flow<List<FareOfferDoc>> = callbackFlow {
        val reg = db.collection("fare_offers")
            .whereEqualTo("passengerUid", uid)
            .whereEqualTo("status", "PENDING")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(FareOfferDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                }?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createBooking(
        uid: String,
        passengerName: String,
        cityId: String,
        pickup: String,
        dropoff: String,
        distanceKm: Double,
        vehicleType: VehicleType,
        offeredFarePkr: Int,
        paymentMethod: PaymentMethod
    ): Result<String> {
        val docRef = db.collection("bookings").document()
        val path = "bookings/${docRef.id}"
        return try {
            val safeDistance = distanceKm.coerceIn(0.5, 500.0)
            val safeFare = offeredFarePkr.coerceIn(50, 100_000)
            val doc = BookingRequestDoc(
                passengerUid = uid,
                passengerName = passengerName.trim().ifBlank { "Passenger" }.take(100),
                cityId = normalizeCityId(cityId),
                pickup = pickup.trim().take(160),
                dropoff = dropoff.trim().take(160),
                distanceKm = safeDistance,
                vehicleType = vehicleType.id,
                offeredFarePkr = safeFare,
                paymentMethod = paymentMethod.code,
                status = RideStatus.SEARCHING.code
            )
            docRef.set(doc.toCreateMap()).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.CREATE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    suspend fun cancelBooking(bookingId: String): Result<Unit> {
        val path = "bookings/$bookingId"
        return try {
            db.collection("bookings").document(bookingId)
                .update(
                    mapOf(
                        "status" to RideStatus.CANCELLED.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    suspend fun cancelActiveTrip(tripId: String): Result<Unit> {
        val path = "trips/$tripId"
        return try {
            db.collection("trips").document(tripId)
                .update(
                    mapOf(
                        "status" to RideStatus.CANCELLED.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    suspend fun acceptCounterOffer(offer: FareOfferDoc): Result<String> {
        val bookingRef = db.collection("bookings").document(offer.bookingId)
        val offerRef = db.collection("fare_offers").document(offer.id)
        val tripRef = db.collection("trips").document()
        val path = "trips/${tripRef.id}"
        return try {
            val ridePin = (1000 + Random.nextInt(9000)).toString()
            db.runTransaction { transaction ->
                val bookingSnap = transaction.get(bookingRef)
                val offerSnap = transaction.get(offerRef)
                val booking = bookingSnap.toObject(BookingRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Booking no longer exists")
                if (booking.status != RideStatus.SEARCHING.code) {
                    throw IllegalStateException("Booking already assigned or closed")
                }
                if (offerSnap.getString("status") != "PENDING") {
                    throw IllegalStateException("Offer is no longer pending")
                }
                val tripDoc = TripRecordDoc(
                    bookingId = booking.id,
                    passengerUid = booking.passengerUid,
                    passengerName = booking.passengerName,
                    driverUid = offer.driverUid,
                    driverName = offer.driverName,
                    driverPlate = offer.driverPlate,
                    driverPhone = offer.driverPhone,
                    driverVehicleModel = offer.driverVehicleModel,
                    driverPhotoUrl = offer.driverPhotoUrl,
                    driverVehiclePhotoUri = offer.driverVehiclePhotoUri,
                    driverRating = offer.driverRating.coerceIn(1.0, 5.0),
                    cityId = booking.cityId,
                    pickup = booking.pickup,
                    dropoff = booking.dropoff,
                    distanceKm = booking.distanceKm,
                    vehicleType = booking.vehicleType,
                    agreedFarePkr = offer.proposedFarePkr.coerceIn(50, 100_000),
                    paymentMethod = booking.paymentMethod,
                    ridePin = ridePin,
                    status = RideStatus.DRIVER_ASSIGNED.code,
                    ratingGiven = 0
                )
                transaction.set(tripRef, tripDoc.toCreateMap())
                val bookingUpdates = buildMap<String, Any> {
                    put("status", RideStatus.DRIVER_ASSIGNED.code)
                    put("driverUid", offer.driverUid)
                    put("driverName", offer.driverName)
                    put("driverPlate", offer.driverPlate)
                    if (!offer.driverVehicleModel.isNullOrBlank()) {
                        put("driverVehicleModel", offer.driverVehicleModel.trim().take(80))
                    }
                    if (!offer.driverPhotoUrl.isNullOrBlank()) {
                        put("driverPhotoUrl", offer.driverPhotoUrl.trim().take(500))
                    }
                    if (!offer.driverVehiclePhotoUri.isNullOrBlank()) {
                        put("driverVehiclePhotoUri", offer.driverVehiclePhotoUri.trim().take(500))
                    }
                    put("driverRating", offer.driverRating.coerceIn(1.0, 5.0))
                    put("tripId", tripRef.id)
                    put("offeredFarePkr", offer.proposedFarePkr.coerceIn(50, 100_000))
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                transaction.update(bookingRef, bookingUpdates)
                transaction.update(
                    offerRef,
                    mapOf(
                        "status" to "ACCEPTED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(tripRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    suspend fun rejectCounterOffer(offerId: String): Result<Unit> {
        val path = "fare_offers/$offerId"
        return try {
            db.collection("fare_offers").document(offerId)
                .update(
                    mapOf(
                        "status" to "REJECTED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    suspend fun rateCompletedTrip(tripId: String, stars: Int): Result<Unit> {
        val path = "trips/$tripId"
        return try {
            val safeStars = stars.coerceIn(1, 5)
            db.collection("trips").document(tripId)
                .update(
                    mapOf(
                        "ratingGiven" to safeStars,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    // -----------------------------------------------------------------------
    // Driver Operations & Observations
    // -----------------------------------------------------------------------
    fun observeMyDriverProfile(uid: String): Flow<DriverEntity?> = callbackFlow {
        val reg = db.collection("drivers").document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val doc = snap?.toObject(DriverProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                trySend(doc?.takeIf { snap.exists() }?.toEntity())
            }
        awaitClose { reg.remove() }
    }

    fun observeMyDriverDoc(uid: String): Flow<DriverProfileDoc?> = callbackFlow {
        val reg = db.collection("drivers").document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val doc = snap?.toObject(DriverProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                trySend(doc?.takeIf { snap.exists() })
            }
        awaitClose { reg.remove() }
    }

    suspend fun submitDriverVerification(
        uid: String,
        fullName: String,
        city: String,
        phone: String,
        cnic: String,
        licenseNumber: String,
        vehicleType: VehicleType,
        vehicleModel: String,
        plateNumber: String,
        photoUri: String,
        driverPhotoUrl: String? = null
    ): Result<Unit> {
        val driverPath = "drivers/$uid"
        return try {
            val driverRef = db.collection("drivers").document(uid)
            val vehicleRef = db.collection("vehicles").document(uid)
            val existingDriver = driverRef.get().await()
            val existingVehicle = vehicleRef.get().await()

            val cleanName = fullName.trim().take(100)
            val cleanCity = city.trim().ifBlank { "Lahore" }.take(50)
            val cleanPhone = phone.trim().take(30)
            val cleanCnic = cnic.trim().take(30)
            val cleanLicense = licenseNumber.trim().take(40)
            val cleanModel = vehicleModel.trim().ifBlank { vehicleType.id }.take(80)
            val cleanPlate = plateNumber.trim().uppercase().take(30)
            val cleanPhoto = photoUri.trim().takeIf { it.isNotBlank() }?.take(500)
            val cleanDriverPhoto = driverPhotoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)

            val normalizedCityId = normalizeCityId(cleanCity)
            val batch = db.batch()
            if (!existingDriver.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("fullName", cleanName)
                    put("city", cleanCity)
                    put("cityId", normalizedCityId)
                    put("phone", cleanPhone)
                    put("cnic", cleanCnic)
                    put("licenseNumber", cleanLicense)
                    put("vehicleType", vehicleType.id)
                    put("vehicleModel", cleanModel)
                    put("plateNumber", cleanPlate)
                    if (cleanPhoto != null) put("photoUri", cleanPhoto)
                    if (cleanDriverPhoto != null) put("driverPhotoUrl", cleanDriverPhoto)
                    put("verificationStatus", VerificationStatus.PENDING.code)
                    put("rating", 5.0)
                    put("totalTrips", 0)
                    put("earningsPkr", 0)
                    put("online", false)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(driverRef, payload)
            } else {
                val updates = buildMap<String, Any> {
                    put("fullName", cleanName)
                    put("city", cleanCity)
                    put("cityId", normalizedCityId)
                    put("phone", cleanPhone)
                    put("cnic", cleanCnic)
                    put("licenseNumber", cleanLicense)
                    put("vehicleType", vehicleType.id)
                    put("vehicleModel", cleanModel)
                    put("plateNumber", cleanPlate)
                    if (cleanPhoto != null) put("photoUri", cleanPhoto)
                    if (cleanDriverPhoto != null) put("driverPhotoUrl", cleanDriverPhoto)
                    put("verificationStatus", VerificationStatus.PENDING.code)
                    put("online", false)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.update(driverRef, updates)
            }

            if (!existingVehicle.exists()) {
                val vPayload = buildMap<String, Any> {
                    put("driverUid", uid)
                    put("vehicleType", vehicleType.id)
                    put("vehicleModel", cleanModel)
                    put("plateNumber", cleanPlate)
                    if (cleanPhoto != null) put("photoUri", cleanPhoto)
                    put("verificationStatus", VerificationStatus.PENDING.code)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(vehicleRef, vPayload)
            } else {
                val vUpdates = buildMap<String, Any> {
                    put("vehicleType", vehicleType.id)
                    put("vehicleModel", cleanModel)
                    put("plateNumber", cleanPlate)
                    if (cleanPhoto != null) put("photoUri", cleanPhoto)
                    put("verificationStatus", VerificationStatus.PENDING.code)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.update(vehicleRef, vUpdates)
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, driverPath, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    suspend fun toggleDriverOnline(uid: String, online: Boolean): Result<Unit> {
        val path = "drivers/$uid"
        return try {
            db.collection("drivers").document(uid)
                .update(
                    mapOf(
                        "online" to online,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    fun observeSearchingBookingsForDriver(
        driverCity: String,
        vehicleType: String
    ): Flow<List<BookingRequestDoc>> = callbackFlow {
        val safeCity = normalizeCityId(driverCity)
        val reg = db.collection("bookings")
            .whereEqualTo("status", RideStatus.SEARCHING.code)
            .whereEqualTo("cityId", safeCity)
            .whereEqualTo("vehicleType", vehicleType)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(BookingRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                }?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeDriverTrips(uid: String): Flow<List<TripRecordDoc>> = callbackFlow {
        val reg = db.collection("trips")
            .whereEqualTo("driverUid", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(TripRecordDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                }?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun driverAcceptBooking(
        bookingId: String,
        driverUid: String,
        driver: DriverEntity
    ): Result<String> {
        val bookingRef = db.collection("bookings").document(bookingId)
        val driverRef = db.collection("drivers").document(driverUid)
        val tripRef = db.collection("trips").document()
        val path = "bookings/$bookingId"
        val driverCityId = normalizeCityId(driver.city)
        return try {
            val ridePin = (1000 + Random.nextInt(9000)).toString()
            db.runTransaction { transaction ->
                val bookingSnap = transaction.get(bookingRef)
                val driverSnap = transaction.get(driverRef)
                if (driverSnap.getBoolean("settlementBlocked") == true) {
                    throw IllegalStateException("Previous day's commission must be settled before accepting new rides")
                }
                val booking = bookingSnap.toObject(BookingRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Booking not found")
                if (booking.status != RideStatus.SEARCHING.code) {
                    throw IllegalStateException("Ride was already taken by another driver or cancelled")
                }
                if (booking.cityId != driverCityId || booking.vehicleType != driver.vehicleType) {
                    throw IllegalStateException("Booking does not match your registered city or vehicle category")
                }
                val tripDoc = TripRecordDoc(
                    bookingId = booking.id,
                    passengerUid = booking.passengerUid,
                    passengerName = booking.passengerName,
                    driverUid = driverUid,
                    driverName = driver.fullName,
                    driverPlate = driver.plateNumber,
                    driverPhone = driver.phone.takeIf { it.isNotBlank() },
                    driverVehicleModel = driver.vehicleModel.takeIf { it.isNotBlank() },
                    driverPhotoUrl = driver.driverPhotoUrl.takeIf { it.isNotBlank() },
                    driverVehiclePhotoUri = driver.photoUri.takeIf { it.isNotBlank() },
                    driverRating = driver.rating.coerceIn(1.0, 5.0),
                    cityId = booking.cityId,
                    pickup = booking.pickup,
                    dropoff = booking.dropoff,
                    distanceKm = booking.distanceKm,
                    vehicleType = booking.vehicleType,
                    agreedFarePkr = booking.offeredFarePkr,
                    paymentMethod = booking.paymentMethod,
                    ridePin = ridePin,
                    status = RideStatus.DRIVER_ASSIGNED.code,
                    ratingGiven = 0
                )
                transaction.set(tripRef, tripDoc.toCreateMap())
                val bookingUpdates = buildMap<String, Any> {
                    put("status", RideStatus.DRIVER_ASSIGNED.code)
                    put("driverUid", driverUid)
                    put("driverName", driver.fullName)
                    put("driverPlate", driver.plateNumber)
                    if (driver.vehicleModel.isNotBlank()) {
                        put("driverVehicleModel", driver.vehicleModel.trim().take(80))
                    }
                    if (driver.driverPhotoUrl.isNotBlank()) {
                        put("driverPhotoUrl", driver.driverPhotoUrl.trim().take(500))
                    }
                    if (driver.photoUri.isNotBlank()) {
                        put("driverVehiclePhotoUri", driver.photoUri.trim().take(500))
                    }
                    put("driverRating", driver.rating.coerceIn(1.0, 5.0))
                    put("tripId", tripRef.id)
                    put("offeredFarePkr", booking.offeredFarePkr)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                transaction.update(bookingRef, bookingUpdates)
            }.await()
            Result.success(tripRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    suspend fun driverSendCounterOffer(
        booking: BookingRequestDoc,
        driverUid: String,
        driver: DriverEntity,
        proposedFarePkr: Int
    ): Result<Unit> {
        val offerRef = db.collection("fare_offers").document()
        val driverRef = db.collection("drivers").document(driverUid)
        val path = "fare_offers/${offerRef.id}"
        return try {
            val driverSnap = driverRef.get().await()
            if (driverSnap.getBoolean("settlementBlocked") == true) {
                return Result.failure(IllegalStateException("Previous day's commission must be settled before sending offers"))
            }
            val driverCityId = normalizeCityId(driver.city)
            if (booking.status != RideStatus.SEARCHING.code) {
                return Result.failure(IllegalStateException("Booking is no longer open"))
            }
            if (booking.cityId != driverCityId || booking.vehicleType != driver.vehicleType) {
                return Result.failure(IllegalStateException("Booking city or vehicle category mismatch"))
            }
            val offer = FareOfferDoc(
                bookingId = booking.id,
                passengerUid = booking.passengerUid,
                driverUid = driverUid,
                driverName = driver.fullName,
                driverPlate = driver.plateNumber,
                driverPhone = driver.phone.takeIf { it.isNotBlank() },
                driverVehicleModel = driver.vehicleModel.takeIf { it.isNotBlank() },
                driverPhotoUrl = driver.driverPhotoUrl.takeIf { it.isNotBlank() },
                driverVehiclePhotoUri = driver.photoUri.takeIf { it.isNotBlank() },
                driverRating = driver.rating.coerceIn(1.0, 5.0),
                proposedFarePkr = proposedFarePkr.coerceIn(50, 100_000),
                status = "PENDING"
            )
            offerRef.set(offer.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.CREATE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    suspend fun driverAdvanceTripStatus(tripId: String, nextStatus: RideStatus): Result<Unit> {
        val path = "trips/$tripId"
        return try {
            db.collection("trips").document(tripId)
                .update(
                    mapOf(
                        "status" to nextStatus.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    // -----------------------------------------------------------------------
    // Read-Only Wallets, Transactions & Fare Configs
    // -----------------------------------------------------------------------
    fun observeMyWalletBalance(uid: String): Flow<Int> = callbackFlow {
        val reg = db.collection("wallets").document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val wallet = snap?.toObject(WalletBalanceDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                trySend(wallet?.balancePkr ?: 0)
            }
        awaitClose { reg.remove() }
    }

    fun observeMyTransactions(uid: String): Flow<List<WalletTransactionEntity>> = callbackFlow {
        val reg = db.collection("transactions")
            .whereEqualTo("userId", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(WalletTxDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.toEntity()
                }?.sortedByDescending { it.createdAt } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeFareConfigs(): Flow<List<FareConfigEntity>> = callbackFlow {
        val reg = db.collection("fare_configs")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(RemoteFareConfigDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.toEntity()
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    // -----------------------------------------------------------------------
    // Driver & Owner Withdrawals (Synchronized 1:1 with /withdrawals rules)
    // -----------------------------------------------------------------------
    fun observeMyWithdrawals(uid: String): Flow<List<WithdrawalRequestDoc>> = callbackFlow {
        val reg = db.collection("withdrawals")
            .whereEqualTo("userId", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(WithdrawalRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                }?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun submitDriverWithdrawal(
        uid: String,
        amountPkr: Int,
        methodLabel: String,
        accountReference: String
    ): Result<Unit> {
        val cleanMethod = methodLabel.trim().take(60)
        val cleanAccount = accountReference.trim().take(80)
        if (amountPkr !in 100..5_000_000 || cleanMethod.length < 2 || cleanAccount.length < 4) {
            return Result.failure(IllegalArgumentException("Invalid withdrawal details"))
        }
        val ref = db.collection("withdrawals").document()
        val path = "withdrawals/${ref.id}"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "role" to "DRIVER",
                "amountPkr" to amountPkr,
                "methodLabel" to cleanMethod,
                "accountReference" to cleanAccount,
                "status" to "REQUESTED",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.CREATE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    fun observeAllWithdrawalsAdmin(): Flow<List<WithdrawalRequestDoc>> = callbackFlow {
        val reg = db.collection("withdrawals")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(WithdrawalRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun ownerUpdateWithdrawalStatus(
        withdrawalId: String,
        nextStatus: String
    ): Result<Unit> {
        if (nextStatus !in setOf("APPROVED", "PAID", "REJECTED")) {
            return Result.failure(IllegalArgumentException("Unsupported withdrawal status"))
        }
        val cleanId = withdrawalId.trim()
        if (cleanId.isEmpty()) return Result.failure(IllegalArgumentException("Missing withdrawal ID"))
        val path = "withdrawals/$cleanId"
        return try {
            val wRef = db.collection("withdrawals").document(cleanId)
            db.runTransaction { tx ->
                val wSnap = tx.get(wRef)
                val existing = wSnap.toObject(WithdrawalRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Withdrawal request not found")
                if (existing.status == "PAID") {
                    throw IllegalStateException("Withdrawal is already paid")
                }
                if (nextStatus == "PAID") {
                    val walletRef = db.collection("wallets").document(existing.userId)
                    val walletSnap = tx.get(walletRef)
                    val currentBal = walletSnap.getLong("balancePkr")?.toInt() ?: 0
                    if (currentBal < existing.amountPkr) {
                        throw IllegalStateException("Insufficient user wallet balance (Rs. $currentBal)")
                    }
                    val nextBal = currentBal - existing.amountPkr
                    val walletPayload = buildMap<String, Any> {
                        put("userId", existing.userId)
                        put("role", if (existing.role == "OWNER") "OWNER" else "DRIVER")
                        put("balancePkr", nextBal)
                        put("currency", "PKR")
                        put("createdAt", walletSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp())
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    tx.set(walletRef, walletPayload)

                    val txDocRef = db.collection("transactions").document("w_pay_$cleanId")
                    tx.set(
                        txDocRef,
                        mapOf(
                            "userId" to existing.userId,
                            "withdrawalId" to cleanId,
                            "titleEn" to "Payout Paid (${existing.methodLabel})",
                            "titleUr" to "ادائیگی مکمل (${existing.methodLabel})",
                            "amountPkr" to existing.amountPkr,
                            "credit" to false,
                            "methodLabel" to existing.methodLabel.take(60),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                tx.update(
                    wRef,
                    mapOf(
                        "status" to nextStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    suspend fun ownerRecordWithdrawal(
        amountPkr: Int,
        methodLabel: String,
        accountReference: String
    ): Result<Unit> {
        val adminUid = currentUid() ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanMethod = methodLabel.trim().ifBlank { "Bank Transfer" }.take(60)
        val cleanAccount = accountReference.trim().take(80)
        if (cleanAccount.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid account / IBAN / mobile reference (min 4 chars)"))
        }
        if (amountPkr !in 100..5_000_000) {
            return Result.failure(IllegalArgumentException("Withdrawal amount must be Rs. 100 - 5,000,000"))
        }
        val path = "wallets/$adminUid"
        return try {
            val walletRef = db.collection("wallets").document(adminUid)
            val wRef = db.collection("withdrawals").document()
            val txRef = db.collection("transactions").document("owner_w_${wRef.id}")
            val titleSuffix = "$cleanMethod • $cleanAccount"
            db.runTransaction { tx ->
                val walletSnap = tx.get(walletRef)
                val currentBal = walletSnap.getLong("balancePkr")?.toInt() ?: 0
                if (amountPkr > currentBal) {
                    throw IllegalStateException("Insufficient Owner Wallet balance (Rs. $currentBal)")
                }
                tx.set(
                    walletRef,
                    mapOf(
                        "userId" to adminUid,
                        "role" to "OWNER",
                        "balancePkr" to (currentBal - amountPkr),
                        "currency" to "PKR",
                        "createdAt" to (walletSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    wRef,
                    mapOf(
                        "userId" to adminUid,
                        "role" to "OWNER",
                        "amountPkr" to amountPkr,
                        "methodLabel" to cleanMethod,
                        "accountReference" to cleanAccount,
                        "status" to "PAID",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to adminUid,
                        "withdrawalId" to wRef.id,
                        "titleEn" to "Owner Withdrawal ($titleSuffix)".take(160),
                        "titleUr" to "مالک رقم نکلوانا ($titleSuffix)".take(160),
                        "amountPkr" to amountPkr,
                        "credit" to false,
                        "methodLabel" to cleanMethod,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    // -----------------------------------------------------------------------
    // Daily Driver Cash Commission Settlements & Proofs
    // -----------------------------------------------------------------------
    fun observeDriverCommissionLedger(uid: String): Flow<List<CommissionLedgerDoc>> = callbackFlow {
        val reg = db.collection("commission_ledger")
            .whereEqualTo("driverUid", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(CommissionLedgerDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                }?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllCommissionLedgerAdmin(): Flow<List<CommissionLedgerDoc>> = callbackFlow {
        val reg = db.collection("commission_ledger")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(CommissionLedgerDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                }?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeDriverDailySettlements(uid: String): Flow<List<DailySettlementRecordSnapshot>> = callbackFlow {
        val reg = db.collection("daily_settlements")
            .whereEqualTo("driverUid", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(DailySettlementDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.toSnapshot()
                }?.sortedByDescending { it.operatingDate } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllDailySettlementsAdmin(): Flow<List<DailySettlementRecordSnapshot>> = callbackFlow {
        val reg = db.collection("daily_settlements")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(DailySettlementDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.toSnapshot()
                }?.sortedByDescending { it.operatingDate } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeDriverCommissionPayments(uid: String): Flow<List<CommissionPaymentItem>> = callbackFlow {
        val reg = db.collection("commission_payments")
            .whereEqualTo("driverUid", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(CommissionPaymentDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.toItem()
                }?.sortedByDescending { it.createdAtMillis } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllCommissionPaymentsAdmin(): Flow<List<CommissionPaymentItem>> = callbackFlow {
        val reg = db.collection("commission_payments")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(CommissionPaymentDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.toItem()
                }?.sortedByDescending { it.createdAtMillis } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun submitCommissionPayment(item: CommissionPaymentItem): Result<String> {
        val paymentRef = db.collection("commission_payments").document(item.paymentId)
        val path = "commission_payments/${item.paymentId}"
        return try {
            val cleanRef = item.referenceNumber.trim().take(80)
            // Idempotency & duplicate reference guard
            val existingByDriver = db.collection("commission_payments")
                .whereEqualTo("driverUid", item.driverUid)
                .get()
                .await()
            val alreadyIdempotent = existingByDriver.documents.any { doc ->
                doc.getString("idempotencyKey") == item.idempotencyKey || doc.id == item.paymentId
            }
            if (alreadyIdempotent) {
                return Result.success(item.paymentId)
            }
            val duplicateRef = existingByDriver.documents.any { doc ->
                val status = doc.getString("status") ?: "PENDING_VERIFICATION"
                val method = doc.getString("method") ?: ""
                val ref = doc.getString("referenceNumber")?.trim() ?: ""
                status != "REJECTED" &&
                    method == item.method.code &&
                    ref.equals(cleanRef, ignoreCase = true)
            }
            if (duplicateRef) {
                return Result.failure(IllegalArgumentException("This payment reference / TID has already been submitted."))
            }

            val doc = CommissionPaymentDoc(
                paymentId = item.paymentId,
                driverUid = item.driverUid,
                driverName = item.driverName,
                driverPlate = item.driverPlate,
                operatingDate = item.operatingDate,
                amountPkr = item.amountPkr,
                method = item.method.code,
                referenceNumber = cleanRef,
                proofUri = item.proofUri,
                idempotencyKey = item.idempotencyKey,
                status = CommissionPaymentStatus.PENDING_VERIFICATION.code,
                driverNote = item.driverNote
            )
            paymentRef.set(doc.toCreateMap()).await()
            Result.success(item.paymentId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isTransientError(e)) {
                Log.w(TAG, "Transient Firestore error submitting commission payment: ${e.message}")
                Result.failure(e)
            } else {
                try {
                    handleFirestoreError(e, OperationType.CREATE, path, auth)
                } catch (logged: Exception) {
                    Result.failure(logged)
                }
            }
        }
    }

    suspend fun ownerReviewCommissionPayment(
        payment: CommissionPaymentItem,
        nextStatus: CommissionPaymentStatus,
        adminNote: String?,
        daySummaryAfterReview: DailyDriverSettlementSummary?,
        remainingPriorDayOutstandingPkr: Int,
        totalDriverOutstandingPkr: Int
    ): Result<Unit> {
        val adminUid = currentUid() ?: return Result.failure(IllegalStateException("Admin not signed in"))
        if (nextStatus !in setOf(CommissionPaymentStatus.VERIFIED, CommissionPaymentStatus.DISPUTED, CommissionPaymentStatus.REJECTED)) {
            return Result.failure(IllegalArgumentException("Unsupported review status"))
        }
        val payRef = db.collection("commission_payments").document(payment.paymentId)
        val driverRef = db.collection("drivers").document(payment.driverUid)
        val settlementId = "${payment.driverUid}_${payment.operatingDate}"
        val settlementRef = db.collection("daily_settlements").document(settlementId)
        val ownerWalletRef = db.collection("wallets").document(adminUid)
        val txRef = db.collection("transactions").document("comm_settle_${payment.paymentId}")
        val path = "commission_payments/${payment.paymentId}"

        return try {
            db.runTransaction { tx ->
                val paySnap = tx.get(payRef)
                if (!paySnap.exists()) {
                    throw IllegalStateException("Commission payment proof no longer exists")
                }
                val currentStatus = paySnap.getString("status") ?: ""
                if (currentStatus == CommissionPaymentStatus.VERIFIED.code) {
                    throw IllegalStateException("Payment has already been verified")
                }
                val driverSnap = tx.get(driverRef)
                val settlementSnap = tx.get(settlementRef)
                val walletSnap = if (nextStatus == CommissionPaymentStatus.VERIFIED) tx.get(ownerWalletRef) else null
                val txSnap = if (nextStatus == CommissionPaymentStatus.VERIFIED) tx.get(txRef) else null

                val payUpdates = buildMap<String, Any> {
                    put("status", nextStatus.code)
                    if (!adminNote.isNullOrBlank()) put("adminNote", adminNote.trim().take(240))
                    put("reviewedByUid", adminUid)
                    put("reviewedAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                tx.update(payRef, payUpdates)

                if (nextStatus == CommissionPaymentStatus.VERIFIED && txSnap != null && !txSnap.exists()) {
                    val currentOwnerBal = walletSnap?.getLong("balancePkr")?.toInt() ?: 0
                    tx.set(
                        ownerWalletRef,
                        mapOf(
                            "userId" to adminUid,
                            "role" to "OWNER",
                            "balancePkr" to (currentOwnerBal + payment.amountPkr),
                            "currency" to "PKR",
                            "createdAt" to (walletSnap?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        txRef,
                        mapOf(
                            "userId" to adminUid,
                            "paymentId" to payment.paymentId,
                            "titleEn" to "Cash Commission Verified (${payment.driverName} • ${payment.operatingDate})",
                            "titleUr" to "نقد کمیشن تصدیق شدہ (${payment.driverName} • ${payment.operatingDate})",
                            "amountPkr" to payment.amountPkr,
                            "credit" to true,
                            "methodLabel" to payment.method.code,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (daySummaryAfterReview != null) {
                    val isPriorDay = PakistanTime.isBeforeOperatingDay(payment.operatingDate, PakistanTime.todayDateKey())
                    val dayBlocked = isPriorDay && daySummaryAfterReview.remainingPayablePkr > 0
                    val safeRemaining = daySummaryAfterReview.remainingPayablePkr.coerceIn(0, daySummaryAfterReview.cashCommissionOwedPkr)
                    tx.set(
                        settlementRef,
                        mapOf(
                            "driverUid" to payment.driverUid,
                            "driverName" to payment.driverName.trim().ifBlank { "Driver" }.take(100),
                            "driverPlate" to payment.driverPlate.trim().ifBlank { "N/A" }.take(30),
                            "operatingDate" to payment.operatingDate,
                            "completedRidesCount" to daySummaryAfterReview.completedRidesCount,
                            "totalCashCollectedPkr" to daySummaryAfterReview.totalCashCollectedPkr,
                            "totalDigitalPaymentsPkr" to daySummaryAfterReview.totalDigitalPaymentsPkr,
                            "totalCommissionOwedPkr" to daySummaryAfterReview.totalCommissionOwedPkr,
                            "preDeductedDigitalCommissionPkr" to daySummaryAfterReview.preDeductedDigitalCommissionPkr,
                            "cashCommissionOwedPkr" to daySummaryAfterReview.cashCommissionOwedPkr,
                            "verifiedPaidPkr" to daySummaryAfterReview.verifiedPaidPkr,
                            "remainingPayablePkr" to safeRemaining,
                            "status" to daySummaryAfterReview.status.code,
                            "settlementBlocked" to dayBlocked,
                            "createdAt" to (settlementSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (driverSnap.exists()) {
                    val shouldBlockDriver = remainingPriorDayOutstandingPkr > 0
                    val driverUpdates = buildMap<String, Any> {
                        put("settlementBlocked", shouldBlockDriver)
                        put("outstandingCommissionPkr", totalDriverOutstandingPkr.coerceAtLeast(0))
                        if (shouldBlockDriver) put("online", false)
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    tx.update(driverRef, driverUpdates)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    // -----------------------------------------------------------------------
    // Server-Verified Owner / Admin Operations
    // -----------------------------------------------------------------------
    suspend fun verifyOwnerAccess(): Result<Boolean> {
        val user = auth.currentUser ?: return Result.success(false)
        val path = "admins/${user.uid}"
        return try {
            // 1. Check direct bootstrapped owner email claim
            if (user.isEmailVerified && user.email?.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) == true) {
                val adminRef = db.collection("admins").document(user.uid)
                val snap = adminRef.get().await()
                if (!snap.exists()) {
                    val adminPayload = mapOf(
                        "uid" to user.uid,
                        "email" to (user.email ?: BOOTSTRAPPED_ADMIN_EMAIL),
                        "displayName" to (user.displayName?.ifBlank { "Owner Admin" } ?: "Owner Admin").take(100),
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    runCatching { adminRef.set(adminPayload).await() }
                }
                return Result.success(true)
            }
            // 2. Otherwise check Firestore /admins/{uid} document
            val snap = db.collection("admins").document(user.uid).get().await()
            val admin = snap.toObject(AdminUserDoc::class.java, ServerTimestampBehavior.ESTIMATE)
            Result.success(snap.exists() && (admin?.active == true))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Owner verification denied for $path", e)
            Result.success(false)
        }
    }

    fun observeAdminsAdmin(): Flow<List<AdminUserDoc>> = callbackFlow {
        val reg = db.collection("admins")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(AdminUserDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                }?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun ownerProvisionAdmin(
        uid: String,
        email: String,
        displayName: String,
        active: Boolean
    ): Result<Unit> {
        val cleanUid = uid.trim()
        val cleanEmail = email.trim().take(150)
        val cleanName = displayName.trim().take(100)
        if (!cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")) ||
            !cleanEmail.contains("@") || cleanEmail.length < 3 ||
            cleanName.isEmpty()
        ) {
            return Result.failure(IllegalArgumentException("Invalid admin details"))
        }
        val path = "admins/$cleanUid"
        return try {
            val ref = db.collection("admins").document(cleanUid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "uid" to cleanUid,
                        "email" to cleanEmail,
                        "displayName" to cleanName,
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "uid" to cleanUid,
                        "email" to cleanEmail,
                        "displayName" to cleanName,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    fun observeAllPassengersAdmin(): Flow<List<PassengerEntity>> = callbackFlow {
        val reg = db.collection("passengers")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(PassengerProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.toEntity()
                }?.sortedByDescending { it.createdAt } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllDriversAdmin(): Flow<List<DriverEntity>> = callbackFlow {
        val reg = db.collection("drivers")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(DriverProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)?.toEntity()
                }?.sortedByDescending { it.createdAt } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllDriverDocsAdmin(): Flow<List<DriverProfileDoc>> = callbackFlow {
        val reg = db.collection("drivers")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(DriverProfileDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                }?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllBookingsAdmin(): Flow<List<BookingRequestDoc>> = callbackFlow {
        val reg = db.collection("bookings")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(BookingRequestDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllTripsAdmin(): Flow<List<TripRecordDoc>> = callbackFlow {
        val reg = db.collection("trips")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(TripRecordDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeOwnerTransactionsAdmin(uid: String): Flow<List<OwnerWalletTransactionEntity>> = callbackFlow {
        val reg = db.collection("transactions")
            .whereEqualTo("userId", uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    val tx = doc.toObject(WalletTxDoc::class.java, ServerTimestampBehavior.ESTIMATE)
                    tx?.let {
                        OwnerWalletTransactionEntity(
                            id = stableLongFor("ownertx", doc.id),
                            titleEn = it.titleEn,
                            titleUr = it.titleUr,
                            rideId = (it.tripId ?: it.rideId)?.let { rid -> stableLongFor("trip", rid) },
                            amountPkr = it.amountPkr,
                            isCredit = it.credit,
                            methodLabel = it.methodLabel,
                            isTestData = false,
                            createdAt = it.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
                }?.sortedByDescending { it.createdAt } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun ownerUpdateDriverVerification(
        driverUid: String,
        status: VerificationStatus
    ): Result<Unit> {
        val driverRef = db.collection("drivers").document(driverUid)
        val vehicleRef = db.collection("vehicles").document(driverUid)
        val path = "drivers/$driverUid"
        return try {
            val driverSnap = driverRef.get().await()
            val currentOnline = driverSnap.getBoolean("online") ?: false
            val nextOnline = if (status == VerificationStatus.APPROVED) currentOnline else false
            val batch = db.batch()
            batch.update(
                driverRef,
                mapOf(
                    "verificationStatus" to status.code,
                    "online" to nextOnline,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val vehicleSnap = vehicleRef.get().await()
            if (vehicleSnap.exists()) {
                batch.update(
                    vehicleRef,
                    mapOf(
                        "verificationStatus" to status.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.UPDATE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    suspend fun ownerUpdateFareRate(
        vehicleType: VehicleType,
        baseFarePkr: Int,
        perKmPkr: Int
    ): Result<Unit> {
        val path = "fare_configs/${vehicleType.id}"
        return try {
            val safeBase = baseFarePkr.coerceIn(20, 5000)
            val safePerKm = perKmPkr.coerceIn(5, 1000)
            val minFare = max(safeBase + 20, (safeBase * 1.4).roundToInt()).coerceIn(30, 10000)
            db.collection("fare_configs").document(vehicleType.id)
                .set(
                    mapOf(
                        "vehicleType" to vehicleType.id,
                        "baseFarePkr" to safeBase,
                        "perKmPkr" to safePerKm,
                        "minFarePkr" to minFare,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                handleFirestoreError(e, OperationType.WRITE, path, auth)
            } catch (logged: Exception) {
                Result.failure(logged)
            }
        }
    }

    // -----------------------------------------------------------------------
    // Projection Helpers (Remote Docs -> UI Entities)
    // -----------------------------------------------------------------------
    fun PassengerProfileDoc.toEntity(): PassengerEntity = PassengerEntity(
        id = stableLongFor("passenger", userId.ifBlank { id }),
        fullName = fullName,
        phone = phone,
        city = city,
        totalRides = totalRides,
        totalSpentPkr = totalSpentPkr,
        isTestData = false,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    fun DriverProfileDoc.toEntity(): DriverEntity = DriverEntity(
        id = stableLongFor("driver", userId.ifBlank { id }),
        fullName = fullName,
        city = city,
        phone = phone,
        cnic = cnic,
        licenseNumber = licenseNumber,
        vehicleType = vehicleType,
        vehicleModel = vehicleModel,
        plateNumber = plateNumber,
        photoUri = photoUri ?: "",
        driverPhotoUrl = driverPhotoUrl ?: "",
        verificationStatus = verificationStatus,
        rating = rating,
        totalTrips = totalTrips,
        earningsPkr = earningsPkr,
        isOnline = online,
        isTestData = false,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    fun BookingRequestDoc.toEntity(): RideEntity = RideEntity(
        id = stableLongFor("booking", id),
        passengerId = stableLongFor("passenger", passengerUid),
        passengerName = passengerName,
        cityId = cityId,
        pickup = pickup,
        dropoff = dropoff,
        distanceKm = distanceKm,
        vehicleType = vehicleType,
        farePkr = offeredFarePkr,
        paymentMethod = paymentMethod,
        status = status,
        driverId = driverUid?.let { stableLongFor("driver", it) },
        driverName = driverName ?: "",
        driverPlate = driverPlate ?: "",
        driverVehicleModel = driverVehicleModel ?: "",
        driverPhotoUrl = driverPhotoUrl ?: "",
        driverVehiclePhotoUri = driverVehiclePhotoUri ?: "",
        driverRating = driverRating ?: 5.0,
        ridePin = "----",
        ratingGiven = 0,
        isPassengerSelfBooked = true,
        isTestData = false,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    fun TripRecordDoc.toEntity(): RideEntity = RideEntity(
        id = stableLongFor("trip", id),
        passengerId = stableLongFor("passenger", passengerUid),
        passengerName = passengerName,
        cityId = cityId,
        pickup = pickup,
        dropoff = dropoff,
        distanceKm = distanceKm,
        vehicleType = vehicleType,
        farePkr = agreedFarePkr,
        paymentMethod = paymentMethod,
        status = status,
        driverId = stableLongFor("driver", driverUid),
        driverName = driverName,
        driverPlate = driverPlate,
        driverPhone = driverPhone ?: "",
        driverVehicleModel = driverVehicleModel ?: "",
        driverPhotoUrl = driverPhotoUrl ?: "",
        driverVehiclePhotoUri = driverVehiclePhotoUri ?: "",
        driverRating = driverRating,
        ridePin = ridePin,
        ratingGiven = ratingGiven,
        isPassengerSelfBooked = true,
        isTestData = false,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    private fun WalletTxDoc.toEntity(): WalletTransactionEntity = WalletTransactionEntity(
        id = stableLongFor("tx", id),
        titleEn = titleEn,
        titleUr = titleUr,
        amountPkr = amountPkr,
        isCredit = credit,
        methodLabel = methodLabel,
        isTestData = false,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    private fun RemoteFareConfigDoc.toEntity(): FareConfigEntity = FareConfigEntity(
        vehicleType = vehicleType,
        baseFarePkr = baseFarePkr,
        perKmPkr = perKmPkr,
        minFarePkr = minFarePkr
    )

    fun DailySettlementDoc.toSnapshot(): DailySettlementRecordSnapshot = DailySettlementRecordSnapshot(
        driverUid = driverUid,
        operatingDate = operatingDate,
        completedRidesCount = completedRidesCount,
        totalCashCollectedPkr = totalCashCollectedPkr,
        totalDigitalPaymentsPkr = totalDigitalPaymentsPkr,
        totalCommissionOwedPkr = totalCommissionOwedPkr,
        preDeductedDigitalCommissionPkr = preDeductedDigitalCommissionPkr,
        cashCommissionOwedPkr = cashCommissionOwedPkr,
        verifiedPaidPkr = verifiedPaidPkr,
        remainingPayablePkr = remainingPayablePkr,
        status = DailySettlementStatus.fromCode(status),
        settlementBlocked = settlementBlocked
    )

    fun CommissionPaymentDoc.toItem(): CommissionPaymentItem = CommissionPaymentItem(
        paymentId = paymentId.ifBlank { id },
        driverUid = driverUid,
        driverName = driverName,
        driverPlate = driverPlate,
        operatingDate = operatingDate,
        amountPkr = amountPkr,
        method = SettlementPaymentMethod.fromCode(method),
        referenceNumber = referenceNumber,
        proofUri = proofUri,
        idempotencyKey = idempotencyKey,
        status = CommissionPaymentStatus.fromCode(status),
        driverNote = driverNote,
        adminNote = adminNote,
        reviewedByUid = reviewedByUid,
        createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        reviewedAtMillis = reviewedAt?.toDate()?.time
    )

    fun CommissionLedgerDoc.toRideFact(driverName: String, driverPlate: String): SettlementRideFact =
        SettlementRideFact(
            tripKey = tripId.ifBlank { id },
            driverUid = driverUid,
            driverName = driverName,
            driverPlate = driverPlate,
            grossFarePkr = grossFarePkr,
            commissionPkr = commissionPkr,
            paymentMethod = paymentMethod,
            commissionAlreadyDeducted = commissionAlreadyDeducted,
            operatingDate = operatingDate.ifBlank {
                PakistanTime.dateKeyForMillis(createdAt?.toDate()?.time ?: System.currentTimeMillis())
            }
        )
}
