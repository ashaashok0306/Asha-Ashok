package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pakistan Standard Time (Asia/Karachi, UTC+5) calendar utility compatible with Android API 24+.
 */
object PakistanTime {
    private val karachiTz: TimeZone get() = TimeZone.getTimeZone("Asia/Karachi")

    fun dateKeyForMillis(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = karachiTz
        }
        return sdf.format(Date(millis))
    }

    fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String =
        dateKeyForMillis(nowMillis)

    fun previousDateKey(daysBack: Int = 1, nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(karachiTz).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -daysBack)
        }
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = karachiTz
        }
        return sdf.format(cal.time)
    }

    fun isBeforeOperatingDay(operatingDate: String, referenceDateKey: String): Boolean =
        operatingDate.isNotBlank() && operatingDate < referenceDateKey
}

enum class SettlementPaymentMethod(val code: String) {
    JAZZCASH("JAZZCASH"),
    EASYPAISA("EASYPAISA"),
    BANK_TRANSFER("BANK_TRANSFER"),
    OWNER_CASH("OWNER_CASH");

    companion object {
        fun fromCode(code: String): SettlementPaymentMethod =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: JAZZCASH
    }
}

enum class CommissionPaymentStatus(val code: String) {
    PENDING_VERIFICATION("PENDING_VERIFICATION"),
    VERIFIED("VERIFIED"),
    DISPUTED("DISPUTED"),
    REJECTED("REJECTED"),
    SYNC_PENDING("SYNC_PENDING");

    fun countsAsPaid(): Boolean = this == VERIFIED

    companion object {
        fun fromCode(code: String): CommissionPaymentStatus =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }
                ?: PENDING_VERIFICATION
    }
}

enum class DailySettlementStatus(val code: String) {
    OPEN("OPEN"),
    DUE("DUE"),
    PENDING_VERIFICATION("PENDING_VERIFICATION"),
    SETTLED("SETTLED"),
    DISPUTED("DISPUTED"),
    WAIVED("WAIVED");

    companion object {
        fun fromCode(code: String): DailySettlementStatus =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: OPEN
    }
}

enum class OwnerWalletTab {
    SETTLEMENTS,
    WALLET
}

enum class OwnerSettlementProofFilter {
    PENDING,
    DISPUTED,
    VERIFIED,
    ALL
}

data class SettlementRideFact(
    val tripKey: String,
    val driverUid: String,
    val driverName: String,
    val driverPlate: String,
    val grossFarePkr: Int,
    val commissionPkr: Int,
    val paymentMethod: String,
    val commissionAlreadyDeducted: Boolean,
    val operatingDate: String
)

data class CommissionPaymentItem(
    val paymentId: String,
    val driverUid: String,
    val driverName: String,
    val driverPlate: String,
    val operatingDate: String,
    val amountPkr: Int,
    val method: SettlementPaymentMethod,
    val referenceNumber: String,
    val proofUri: String? = null,
    val idempotencyKey: String,
    val status: CommissionPaymentStatus,
    val driverNote: String? = null,
    val adminNote: String? = null,
    val reviewedByUid: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val reviewedAtMillis: Long? = null
)

data class DailySettlementRecordSnapshot(
    val driverUid: String,
    val operatingDate: String,
    val completedRidesCount: Int,
    val totalCashCollectedPkr: Int,
    val totalDigitalPaymentsPkr: Int,
    val totalCommissionOwedPkr: Int,
    val preDeductedDigitalCommissionPkr: Int,
    val cashCommissionOwedPkr: Int,
    val verifiedPaidPkr: Int,
    val remainingPayablePkr: Int,
    val status: DailySettlementStatus,
    val settlementBlocked: Boolean
)

data class DailyDriverSettlementSummary(
    val driverUid: String,
    val driverName: String,
    val driverPlate: String,
    val operatingDate: String,
    val completedRidesCount: Int,
    val totalCashCollectedPkr: Int,
    val totalDigitalPaymentsPkr: Int,
    val totalCommissionOwedPkr: Int,
    val preDeductedDigitalCommissionPkr: Int,
    val cashCommissionOwedPkr: Int,
    val verifiedPaidPkr: Int,
    val pendingVerificationPkr: Int,
    val disputedPkr: Int,
    val syncPendingPkr: Int,
    val remainingPayablePkr: Int,
    val status: DailySettlementStatus,
    val isOverdueDay: Boolean
)

data class DriverSettlementOverview(
    val todayDateKey: String = PakistanTime.todayDateKey(),
    val summaries: List<DailyDriverSettlementSummary> = emptyList(),
    val todaySummary: DailyDriverSettlementSummary? = null,
    val previousDaysOutstandingPkr: Int = 0,
    val todayOutstandingPkr: Int = 0,
    val totalOutstandingPkr: Int = 0,
    val pendingVerificationTotalPkr: Int = 0,
    val disputedCount: Int = 0,
    val syncPendingCount: Int = 0,
    val isRideAcceptanceLocked: Boolean = false,
    val oldestDueDateKey: String? = null
)

