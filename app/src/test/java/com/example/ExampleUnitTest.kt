package com.example

import com.example.data.local.OwnerAuthManager
import com.example.model.CommissionPaymentItem
import com.example.model.CommissionPaymentStatus
import com.example.model.CommissionSettlementCalculator
import com.example.model.DailySettlementStatus
import com.example.model.PakistanTime
import com.example.model.PaymentValidationResult
import com.example.model.RideStatus
import com.example.model.SettlementPaymentMethod
import com.example.model.SettlementRideFact
import com.example.model.ValidationFailureReason
import com.example.model.VehicleType
import com.example.model.VerificationStatus
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun ownerAuthManager_normalizesUrduAndArabicIndicDigits() {
        assertEquals("73194682", OwnerAuthManager.normalizeDigits("۷۳۱۹۴۶۸۲"))
        assertEquals("73194682", OwnerAuthManager.normalizeDigits("٧٣١٩٤٦٨٢"))
        assertEquals("1234", OwnerAuthManager.normalizeDigits(" 12-34 "))
        assertNotEquals(OwnerAuthManager.newSessionToken(), OwnerAuthManager.newSessionToken())
    }

    @Test
    fun commissionSplit_calculatesExactTenPercentAndNinetyPercentNet() {
        val sampleFares = listOf(
            100 to Pair(10, 90),
            140 to Pair(14, 126),
            340 to Pair(34, 306),
            345 to Pair(35, 310),
            555 to Pair(56, 499)
        )
        sampleFares.forEach { (gross, expected) ->
            val commission = CommissionSettlementCalculator.commissionForFare(gross)
            val netDriver = gross - commission
            assertEquals(expected.first, commission)
            assertEquals(expected.second, netDriver)
            assertEquals(gross, commission + netDriver)
        }
    }

    @Test
    fun vehicleCategories_andStatuses_preserveAllSixCommercialTiers() {
        assertEquals(
            listOf(
                VehicleType.BIKE,
                VehicleType.RICKSHAW,
                VehicleType.MINI,
                VehicleType.SEDAN,
                VehicleType.AC_SEDAN,
                VehicleType.FAMILY_VAN
            ),
            VehicleType.entries
        )
        assertEquals(RideStatus.DRIVER_ASSIGNED, RideStatus.fromCode("DRIVER_ASSIGNED"))
        assertEquals(VerificationStatus.APPROVED, VerificationStatus.fromCode("APPROVED"))
    }

    @Test
    fun dailySettlement_cashAndDigitalRides_neverDoubleChargeDigitalAndDoNotLockSameDay() {
        val today = "2026-11-26"
        val rides = listOf(
            SettlementRideFact(
                tripKey = "t_cash",
                driverUid = "drv_1",
                driverName = "Ali",
                driverPlate = "LEA-1234",
                grossFarePkr = 340,
                commissionPkr = 34,
                paymentMethod = "CASH",
                commissionAlreadyDeducted = false,
                operatingDate = today
            ),
            SettlementRideFact(
                tripKey = "t_dig",
                driverUid = "drv_1",
                driverName = "Ali",
                driverPlate = "LEA-1234",
                grossFarePkr = 500,
                commissionPkr = 50,
                paymentMethod = "DEMO_WALLET",
                commissionAlreadyDeducted = true,
                operatingDate = today
            )
        )

        val overview = CommissionSettlementCalculator.computeDriverOverview(
            driverUid = "drv_1",
            driverName = "Ali",
            driverPlate = "LEA-1234",
            rides = rides,
            todayDateKey = today
        )

        val day = overview.todaySummary!!
        assertEquals(2, day.completedRidesCount)
        assertEquals(340, day.totalCashCollectedPkr)
        assertEquals(500, day.totalDigitalPaymentsPkr)
        assertEquals(84, day.totalCommissionOwedPkr)
        assertEquals(50, day.preDeductedDigitalCommissionPkr)
        assertEquals(34, day.cashCommissionOwedPkr)
        assertEquals(34, day.remainingPayablePkr)
        assertEquals(0, overview.previousDaysOutstandingPkr)
        assertEquals(34, overview.todayOutstandingPkr)
        assertFalse(overview.isRideAcceptanceLocked)
    }

    @Test
    fun dailySettlement_midnightRolloverLocksPreviousDayUntilVerifiedPayment() {
        val yesterday = "2026-11-25"
        val today = "2026-11-26"
        val rides = listOf(
            SettlementRideFact(
                tripKey = "t_prev",
                driverUid = "drv_2",
                driverName = "Bilal",
                driverPlate = "KHI-9988",
                grossFarePkr = 400,
                commissionPkr = 40,
                paymentMethod = "CASH",
                commissionAlreadyDeducted = false,
                operatingDate = yesterday
            )
        )

        // Pending/Disputed/Rejected/SyncPending must NEVER unlock or mark paid
        val unverifiedPayments = listOf(
            CommissionPaymentItem("p1", "drv_2", "Bilal", "KHI-9988", yesterday, 40, SettlementPaymentMethod.JAZZCASH, "JC-001", null, "k1", CommissionPaymentStatus.PENDING_VERIFICATION),
            CommissionPaymentItem("p2", "drv_2", "Bilal", "KHI-9988", yesterday, 40, SettlementPaymentMethod.EASYPAISA, "EP-002", null, "k2", CommissionPaymentStatus.DISPUTED),
            CommissionPaymentItem("p3", "drv_2", "Bilal", "KHI-9988", yesterday, 40, SettlementPaymentMethod.BANK_TRANSFER, "BK-003", null, "k3", CommissionPaymentStatus.REJECTED),
            CommissionPaymentItem("p4", "drv_2", "Bilal", "KHI-9988", yesterday, 40, SettlementPaymentMethod.OWNER_CASH, "OC-004", null, "k4", CommissionPaymentStatus.SYNC_PENDING)
        )
        val lockedOverview = CommissionSettlementCalculator.computeDriverOverview(
            driverUid = "drv_2",
            driverName = "Bilal",
            driverPlate = "KHI-9988",
            rides = rides,
            payments = unverifiedPayments,
            todayDateKey = today
        )
        assertEquals(40, lockedOverview.previousDaysOutstandingPkr)
        assertTrue(lockedOverview.isRideAcceptanceLocked)
        assertEquals(DailySettlementStatus.DISPUTED, lockedOverview.summaries.first().status)

        // Partial verified keeps driver locked
        val partialPayments = listOf(
            CommissionPaymentItem("p5", "drv_2", "Bilal", "KHI-9988", yesterday, 15, SettlementPaymentMethod.JAZZCASH, "JC-010", null, "k5", CommissionPaymentStatus.VERIFIED)
        )
        val partialOverview = CommissionSettlementCalculator.computeDriverOverview(
            driverUid = "drv_2",
            driverName = "Bilal",
            driverPlate = "KHI-9988",
            rides = rides,
            payments = partialPayments,
            todayDateKey = today
        )
        assertEquals(25, partialOverview.previousDaysOutstandingPkr)
        assertTrue(partialOverview.isRideAcceptanceLocked)

        // Full verified settles day and unlocks ride acceptance
        val fullPayments = partialPayments + CommissionPaymentItem(
            "p6", "drv_2", "Bilal", "KHI-9988", yesterday, 25, SettlementPaymentMethod.OWNER_CASH, "OC-011", null, "k6", CommissionPaymentStatus.VERIFIED
        )
        val unlockedOverview = CommissionSettlementCalculator.computeDriverOverview(
            driverUid = "drv_2",
            driverName = "Bilal",
            driverPlate = "KHI-9988",
            rides = rides,
            payments = fullPayments,
            todayDateKey = today
        )
        assertEquals(0, unlockedOverview.previousDaysOutstandingPkr)
        assertFalse(unlockedOverview.isRideAcceptanceLocked)
        assertEquals(DailySettlementStatus.SETTLED, unlockedOverview.summaries.first().status)
    }

    @Test
    fun commissionValidation_guardsReferenceAmountOverpaymentAndDuplicates() {
        val existing = listOf(
            CommissionPaymentItem("p1", "drv_1", "Ali", "LEA-1", "2026-11-25", 20, SettlementPaymentMethod.JAZZCASH, "TID-991", null, "idem_1", CommissionPaymentStatus.PENDING_VERIFICATION),
            CommissionPaymentItem("p2", "drv_1", "Ali", "LEA-1", "2026-11-25", 20, SettlementPaymentMethod.EASYPAISA, "EP-777", null, "idem_2", CommissionPaymentStatus.REJECTED)
        )

        assertEquals(
            PaymentValidationResult.Invalid(ValidationFailureReason.EMPTY_OR_SHORT_REFERENCE),
            CommissionSettlementCalculator.validateSubmission(20, SettlementPaymentMethod.JAZZCASH, "ab", "k_new", 40, existing)
        )
        assertEquals(
            PaymentValidationResult.Invalid(ValidationFailureReason.INVALID_AMOUNT),
            CommissionSettlementCalculator.validateSubmission(0, SettlementPaymentMethod.JAZZCASH, "TID-123", "k_new", 40, existing)
        )
        assertEquals(
            PaymentValidationResult.Invalid(ValidationFailureReason.OVERPAYMENT_EXCEEDS_DUE),
            CommissionSettlementCalculator.validateSubmission(45, SettlementPaymentMethod.JAZZCASH, "TID-123", "k_new", 40, existing)
        )
        assertEquals(
            PaymentValidationResult.Invalid(ValidationFailureReason.DUPLICATE_IDEMPOTENCY),
            CommissionSettlementCalculator.validateSubmission(20, SettlementPaymentMethod.JAZZCASH, "TID-123", "idem_1", 40, existing)
        )
        assertEquals(
            PaymentValidationResult.Invalid(ValidationFailureReason.DUPLICATE_REFERENCE),
            CommissionSettlementCalculator.validateSubmission(20, SettlementPaymentMethod.JAZZCASH, "tid-991", "k_new", 40, existing)
        )
        // Reusing a rejected reference on a fresh submission is allowed
        assertEquals(
            PaymentValidationResult.Valid,
            CommissionSettlementCalculator.validateSubmission(20, SettlementPaymentMethod.EASYPAISA, "EP-777", "k_retry", 40, existing)
        )
        assertEquals(4, SettlementPaymentMethod.entries.size)
    }

    @Test
    fun pakistanTime_convertsUtcMidnightBoundaryToKarachiDate() {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.NOVEMBER, 25, 19, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // 19:30 UTC == 00:30 next day in Asia/Karachi (UTC+5)
        assertEquals("2026-11-26", PakistanTime.dateKeyForMillis(utcCal.timeInMillis))
        assertTrue(PakistanTime.isBeforeOperatingDay("2026-11-25", "2026-11-26"))
        assertFalse(PakistanTime.isBeforeOperatingDay("2026-11-26", "2026-11-26"))
    }
}

