package com.example.data.repository

import com.example.data.local.ApniSawariDatabase
import com.example.data.local.DriverEntity
import com.example.data.local.FareConfigEntity
import com.example.data.local.OwnerWalletTransactionEntity
import com.example.data.local.PassengerEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.RideEntity
import com.example.data.local.UserPreferences
import com.example.data.local.WalletTransactionEntity
import com.example.model.AppLanguage
import com.example.model.PakistanCities
import com.example.model.PaymentMethod
import com.example.model.RideStatus
import com.example.model.UserRole
import com.example.model.VehicleType
import com.example.model.VerificationStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

class ApniSawariRepository(
    private val db: ApniSawariDatabase,
    private val prefs: PreferencesManager
) {
    private val passengerDao = db.passengerDao()
    private val rideDao = db.rideDao()
    private val driverDao = db.driverDao()
    private val walletDao = db.walletDao()
    private val ownerWalletDao = db.ownerWalletDao()
    private val fareDao = db.fareConfigDao()

    val preferencesFlow: Flow<UserPreferences> = prefs.preferencesFlow
    val fareConfigsFlow: Flow<List<FareConfigEntity>> = fareDao.observeFareConfigs()

    fun observeAllPassengers(isTestData: Boolean): Flow<List<PassengerEntity>> =
        passengerDao.observeAllPassengers(isTestData)

    fun observePassengerById(passengerId: Long, isTestData: Boolean): Flow<PassengerEntity?> =
        passengerDao.observePassengerById(passengerId, isTestData)

    fun observeAllRides(isTestData: Boolean): Flow<List<RideEntity>> =
        rideDao.observeAllRides(isTestData)

    fun observePassengerRides(isTestData: Boolean): Flow<List<RideEntity>> =
        rideDao.observePassengerRides(isTestData)

    fun observePassengerActiveRide(isTestData: Boolean): Flow<RideEntity?> =
        rideDao.observePassengerActiveRide(isTestData)

    fun observeOpenRequests(isTestData: Boolean): Flow<List<RideEntity>> =
        rideDao.observeOpenRequests(isTestData)

    fun observeAllDrivers(isTestData: Boolean): Flow<List<DriverEntity>> =
        driverDao.observeAllDrivers(isTestData)

    fun observeWalletTransactions(isTestData: Boolean): Flow<List<WalletTransactionEntity>> =
        walletDao.observeTransactions(isTestData)

    fun observeWalletBalance(isTestData: Boolean): Flow<Int> =
        walletDao.observeBalance(isTestData)

    fun observeOwnerWalletTransactions(isTestData: Boolean): Flow<List<OwnerWalletTransactionEntity>> =
        ownerWalletDao.observeOwnerTransactions(isTestData)

    fun observeOwnerWalletBalance(isTestData: Boolean): Flow<Int> =
        ownerWalletDao.observeOwnerBalance(isTestData)

    fun observeDriverById(driverId: Long, isTestData: Boolean): Flow<DriverEntity?> =
        driverDao.observeDriverById(driverId, isTestData)

    fun observeDriverActiveRide(driverId: Long, isTestData: Boolean): Flow<RideEntity?> =
        rideDao.observeDriverActiveRide(driverId, isTestData)

    fun observeDriverCompletedRides(driverId: Long, isTestData: Boolean): Flow<List<RideEntity>> =
        rideDao.observeDriverCompletedRides(driverId, isTestData)

    /**
     * Public Mode startup only ensures base vehicle fare rates exist.
     * No fake passengers, fake drivers, fake rides, or fake wallet balances are ever created in Public Mode.
     */
    suspend fun ensureBaseRatesSeeded() {
        val existingIds = fareDao.observeFareConfigs().first().map { it.vehicleType }.toSet()
        val missingFares = defaultFareConfigs().filter { it.vehicleType !in existingIds }
        if (missingFares.isNotEmpty()) {
            fareDao.upsertAll(missingFares)
        }
    }

    /**
     * Ensures isolated Test Mode sandbox data exists ONLY inside isTestData = true partition.
     */
    suspend fun ensureTestSandboxSeeded() {
        ensureBaseRatesSeeded()
        val existingDrivers = driverDao.observeAllDrivers(isTestData = true).first()
        if (existingDrivers.isEmpty()) {
            seedTestSandboxData()
        }
    }

    suspend fun resetTestSandboxData() {
        rideDao.clearTestData()
        driverDao.clearTestData()
        passengerDao.clearTestData()
        walletDao.clearTestData()
        ownerWalletDao.clearTestData()
        fareDao.upsertAll(defaultFareConfigs())
        seedTestSandboxData()
    }

    private fun defaultFareConfigs(): List<FareConfigEntity> = listOf(
        FareConfigEntity(VehicleType.BIKE.id, baseFarePkr = 60, perKmPkr = 18, minFarePkr = 90),
        FareConfigEntity(VehicleType.RICKSHAW.id, baseFarePkr = 100, perKmPkr = 28, minFarePkr = 150),
        FareConfigEntity(VehicleType.MINI.id, baseFarePkr = 160, perKmPkr = 42, minFarePkr = 240),
        FareConfigEntity(VehicleType.SEDAN.id, baseFarePkr = 210, perKmPkr = 50, minFarePkr = 300),
        FareConfigEntity(VehicleType.AC_SEDAN.id, baseFarePkr = 260, perKmPkr = 62, minFarePkr = 380),
        FareConfigEntity(VehicleType.FAMILY_VAN.id, baseFarePkr = 340, perKmPkr = 75, minFarePkr = 480)
    )

    private suspend fun seedTestSandboxData() {
        val now = System.currentTimeMillis()
        val testPassengerId = passengerDao.insertPassenger(
            PassengerEntity(
                fullName = "Test Passenger",
                phone = "0300-0000101",
                city = "Lahore",
                totalRides = 2,
                totalSpentPkr = 480,
                isTestData = true,
                createdAt = now - 600_000L
            )
        )
        passengerDao.insertPassenger(
            PassengerEntity(
                fullName = "Test Rider Two",
                phone = "0321-0000202",
                city = "Karachi",
                totalRides = 1,
                totalSpentPkr = 250,
                isTestData = true,
                createdAt = now - 500_000L
            )
        )

        val d1 = driverDao.insertDriver(
            DriverEntity(
                fullName = "Test Driver Bike",
                city = "Lahore",
                phone = "0300-1110001",
                cnic = "35202-0000001-1",
                licenseNumber = "TST-1001",
                vehicleType = VehicleType.BIKE.id,
                vehicleModel = "Honda CG 125",
                plateNumber = "TST-101",
                verificationStatus = VerificationStatus.APPROVED.code,
                rating = 4.9,
                totalTrips = 1,
                earningsPkr = 126,
                isOnline = true,
                isTestData = true,
                createdAt = now - 500_000L
            )
        )
        val d2 = driverDao.insertDriver(
            DriverEntity(
                fullName = "Test Driver Rickshaw",
                city = "Lahore",
                phone = "0321-1110002",
                cnic = "35201-0000002-3",
                licenseNumber = "TST-1002",
                vehicleType = VehicleType.RICKSHAW.id,
                vehicleModel = "Sazgar Auto",
                plateNumber = "TST-202",
                verificationStatus = VerificationStatus.APPROVED.code,
                rating = 4.8,
                totalTrips = 1,
                earningsPkr = 306,
                isOnline = true,
                isTestData = true,
                createdAt = now - 400_000L
            )
        )
        driverDao.insertDriver(
            DriverEntity(
                fullName = "Test Pending Driver",
                city = "Lahore",
                phone = "0301-1110003",
                cnic = "35202-0000003-5",
                licenseNumber = "TST-1003",
                vehicleType = VehicleType.MINI.id,
                vehicleModel = "Suzuki Alto",
                plateNumber = "TST-303",
                verificationStatus = VerificationStatus.PENDING.code,
                rating = 5.0,
                totalTrips = 0,
                earningsPkr = 0,
                isOnline = false,
                isTestData = true,
                createdAt = now - 200_000L
            )
        )

        prefs.setActiveDriverId(d1)
        prefs.setActivePassengerId(testPassengerId)

        walletDao.insertTransaction(
            WalletTransactionEntity(
                titleEn = "Test Sandbox Credit",
                titleUr = "ٹیسٹ سینڈ باکس بیلنس",
                amountPkr = 1500,
                isCredit = true,
                methodLabel = "TEST",
                isTestData = true,
                createdAt = now - 86_400_000L
            )
        )

        val ride1Id = rideDao.insertRide(
            RideEntity(
                passengerId = testPassengerId,
                passengerName = "Test Passenger",
                cityId = "lahore",
                pickup = "Liberty Market",
                dropoff = "DHA Phase 5",
                distanceKm = 8.4,
                vehicleType = VehicleType.RICKSHAW.id,
                farePkr = 340,
                paymentMethod = PaymentMethod.CASH.code,
                status = RideStatus.COMPLETED.code,
                driverId = d2,
                driverName = "Test Driver Rickshaw",
                driverPlate = "TST-202",
                driverPhone = "0321-1110002",
                driverVehicleModel = "Sazgar Auto",
                driverRating = 4.8,
                ridePin = "7314",
                ratingGiven = 5,
                isPassengerSelfBooked = true,
                isTestData = true,
                createdAt = now - 7_200_000L
            )
        )
        val ride2Id = rideDao.insertRide(
            RideEntity(
                passengerId = testPassengerId,
                passengerName = "Test Passenger",
                cityId = "lahore",
                pickup = "Johar Town",
                dropoff = "Model Town",
                distanceKm = 4.6,
                vehicleType = VehicleType.BIKE.id,
                farePkr = 140,
                paymentMethod = PaymentMethod.DEMO_WALLET.code,
                status = RideStatus.COMPLETED.code,
                driverId = d1,
                driverName = "Test Driver Bike",
                driverPlate = "TST-101",
                driverPhone = "0300-1110001",
                driverVehicleModel = "Honda CG 125",
                driverRating = 4.9,
                ridePin = "2941",
                ratingGiven = 5,
                isPassengerSelfBooked = true,
                isTestData = true,
                createdAt = now - 3_600_000L
            )
        )
        rideDao.insertRide(
            RideEntity(
                passengerId = 0L,
                passengerName = "Test Rider Two",
                cityId = "lahore",
                pickup = "Mall Road",
                dropoff = "Liberty Market",
                distanceKm = 5.2,
                vehicleType = VehicleType.RICKSHAW.id,
                farePkr = 250,
                paymentMethod = PaymentMethod.CASH.code,
                status = RideStatus.SEARCHING.code,
                ridePin = "5182",
                isPassengerSelfBooked = false,
                isTestData = true,
                createdAt = now - 120_000L
            )
        )

        ownerWalletDao.insertOwnerTransaction(
            OwnerWalletTransactionEntity(
                titleEn = "Commission 10% • Ride #$ride1Id",
                titleUr = "کمیشن 10% • سفر #$ride1Id",
                rideId = ride1Id,
                amountPkr = 34,
                isCredit = true,
                methodLabel = "COMMISSION",
                isTestData = true,
                createdAt = now - 7_200_000L
            )
        )
        ownerWalletDao.insertOwnerTransaction(
            OwnerWalletTransactionEntity(
                titleEn = "Commission 10% • Ride #$ride2Id",
                titleUr = "کمیشن 10% • سفر #$ride2Id",
                rideId = ride2Id,
                amountPkr = 14,
                isCredit = true,
                methodLabel = "COMMISSION",
                isTestData = true,
                createdAt = now - 3_600_000L
            )
        )
    }

    fun calculateDistanceKm(cityId: String, pickup: String, dropoff: String): Double {
        val city = PakistanCities.findById(cityId)
        val pLandmark = city.landmarks.firstOrNull {
            it.nameEn.equals(pickup.trim(), true) || it.nameUr == pickup.trim()
        }
        val dLandmark = city.landmarks.firstOrNull {
            it.nameEn.equals(dropoff.trim(), true) || it.nameUr == dropoff.trim()
        }
        return if (pLandmark != null && dLandmark != null) {
            val dx = (pLandmark.mapX - dLandmark.mapX) * 18.0
            val dy = (pLandmark.mapY - dLandmark.mapY) * 18.0
            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
            ((max(2.0, dist) * 10.0).roundToInt() / 10.0)
        } else {
            val hash = abs((pickup.trim().lowercase() + dropoff.trim().lowercase()).hashCode())
            val km = 2.5 + (hash % 120) / 10.0
            ((km * 10.0).roundToInt() / 10.0)
        }
    }

    fun calculateFarePkr(distanceKm: Double, config: FareConfigEntity): Int {
        val raw = config.baseFarePkr + (distanceKm * config.perKmPkr).roundToInt()
        val floored = max(config.minFarePkr, raw)
        return ((floored + 5) / 10) * 10
    }

    suspend fun savePassengerProfile(
        existingId: Long,
        fullName: String,
        phone: String,
        city: String,
        isTestData: Boolean
    ): Long {
        val existing = if (existingId > 0) passengerDao.getPassengerById(existingId) else null
        val id = if (existing != null && existing.isTestData == isTestData) {
            passengerDao.updatePassenger(
                existing.copy(
                    fullName = fullName.trim(),
                    phone = phone.trim(),
                    city = city.trim()
                )
            )
            existing.id
        } else {
            passengerDao.insertPassenger(
                PassengerEntity(
                    fullName = fullName.trim(),
                    phone = phone.trim(),
                    city = city.trim(),
                    isTestData = isTestData
                )
            )
        }
        prefs.setActivePassengerId(id)
        return id
    }

    suspend fun bookPassengerRide(
        passengerId: Long,
        passengerName: String,
        cityId: String,
        pickup: String,
        dropoff: String,
        distanceKm: Double,
        vehicleType: VehicleType,
        farePkr: Int,
        paymentMethod: PaymentMethod,
        isTestData: Boolean
    ): Long {
        val pin = (1000 + Random.nextInt(9000)).toString()
        val ride = RideEntity(
            passengerId = passengerId,
            passengerName = passengerName.ifBlank { if (isTestData) "Test Passenger" else "Passenger" },
            cityId = cityId,
            pickup = pickup.trim(),
            dropoff = dropoff.trim(),
            distanceKm = distanceKm,
            vehicleType = vehicleType.id,
            farePkr = farePkr,
            paymentMethod = paymentMethod.code,
            status = RideStatus.SEARCHING.code,
            ridePin = pin,
            isPassengerSelfBooked = true,
            isTestData = isTestData
        )
        return rideDao.insertRide(ride)
    }

    suspend fun assignTestDriver(rideId: Long): Boolean {
        val ride = rideDao.getRideById(rideId) ?: return false
        if (!ride.isTestData || ride.status != RideStatus.SEARCHING.code) return false
        val driver = driverDao.findApprovedDriverForVehicle(ride.vehicleType, isTestData = true)
            ?: driverDao.findAnyApprovedDriver(isTestData = true)
            ?: return false
        val updated = ride.copy(
            status = RideStatus.DRIVER_ASSIGNED.code,
            driverId = driver.id,
            driverName = driver.fullName,
            driverPlate = driver.plateNumber,
            driverPhone = driver.phone,
            driverVehicleModel = driver.vehicleModel,
            driverPhotoUrl = driver.driverPhotoUrl,
            driverVehiclePhotoUri = driver.photoUri,
            driverRating = driver.rating
        )
        rideDao.updateRide(updated)
        return true
    }

    suspend fun advanceRideStatus(rideId: Long, nextStatus: RideStatus) {
        val ride = rideDao.getRideById(rideId) ?: return
        val updated = ride.copy(status = nextStatus.code)
        rideDao.updateRide(updated)

        if (nextStatus == RideStatus.COMPLETED && ride.status != RideStatus.COMPLETED.code) {
            if (ride.paymentMethod == PaymentMethod.DEMO_WALLET.code) {
                walletDao.insertTransaction(
                    WalletTransactionEntity(
                        titleEn = "Ride: ${ride.pickup} → ${ride.dropoff}",
                        titleUr = "سفر: ${ride.pickup} ← ${ride.dropoff}",
                        amountPkr = ride.farePkr,
                        isCredit = false,
                        methodLabel = if (ride.isTestData) "TEST WALLET" else "WALLET",
                        isTestData = ride.isTestData
                    )
                )
            }
            val commissionPkr = (ride.farePkr * 0.10).roundToInt()
            val netEarned = ride.farePkr - commissionPkr

            ride.driverId?.let { dId ->
                val drv = driverDao.getDriverById(dId)
                if (drv != null) {
                    driverDao.updateDriver(
                        drv.copy(
                            totalTrips = drv.totalTrips + 1,
                            earningsPkr = drv.earningsPkr + netEarned
                        )
                    )
                }
            }
            if (ride.passengerId > 0L) {
                passengerDao.getPassengerById(ride.passengerId)?.let { passenger ->
                    passengerDao.updatePassenger(
                        passenger.copy(
                            totalRides = passenger.totalRides + 1,
                            totalSpentPkr = passenger.totalSpentPkr + ride.farePkr
                        )
                    )
                }
            }
            if (commissionPkr > 0) {
                ownerWalletDao.insertOwnerTransaction(
                    OwnerWalletTransactionEntity(
                        titleEn = "Commission 10% • Ride #${ride.id}",
                        titleUr = "کمیشن 10% • سفر #${ride.id}",
                        rideId = ride.id,
                        amountPkr = commissionPkr,
                        isCredit = true,
                        methodLabel = "COMMISSION",
                        isTestData = ride.isTestData
                    )
                )
            }
        }
    }

    suspend fun rateCompletedRide(rideId: Long, stars: Int) {
        val ride = rideDao.getRideById(rideId) ?: return
        rideDao.updateRide(ride.copy(ratingGiven = stars))
    }

    suspend fun cancelRide(rideId: Long) {
        val ride = rideDao.getRideById(rideId) ?: return
        rideDao.updateRide(ride.copy(status = RideStatus.CANCELLED.code))
    }

    suspend fun topUpTestWallet(amountPkr: Int, methodLabel: String) {
        walletDao.insertTransaction(
            WalletTransactionEntity(
                titleEn = "Test Top-Up ($methodLabel)",
                titleUr = "ٹیسٹ ٹاپ اپ ($methodLabel)",
                amountPkr = amountPkr,
                isCredit = true,
                methodLabel = methodLabel,
                isTestData = true
            )
        )
    }

    // Driver Actions
    suspend fun toggleDriverOnline(driverId: Long, online: Boolean) {
        val driver = driverDao.getDriverById(driverId) ?: return
        if (online && driver.verificationStatus != VerificationStatus.APPROVED.code) return
        driverDao.updateDriver(driver.copy(isOnline = online))
    }

    suspend fun generateTestPassengerRequest(
        cityId: String,
        preferredVehicleType: VehicleType? = null
    ) {
        val city = PakistanCities.findById(cityId)
        val p = city.landmarks.random()
        val d = city.landmarks.filter { it.id != p.id }.randomOrNull() ?: city.landmarks.last()
        val v = preferredVehicleType ?: VehicleType.entries.random()
        val fareConfig = fareDao.getFareConfig(v.id) ?: defaultFareConfigs().first { it.vehicleType == v.id }
        val dist = calculateDistanceKm(cityId, p.nameEn, d.nameEn)
        val fare = calculateFarePkr(dist, fareConfig)
        rideDao.insertRide(
            RideEntity(
                passengerId = 0L,
                passengerName = "Test Rider",
                cityId = cityId,
                pickup = p.nameEn,
                dropoff = d.nameEn,
                distanceKm = dist,
                vehicleType = v.id,
                farePkr = fare,
                paymentMethod = if (Random.nextBoolean()) PaymentMethod.CASH.code else PaymentMethod.DEMO_WALLET.code,
                status = RideStatus.SEARCHING.code,
                ridePin = (1000 + Random.nextInt(9000)).toString(),
                isPassengerSelfBooked = false,
                isTestData = true
            )
        )
    }

    suspend fun driverAcceptRide(rideId: Long, driver: DriverEntity, fareOverride: Int? = null) {
        if (driver.verificationStatus != VerificationStatus.APPROVED.code) return
        val ride = rideDao.getRideById(rideId) ?: return
        if (ride.isTestData != driver.isTestData) return
        rideDao.updateRide(
            ride.copy(
                status = RideStatus.DRIVER_ASSIGNED.code,
                farePkr = fareOverride ?: ride.farePkr,
                driverId = driver.id,
                driverName = driver.fullName,
                driverPlate = driver.plateNumber,
                driverPhone = driver.phone,
                driverVehicleModel = driver.vehicleModel,
                driverPhotoUrl = driver.driverPhotoUrl,
                driverVehiclePhotoUri = driver.photoUri,
                driverRating = driver.rating
            )
        )
    }

    suspend fun submitDriverVerification(
        fullName: String,
        city: String,
        phone: String,
        cnic: String,
        licenseNumber: String,
        vehicleType: VehicleType,
        vehicleModel: String,
        plateNumber: String,
        photoUri: String,
        isTestData: Boolean
    ): Long {
        val newDriverId = driverDao.insertDriver(
            DriverEntity(
                fullName = fullName.trim(),
                city = city.trim(),
                phone = phone.trim(),
                cnic = cnic.trim(),
                licenseNumber = licenseNumber.trim(),
                vehicleType = vehicleType.id,
                vehicleModel = vehicleModel.trim(),
                plateNumber = plateNumber.trim().uppercase(),
                photoUri = photoUri,
                verificationStatus = VerificationStatus.PENDING.code,
                rating = 5.0,
                totalTrips = 0,
                earningsPkr = 0,
                isOnline = false,
                isTestData = isTestData
            )
        )
        prefs.setActiveDriverId(newDriverId)
        return newDriverId
    }

    // Owner Actions
    suspend fun updateDriverVerification(driverId: Long, status: VerificationStatus) {
        val drv = driverDao.getDriverById(driverId) ?: return
        val online = if (status == VerificationStatus.APPROVED) drv.isOnline else false
        driverDao.updateDriver(drv.copy(verificationStatus = status.code, isOnline = online))
    }

    suspend fun updateFareRate(vehicleType: VehicleType, baseFare: Int, perKm: Int) {
        val minFare = max(baseFare + 20, (baseFare * 1.4).roundToInt())
        fareDao.upsert(FareConfigEntity(vehicleType.id, baseFare, perKm, minFare))
    }

    suspend fun recordOwnerWithdrawal(
        amountPkr: Int,
        methodLabel: String,
        accountReference: String = "",
        isTestData: Boolean
    ) {
        val cleanRef = accountReference.trim()
        val suffix = if (cleanRef.isNotBlank()) "$methodLabel • $cleanRef" else methodLabel
        ownerWalletDao.insertOwnerTransaction(
            OwnerWalletTransactionEntity(
                titleEn = "Owner Withdrawal ($suffix)".take(140),
                titleUr = "مالک رقم نکلوانا ($suffix)".take(140),
                rideId = null,
                amountPkr = amountPkr,
                isCredit = false,
                methodLabel = methodLabel,
                isTestData = isTestData
            )
        )
    }

    suspend fun recordTestWithdrawalDebit(amountPkr: Int, methodLabel: String, accountReference: String = "") {
        val cleanRef = accountReference.trim()
        val suffix = if (cleanRef.isNotBlank()) "$methodLabel • $cleanRef" else methodLabel
        walletDao.insertTransaction(
            WalletTransactionEntity(
                titleEn = "Test Payout Paid ($suffix)".take(140),
                titleUr = "ٹیسٹ ادائیگی مکمل ($suffix)".take(140),
                amountPkr = amountPkr,
                isCredit = false,
                methodLabel = methodLabel,
                isTestData = true
            )
        )
    }

    suspend fun ensureActiveDriverForPartition(isTestData: Boolean): DriverEntity? {
        return driverDao.getFirstDriver(isTestData)
    }

    // Preferences
    suspend fun awaitInitialPreferences(): UserPreferences = prefs.preferencesFlow.first()
    suspend fun setLanguage(language: AppLanguage) = prefs.setLanguage(language)
    suspend fun setRole(role: UserRole) = prefs.setRole(role)
    suspend fun setOnboardingCompleted(completed: Boolean) = prefs.setOnboardingCompleted(completed)
    suspend fun completeOnboarding(language: AppLanguage, role: UserRole) = prefs.completeOnboarding(language, role)
    suspend fun setLargeSimpleMode(enabled: Boolean) = prefs.setLargeSimpleMode(enabled)
    suspend fun setDarkTheme(enabled: Boolean) = prefs.setDarkTheme(enabled)
    suspend fun setActiveCity(cityId: String) = prefs.setActiveCity(cityId)
    suspend fun setTestMode(enabled: Boolean) = prefs.setTestMode(enabled)
    suspend fun setOwnerSessionUid(uid: String?) = prefs.setOwnerSessionUid(uid)
}