data class DriverSettlementAdminRow(
    val driverUid: String,
    val driverId: Long,
    val driverName: String,
    val driverPlate: String,
    val vehicleType: String,
    val verificationStatus: String,
    val isOnline: Boolean,
    val isSettlementBlocked: Boolean,
    val totalRides: Int,
    val totalCashCollectedPkr: Int,
    val totalDigitalPaymentsPkr: Int,
    val totalCommissionOwedPkr: Int,
    val preDeductedDigitalCommissionPkr: Int,
    val cashCommissionOwedPkr: Int,
    val verifiedPaidPkr: Int,
    val overdueOutstandingPkr: Int,
    val totalOutstandingPkr: Int,
    val dailySummaries: List<DailyDriverSettlementSummary>
)

sealed class PaymentValidationResult {
    data object Valid : PaymentValidationResult()
    data class Invalid(val reasonKey: ValidationFailureReason) : PaymentValidationResult()
}

enum class ValidationFailureReason {
    EMPTY_OR_SHORT_REFERENCE,
    INVALID_AMOUNT,
    OVERPAYMENT_EXCEEDS_DUE,
    DUPLICATE_REFERENCE,
    DUPLICATE_IDEMPOTENCY
}

object CommissionSettlementCalculator {
    const val COMMISSION_RATE = 0.10

    fun commissionForFare(grossFarePkr: Int): Int =
        (grossFarePkr.coerceAtLeast(0) * COMMISSION_RATE).roundToInt()

    fun isPreDeductedDigitalMethod(paymentMethod: String): Boolean =
        paymentMethod == PaymentMethod.DEMO_WALLET.code

