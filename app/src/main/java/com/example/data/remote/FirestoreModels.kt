package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class AdminUserDoc(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val active: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserAccountDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "PASSENGER",
    val language: String = "ENGLISH",
    val cityId: String = "lahore",
    val fcmToken: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PassengerProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val phone: String = "",
    val city: String = "Lahore",
    val totalRides: Int = 0,
    val totalSpentPkr: Int = 0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DriverProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val city: String = "Lahore",
    val cityId: String? = null,
    val phone: String = "",
    val cnic: String = "",
    val licenseNumber: String = "",
    val vehicleType: String = "RICKSHAW",
    val vehicleModel: String = "",
    val plateNumber: String = "",
    val photoUri: String? = null,
    val driverPhotoUrl: String? = null,
    val verificationStatus: String = "PENDING",
    val rating: Double = 5.0,
    val totalTrips: Int = 0,
    val earningsPkr: Int = 0,
    val online: Boolean = false,
    val settlementBlocked: Boolean = false,
    val outstandingCommissionPkr: Int = 0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BookingRequestDoc(
    @DocumentId val id: String = "",
    val passengerUid: String = "",
    val passengerName: String = "",
    val cityId: String = "lahore",
    val pickup: String = "",
    val dropoff: String = "",
    val distanceKm: Double = 0.5,
    val vehicleType: String = "RICKSHAW",
    val offeredFarePkr: Int = 150,
    val paymentMethod: String = "CASH",
    val status: String = "SEARCHING",
    val driverUid: String? = null,
    val driverName: String? = null,
    val driverPlate: String? = null,
    val driverVehicleModel: String? = null,
    val driverPhotoUrl: String? = null,
    val driverVehiclePhotoUri: String? = null,
    val driverRating: Double? = null,
    val tripId: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("passengerUid", passengerUid)
        put("passengerName", passengerName)
        put("cityId", cityId)
        put("pickup", pickup)
        put("dropoff", dropoff)
        put("distanceKm", distanceKm)
        put("vehicleType", vehicleType)
        put("offeredFarePkr", offeredFarePkr)
        put("paymentMethod", paymentMethod)
        put("status", status)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class FareOfferDoc(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val passengerUid: String = "",
    val driverUid: String = "",
    val driverName: String = "",
    val driverPlate: String = "",
    val driverPhone: String? = null,
    val driverVehicleModel: String? = null,
    val driverPhotoUrl: String? = null,
    val driverVehiclePhotoUri: String? = null,
    val driverRating: Double = 5.0,
    val proposedFarePkr: Int = 150,
    val status: String = "PENDING",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("bookingId", bookingId)
        put("passengerUid", passengerUid)
        put("driverUid", driverUid)
        put("driverName", driverName)
        put("driverPlate", driverPlate)
        if (!driverPhone.isNullOrBlank()) put("driverPhone", driverPhone.trim().take(30))
        if (!driverVehicleModel.isNullOrBlank()) put("driverVehicleModel", driverVehicleModel.trim().take(80))
        if (!driverPhotoUrl.isNullOrBlank()) put("driverPhotoUrl", driverPhotoUrl.trim().take(500))
        if (!driverVehiclePhotoUri.isNullOrBlank()) put("driverVehiclePhotoUri", driverVehiclePhotoUri.trim().take(500))
        put("driverRating", driverRating)
        put("proposedFarePkr", proposedFarePkr)
        put("status", status)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class TripRecordDoc(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val passengerUid: String = "",
    val passengerName: String = "",
    val driverUid: String = "",
    val driverName: String = "",
    val driverPlate: String = "",
    val driverPhone: String? = null,
    val driverVehicleModel: String? = null,
    val driverPhotoUrl: String? = null,
    val driverVehiclePhotoUri: String? = null,
    val driverRating: Double = 5.0,
    val cityId: String = "lahore",
    val pickup: String = "",
    val dropoff: String = "",
    val distanceKm: Double = 0.5,
    val vehicleType: String = "RICKSHAW",
    val agreedFarePkr: Int = 150,
    val paymentMethod: String = "CASH",
    val ridePin: String = "0000",
    val status: String = "DRIVER_ASSIGNED",
    val ratingGiven: Int = 0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("bookingId", bookingId)
        put("passengerUid", passengerUid)
        put("passengerName", passengerName)
        put("driverUid", driverUid)
        put("driverName", driverName)
        put("driverPlate", driverPlate)
        if (!driverPhone.isNullOrBlank()) put("driverPhone", driverPhone.trim().take(30))
        if (!driverVehicleModel.isNullOrBlank()) put("driverVehicleModel", driverVehicleModel.trim().take(80))
        if (!driverPhotoUrl.isNullOrBlank()) put("driverPhotoUrl", driverPhotoUrl.trim().take(500))
        if (!driverVehiclePhotoUri.isNullOrBlank()) put("driverVehiclePhotoUri", driverVehiclePhotoUri.trim().take(500))
        put("driverRating", driverRating)
        put("cityId", cityId)
        put("pickup", pickup)
        put("dropoff", dropoff)
        put("distanceKm", distanceKm)
        put("vehicleType", vehicleType)
        put("agreedFarePkr", agreedFarePkr)
        put("paymentMethod", paymentMethod)
        put("ridePin", ridePin)
        put("status", status)
        put("ratingGiven", ratingGiven)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class WalletBalanceDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val balancePkr: Int = 0,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalletTxDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val titleEn: String = "",
    val titleUr: String = "",
    val amountPkr: Int = 0,
    val credit: Boolean = true,
    val methodLabel: String = "COMMISSION",
    val tripId: String? = null,
    val rideId: String? = null,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WithdrawalRequestDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "DRIVER",
    val amountPkr: Int = 100,
    val methodLabel: String = "Bank Transfer",
    val accountReference: String = "",
    val status: String = "REQUESTED",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteFareConfigDoc(
    @DocumentId val id: String = "",
    val vehicleType: String = "RICKSHAW",
    val baseFarePkr: Int = 100,
    val perKmPkr: Int = 28,
    val minFarePkr: Int = 150,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommissionLedgerDoc(
    @DocumentId val id: String = "",
    val tripId: String = "",
    val bookingId: String = "",
    val driverUid: String = "",
    val passengerUid: String = "",
    val grossFarePkr: Int = 0,
    val commissionPkr: Int = 0,
    val driverNetPkr: Int = 0,
    val paymentMethod: String = "CASH",
    val operatingDate: String = "",
    val commissionAlreadyDeducted: Boolean = false,
    val owedCommissionPkr: Int = 0,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailySettlementDoc(
    @DocumentId val id: String = "",
    val driverUid: String = "",
    val driverName: String = "",
    val operatingDate: String = "",
    val completedRidesCount: Int = 0,
    val totalCashCollectedPkr: Int = 0,
    val totalDigitalPaymentsPkr: Int = 0,
    val totalCommissionOwedPkr: Int = 0,
    val preDeductedDigitalCommissionPkr: Int = 0,
    val cashCommissionOwedPkr: Int = 0,
    val verifiedPaidPkr: Int = 0,
    val remainingPayablePkr: Int = 0,
    val status: String = "OPEN",
    val settlementBlocked: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    val lastUpdatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommissionPaymentDoc(
    @DocumentId val id: String = "",
    val paymentId: String = "",
    val driverUid: String = "",
    val driverName: String = "",
    val driverPlate: String = "",
    val operatingDate: String = "",
    val amountPkr: Int = 0,
    val method: String = "JAZZCASH",
    val referenceNumber: String = "",
    val proofUri: String? = null,
    val idempotencyKey: String = "",
    val status: String = "PENDING_VERIFICATION",
    val driverNote: String? = null,
    val adminNote: String? = null,
    val reviewedByUid: String? = null,
    val createdAt: Timestamp? = null,
    val reviewedAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("paymentId", paymentId)
        put("driverUid", driverUid)
        put("driverName", driverName.trim().ifBlank { "Driver" }.take(100))
        put("driverPlate", driverPlate.trim().ifBlank { "N/A" }.take(30))
        put("operatingDate", operatingDate)
        put("amountPkr", amountPkr)
        put("method", method)
        put("referenceNumber", referenceNumber.trim().take(80))
        if (!proofUri.isNullOrBlank()) put("proofUri", proofUri.trim().take(500))
        put("idempotencyKey", idempotencyKey)
        put("status", "PENDING_VERIFICATION")
        if (!driverNote.isNullOrBlank()) put("driverNote", driverNote.trim().take(240))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

