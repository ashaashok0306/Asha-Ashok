package com.example

import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ApniSawariDatabase
import com.example.data.local.FareConfigEntity
import com.example.data.local.OwnerAuthManager
import com.example.data.local.PreferencesManager
import com.example.data.repository.ApniSawariRepository
import com.example.model.PaymentMethod
import com.example.model.VehicleType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches Apni Sawari`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Apni Sawari", appName)
    }

    @Test
    fun `auth gate displays Splash then Google Sign-In Screen with Urdu RTL toggle and zero hardcoded owner secrets`() {
        composeTestRule.waitUntilAtLeastOneExists(hasTestTag("splash_skip_button"), 5000)
        composeTestRule.onNodeWithTag("splash_skip_button").performClick()

        composeTestRule.waitUntilAtLeastOneExists(hasTestTag("google_signin_button"), 5000)
        composeTestRule.onNodeWithTag("google_signin_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("73194682").assertDoesNotExist()
        composeTestRule.onNodeWithTag("owner_logout_button").assertDoesNotExist()

        // Switch to Urdu on AuthScreen
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auth_urdu_chip").performScrollTo().performClick()
        composeTestRule.waitUntilAtLeastOneExists(hasText("گوگل کے ساتھ جاری رکھیں"), 10000)

        // Switch back to English
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auth_english_chip").performScrollTo().performClick()
        composeTestRule.waitUntilAtLeastOneExists(hasText("Continue with Google"), 10000)
    }

    @Test
    fun `local sandbox isolation and fare estimation work without polluting public mode`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = ApniSawariDatabase.getInstance(context)
        val prefs = PreferencesManager(context)
        val repo = ApniSawariRepository(db, prefs)

        repo.ensureBaseRatesSeeded()
        repo.ensureTestSandboxSeeded()

        // Public mode partition remains clean (0 balance, 0 demo drivers)
        assertEquals(0, repo.observeWalletBalance(isTestData = false).first())
        assertEquals(0, repo.observeAllDrivers(isTestData = false).first().size)

        // Test mode partition contains isolated sandbox seed
        assertEquals(1500, repo.observeWalletBalance(isTestData = true).first())
        assertTrue(repo.observeAllDrivers(isTestData = true).first().isNotEmpty())

        // Verify fare calculation across vehicle tiers
        val bikeFare = repo.calculateFarePkr(5.0, FareConfigEntity(VehicleType.BIKE.id, 60, 18, 90))
        val sedanFare = repo.calculateFarePkr(5.0, FareConfigEntity(VehicleType.SEDAN.id, 240, 58, 350))
        assertTrue(bikeFare in 90..300)
        assertTrue(sedanFare > bikeFare)

        // Verify booking creation works cleanly in local sandbox
        val rideId = repo.bookPassengerRide(
            passengerId = 1L,
            passengerName = "Tariq Mahmood",
            cityId = "lahore",
            pickup = "Liberty Market",
            dropoff = "DHA Phase 5",
            distanceKm = 8.4,
            vehicleType = VehicleType.RICKSHAW,
            farePkr = 340,
            paymentMethod = PaymentMethod.CASH,
            isTestData = true
        )
        assertTrue(rideId > 0L)

        // Verify OwnerAuthManager digit normalization
        assertEquals("12345678", OwnerAuthManager.normalizeDigits("١٢٣٤٥٦٧٨"))

        // Verify vehicle-scoped test request creation and 10% commission settlement math
        repo.generateTestPassengerRequest("karachi", VehicleType.SEDAN)
        val openReqs = repo.observeOpenRequests(isTestData = true).first()
        assertTrue(openReqs.any { it.cityId == "karachi" && it.vehicleType == VehicleType.SEDAN.id })

        val ownerBalBefore = repo.observeOwnerWalletBalance(isTestData = true).first()
        val tripRideId = repo.bookPassengerRide(
            passengerId = 1L,
            passengerName = "Sana Tariq",
            cityId = "lahore",
            pickup = "Gulberg",
            dropoff = "Airport",
            distanceKm = 9.0,
            vehicleType = VehicleType.MINI,
            farePkr = 500,
            paymentMethod = PaymentMethod.CASH,
            isTestData = true
        )
        assertTrue(repo.assignTestDriver(tripRideId))
        repo.advanceRideStatus(tripRideId, com.example.model.RideStatus.DRIVER_ARRIVED)
        repo.advanceRideStatus(tripRideId, com.example.model.RideStatus.IN_PROGRESS)
        repo.advanceRideStatus(tripRideId, com.example.model.RideStatus.COMPLETED)
        val ownerBalAfter = repo.observeOwnerWalletBalance(isTestData = true).first()
        assertEquals(ownerBalBefore + 50, ownerBalAfter)
    }

    @Test
    fun `fcm notification channel, app check initialization, and live owner strings work cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.data.remote.AppCheckInitializer.configureAppCheck(context, null)
        com.example.data.remote.ApniSawariMessagingService.ensureRideNotificationChannel(context)

        val channelId = context.getString(R.string.default_notification_channel_id)
        assertEquals("apni_sawari_rides", channelId)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val channel = manager.getNotificationChannel(channelId)
        assertTrue(channel != null)
        assertEquals(android.app.NotificationManager.IMPORTANCE_HIGH, channel.importance)

        val en = com.example.ui.i18n.englishStrings()
        val ur = com.example.ui.i18n.urduStrings()
        assertEquals("LIVE CLOUD", en.ownerLiveBadge)
        assertEquals("لائیو کلاؤڈ", ur.ownerLiveBadge)
        assertTrue(en.openOwnerPortalButton.isNotBlank())
        assertTrue(ur.openOwnerPortalButton.isNotBlank())
        assertTrue(en.signInCancelledMsg.isNotBlank())
        assertTrue(ur.signInCancelledMsg.isNotBlank())
    }

    @Test
    fun `owner session uid persists cleanly in DataStore and ADMINS tab exists`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesManager(context)

        prefs.setOwnerSessionUid("owner_uid_123")
        assertEquals("owner_uid_123", prefs.preferencesFlow.first().ownerSessionUid)

        prefs.setOwnerSessionUid(null)
        assertEquals(null, prefs.preferencesFlow.first().ownerSessionUid)

        assertTrue(com.example.model.OwnerUsersTab.entries.contains(com.example.model.OwnerUsersTab.ADMINS))
    }

    @Test
    fun `driver withdrawal workflow strings and support email metadata are bilingual and valid`() {
        val en = com.example.ui.i18n.englishStrings()
        val ur = com.example.ui.i18n.urduStrings()

        assertTrue(en.driverWalletBalanceTitle.isNotBlank())
        assertTrue(ur.driverWalletBalanceTitle.isNotBlank())
        assertTrue(en.submitWithdrawalButton.isNotBlank())
        assertTrue(ur.submitWithdrawalButton.isNotBlank())
        assertEquals("Requested", en.withdrawalStatusLabel("REQUESTED"))
        assertEquals("Paid", en.withdrawalStatusLabel("PAID"))
        assertEquals("ادا شدہ", ur.withdrawalStatusLabel("PAID"))

        assertEquals("ashaashok030622@gmail.com", en.supportEmailAddress)
        assertEquals("ashaashok030622@gmail.com", ur.supportEmailAddress)
        assertTrue(en.contactSupportButton.isNotBlank())
        assertTrue(ur.contactSupportButton.isNotBlank())

        val sampleWithdrawal = com.example.data.remote.WithdrawalRequestDoc(
            id = "w1",
            userId = "u1",
            role = "DRIVER",
            amountPkr = 500,
            methodLabel = "JazzCash",
            accountReference = "0300-1234567",
            status = "REQUESTED"
        )
        assertEquals("DRIVER", sampleWithdrawal.role)
        assertEquals(500, sampleWithdrawal.amountPkr)
    }

    @Test
    fun `daily commission settlement strings and Firestore payload mapping are bilingual and complete`() {
        val en = com.example.ui.i18n.englishStrings()
        val ur = com.example.ui.i18n.urduStrings()

        assertTrue(en.commissionSettlement.settlementBlockedTitle.isNotBlank())
        assertTrue(ur.commissionSettlement.settlementBlockedTitle.isNotBlank())
        assertTrue(en.commissionSettlement.verifyAndUnlockButton.isNotBlank())
        assertTrue(ur.commissionSettlement.verifyAndUnlockButton.isNotBlank())

        com.example.model.SettlementPaymentMethod.entries.forEach { method ->
            assertTrue(en.settlementMethodLabel(method).isNotBlank())
            assertTrue(ur.settlementMethodLabel(method).isNotBlank())
        }
        com.example.model.CommissionPaymentStatus.entries.forEach { status ->
            assertTrue(en.paymentStatusLabel(status).isNotBlank())
            assertTrue(ur.paymentStatusLabel(status).isNotBlank())
        }
        com.example.model.DailySettlementStatus.entries.forEach { status ->
            assertTrue(en.dailyStatusLabel(status).isNotBlank())
            assertTrue(ur.dailyStatusLabel(status).isNotBlank())
        }

        val doc = com.example.data.remote.CommissionPaymentDoc(
            id = "cp_test_1",
            paymentId = "cp_test_1",
            driverUid = "uid_driver_1",
            driverName = "",
            driverPlate = "",
            operatingDate = "2026-11-25",
            amountPkr = 34,
            method = com.example.model.SettlementPaymentMethod.OWNER_CASH.code,
            referenceNumber = "CASH-20261125",
            proofUri = null,
            idempotencyKey = "idem_key_1",
            status = com.example.model.CommissionPaymentStatus.PENDING_VERIFICATION.code,
            driverNote = "Handed to owner"
        )
        val payload = doc.toCreateMap()
        assertEquals("Driver", payload["driverName"])
        assertEquals("N/A", payload["driverPlate"])
        assertEquals("PENDING_VERIFICATION", payload["status"])
        assertEquals("OWNER_CASH", payload["method"])
        assertTrue(payload.containsKey("createdAt"))
        assertTrue(payload.containsKey("updatedAt"))
    }

    @Test
    fun `owner withdrawal with account ref and test driver payout debit preserve sandbox isolation`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, ApniSawariDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = PreferencesManager(context)
            val repo = ApniSawariRepository(db, prefs)

            repo.ensureBaseRatesSeeded()
            repo.ensureTestSandboxSeeded()

            val ownerBalBefore = repo.observeOwnerWalletBalance(isTestData = true).first()
            repo.recordOwnerWithdrawal(
                amountPkr = 20,
                methodLabel = "JazzCash",
                accountReference = "0300-5551234",
                isTestData = true
            )
            assertEquals(ownerBalBefore - 20, repo.observeOwnerWalletBalance(isTestData = true).first())
            assertEquals(0, repo.observeOwnerWalletBalance(isTestData = false).first())

            val driverBalBefore = repo.observeWalletBalance(isTestData = true).first()
            repo.recordTestWithdrawalDebit(
                amountPkr = 250,
                methodLabel = "Easypaisa",
                accountReference = "0345-9998877"
            )
            assertEquals(driverBalBefore - 250, repo.observeWalletBalance(isTestData = true).first())
            assertEquals(0, repo.observeWalletBalance(isTestData = false).first())

            val en = com.example.ui.i18n.englishStrings()
            val ur = com.example.ui.i18n.urduStrings()
            assertTrue(en.bankTransferLabel.isNotBlank())
            assertTrue(ur.bankTransferLabel.isNotBlank())
            assertTrue(en.ownerWithdrawalAccountLabel.isNotBlank())
            assertTrue(ur.ownerWithdrawalAccountLabel.isNotBlank())
            assertTrue(en.withdrawalGatewayHonestNotice.isNotBlank())
            assertTrue(ur.withdrawalGatewayHonestNotice.isNotBlank())
            assertTrue(en.paymentLabel(PaymentMethod.JAZZCASH_DEMO, isTestMode = false).contains("Manual"))
            assertTrue(ur.paymentLabel(PaymentMethod.EASYPAISA_DEMO, isTestMode = false).contains("دستی"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `play store privacy policy, account deletion strings, and session cleanup work cleanly`() = runBlocking {
        val en = com.example.ui.i18n.englishStrings()
        val ur = com.example.ui.i18n.urduStrings()

        assertTrue(en.privacyPolicyTitle.isNotBlank())
        assertTrue(ur.privacyPolicyTitle.isNotBlank())
        assertTrue(en.privacyPolicyBody.contains("ashaashok030622@gmail.com"))
        assertTrue(ur.privacyPolicyBody.contains("ashaashok030622@gmail.com"))
        assertTrue(en.deleteAccountButton.isNotBlank())
        assertTrue(ur.deleteAccountButton.isNotBlank())
        assertTrue(en.deleteAccountReauthError.isNotBlank())
        assertTrue(ur.deleteAccountReauthError.isNotBlank())

        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesManager(context)
        prefs.setOwnerSessionUid("owner_tmp_uid")
        prefs.setTestMode(true)
        prefs.clearAccountSession()

        val afterClear = prefs.preferencesFlow.first()
        assertEquals(null, afterClear.ownerSessionUid)
        assertEquals(false, afterClear.isTestMode)
        assertEquals(false, afterClear.hasCompletedOnboarding)
    }

    @Test
    fun `all six vehicle categories seed missing fare configs and resolve bilingual labels`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, ApniSawariDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = PreferencesManager(context)
            val repo = ApniSawariRepository(db, prefs)

            // Simulate upgrade from legacy 4-tier fares with a customized BIKE rate
            db.fareConfigDao().upsertAll(
                listOf(
                    FareConfigEntity(VehicleType.BIKE.id, baseFarePkr = 75, perKmPkr = 20, minFarePkr = 100),
                    FareConfigEntity(VehicleType.RICKSHAW.id, baseFarePkr = 100, perKmPkr = 28, minFarePkr = 150),
                    FareConfigEntity(VehicleType.MINI.id, baseFarePkr = 160, perKmPkr = 42, minFarePkr = 240),
                    FareConfigEntity(VehicleType.SEDAN.id, baseFarePkr = 240, perKmPkr = 58, minFarePkr = 350)
                )
            )
            repo.ensureBaseRatesSeeded()

            val seeded = repo.fareConfigsFlow.first().associateBy { it.vehicleType }
            assertEquals(6, seeded.size)
            assertEquals(75, seeded[VehicleType.BIKE.id]?.baseFarePkr)
            assertTrue(seeded.containsKey(VehicleType.AC_SEDAN.id))
            assertTrue(seeded.containsKey(VehicleType.FAMILY_VAN.id))

            val en = com.example.ui.i18n.englishStrings()
            val ur = com.example.ui.i18n.urduStrings()
            VehicleType.entries.forEach { vt ->
                assertTrue(en.vehicleTitle(vt).isNotBlank())
                assertTrue(en.vehicleDesc(vt).isNotBlank())
                assertTrue(ur.vehicleTitle(vt).isNotBlank())
                assertTrue(ur.vehicleDesc(vt).isNotBlank())
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun `assigned ride preserves driver profile, vehicle model, phone, and bilingual SOS actions`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, ApniSawariDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = PreferencesManager(context)
            val repo = ApniSawariRepository(db, prefs)

            repo.ensureBaseRatesSeeded()
            repo.ensureTestSandboxSeeded()

            val rideId = repo.bookPassengerRide(
                passengerId = 1L,
                passengerName = "Zainab Noor",
                cityId = "lahore",
                pickup = "Gulberg",
                dropoff = "Liberty",
                distanceKm = 3.5,
                vehicleType = VehicleType.RICKSHAW,
                farePkr = 220,
                paymentMethod = PaymentMethod.CASH,
                isTestData = true
            )
            assertTrue(repo.assignTestDriver(rideId))

            val updatedRide = repo.observeAllRides(isTestData = true).first().first { it.id == rideId }
            assertTrue(updatedRide.driverPhone.isNotBlank())
            assertTrue(updatedRide.driverVehicleModel.isNotBlank())
            assertTrue(updatedRide.driverPlate.isNotBlank())

            val en = com.example.ui.i18n.englishStrings()
            val ur = com.example.ui.i18n.urduStrings()
            assertTrue(en.sosCallRescueButton.contains("15"))
            assertTrue(ur.sosCallRescueButton.contains("15"))
            assertTrue(en.sosShareTripButton.isNotBlank())
            assertTrue(ur.sosShareTripButton.isNotBlank())
            assertTrue(en.noPhoneDialerMsg.isNotBlank())
            assertTrue(ur.noPhoneDialerMsg.isNotBlank())
        } finally {
            db.close()
        }
    }
}