    fun computeDriverOverview(
        driverUid: String,
        driverName: String,
        driverPlate: String,
        driverExplicitBlocked: Boolean = false,
        rides: List<SettlementRideFact>,
        serverSettlements: List<DailySettlementRecordSnapshot> = emptyList(),
        payments: List<CommissionPaymentItem> = emptyList(),
        todayDateKey: String = PakistanTime.todayDateKey()
    ): DriverSettlementOverview {
        val ridesByDate = rides.groupBy { it.operatingDate }
        val serverByDate = serverSettlements.associateBy { it.operatingDate }
        val paymentsByDate = payments.groupBy { it.operatingDate }

        val allDates = (ridesByDate.keys + serverByDate.keys + paymentsByDate.keys)
            .filter { it.isNotBlank() }
            .distinct()
            .sortedDescending()

        val summaries = allDates.map { opDate ->
            val dayRides = ridesByDate[opDate].orEmpty()
            val serverDoc = serverByDate[opDate]
            val dayPayments = paymentsByDate[opDate].orEmpty()

            val ridesCount = max(dayRides.size, serverDoc?.completedRidesCount ?: 0)

            var cashCollectedFromRides = 0
            var digitalCollectedFromRides = 0
            var totalCommFromRides = 0
            var preDeductedFromRides = 0
            var cashCommOwedFromRides = 0

            dayRides.forEach { ride ->
                val comm = ride.commissionPkr.takeIf { it > 0 } ?: commissionForFare(ride.grossFarePkr)
                totalCommFromRides += comm
                if (ride.commissionAlreadyDeducted) {
                    digitalCollectedFromRides += ride.grossFarePkr
                    preDeductedFromRides += comm
                } else {
                    cashCollectedFromRides += ride.grossFarePkr
                    cashCommOwedFromRides += comm
                }
            }

            val totalCashCollected = max(cashCollectedFromRides, serverDoc?.totalCashCollectedPkr ?: 0)
            val totalDigitalPayments = max(digitalCollectedFromRides, serverDoc?.totalDigitalPaymentsPkr ?: 0)
            val totalCommissionOwed = max(totalCommFromRides, serverDoc?.totalCommissionOwedPkr ?: 0)
            val preDeductedCommission = max(preDeductedFromRides, serverDoc?.preDeductedDigitalCommissionPkr ?: 0)
            val cashCommissionOwed = max(cashCommOwedFromRides, serverDoc?.cashCommissionOwedPkr ?: 0)

            // Only VERIFIED payments count towards reducing payable balance
            val verifiedFromPayments = dayPayments
                .filter { it.status == CommissionPaymentStatus.VERIFIED }
                .sumOf { it.amountPkr }
            val verifiedPaid = max(verifiedFromPayments, serverDoc?.verifiedPaidPkr ?: 0)
                .coerceAtMost(cashCommissionOwed)

            val pendingVerification = dayPayments
                .filter { it.status == CommissionPaymentStatus.PENDING_VERIFICATION }
                .sumOf { it.amountPkr }
            val disputedAmount = dayPayments
                .filter { it.status == CommissionPaymentStatus.DISPUTED }
                .sumOf { it.amountPkr }
            val syncPendingAmount = dayPayments
                .filter { it.status == CommissionPaymentStatus.SYNC_PENDING }
                .sumOf { it.amountPkr }

            val remaining = if (serverDoc?.status == DailySettlementStatus.WAIVED) {
                0
            } else {
                (cashCommissionOwed - verifiedPaid).coerceAtLeast(0)
            }

            val isPriorDay = PakistanTime.isBeforeOperatingDay(opDate, todayDateKey)
            val isOverdue = isPriorDay && remaining > 0

            val resolvedStatus = when {
                serverDoc?.status == DailySettlementStatus.WAIVED -> DailySettlementStatus.WAIVED
                cashCommissionOwed == 0 || remaining == 0 -> DailySettlementStatus.SETTLED
                disputedAmount > 0 || serverDoc?.status == DailySettlementStatus.DISPUTED -> DailySettlementStatus.DISPUTED
                pendingVerification > 0 -> DailySettlementStatus.PENDING_VERIFICATION
                isPriorDay -> DailySettlementStatus.DUE
                else -> DailySettlementStatus.OPEN
            }

            DailyDriverSettlementSummary(
                driverUid = driverUid,
                driverName = driverName.ifBlank { dayRides.firstOrNull()?.driverName ?: "Driver" },
                driverPlate = driverPlate.ifBlank { dayRides.firstOrNull()?.driverPlate ?: "" },
                operatingDate = opDate,
                completedRidesCount = ridesCount,
                totalCashCollectedPkr = totalCashCollected,
                totalDigitalPaymentsPkr = totalDigitalPayments,
                totalCommissionOwedPkr = totalCommissionOwed,
                preDeductedDigitalCommissionPkr = preDeductedCommission,
                cashCommissionOwedPkr = cashCommissionOwed,
                verifiedPaidPkr = verifiedPaid,
                pendingVerificationPkr = pendingVerification,
                disputedPkr = disputedAmount,
                syncPendingPkr = syncPendingAmount,
                remainingPayablePkr = remaining,
                status = resolvedStatus,
                isOverdueDay = isOverdue
            )
        }

        val todaySummary = summaries.firstOrNull { it.operatingDate == todayDateKey }
        val previousDaysOutstanding = summaries
            .filter { PakistanTime.isBeforeOperatingDay(it.operatingDate, todayDateKey) }
            .sumOf { it.remainingPayablePkr }
        val todayOutstanding = todaySummary?.remainingPayablePkr ?: 0
        val totalOutstanding = summaries.sumOf { it.remainingPayablePkr }
        val oldestDueDateKey = summaries
            .filter { it.remainingPayablePkr > 0 }
            .minByOrNull { it.operatingDate }
            ?.operatingDate
            ?: todaySummary?.operatingDate

        val pendingVerificationTotal = summaries.sumOf { it.pendingVerificationPkr }
        val disputedCount = payments.count { it.status == CommissionPaymentStatus.DISPUTED }
        val syncPendingCount = payments.count { it.status == CommissionPaymentStatus.SYNC_PENDING }
        val isLocked = driverExplicitBlocked || previousDaysOutstanding > 0

        return DriverSettlementOverview(
            todayDateKey = todayDateKey,
            summaries = summaries,
            todaySummary = todaySummary,
            previousDaysOutstandingPkr = previousDaysOutstanding,
            todayOutstandingPkr = todayOutstanding,
            totalOutstandingPkr = totalOutstanding,
            pendingVerificationTotalPkr = pendingVerificationTotal,
            disputedCount = disputedCount,
            syncPendingCount = syncPendingCount,
            isRideAcceptanceLocked = isLocked,
            oldestDueDateKey = oldestDueDateKey
        )
    }

    fun validateSubmission(
        amountPkr: Int,
        method: SettlementPaymentMethod,
        referenceNumber: String,
        idempotencyKey: String,
        remainingPayableForDatePkr: Int,
        existingPayments: List<CommissionPaymentItem>
    ): PaymentValidationResult {
        val cleanRef = referenceNumber.trim()
        if (cleanRef.length < 3) {
            return PaymentValidationResult.Invalid(ValidationFailureReason.EMPTY_OR_SHORT_REFERENCE)
        }
        if (amountPkr <= 0 || amountPkr > 10_000_000) {
            return PaymentValidationResult.Invalid(ValidationFailureReason.INVALID_AMOUNT)
        }
        if (remainingPayableForDatePkr <= 0 || amountPkr > remainingPayableForDatePkr) {
            return PaymentValidationResult.Invalid(ValidationFailureReason.OVERPAYMENT_EXCEEDS_DUE)
        }
        if (existingPayments.any { it.idempotencyKey == idempotencyKey }) {
            return PaymentValidationResult.Invalid(ValidationFailureReason.DUPLICATE_IDEMPOTENCY)
        }
        val duplicateRef = existingPayments.any { existing ->
            existing.status != CommissionPaymentStatus.REJECTED &&
                existing.method == method &&
                existing.referenceNumber.trim().equals(cleanRef, ignoreCase = true)
        }
        if (duplicateRef) {
            return PaymentValidationResult.Invalid(ValidationFailureReason.DUPLICATE_REFERENCE)
        }
        return PaymentValidationResult.Valid
    }
}
