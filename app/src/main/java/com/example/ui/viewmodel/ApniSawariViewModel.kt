package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ApniSawariDatabase
import com.example.data.local.DriverEntity
import com.example.data.local.FareConfigEntity
import com.example.data.local.OwnerAuthManager
import com.example.data.local.OwnerWalletTransactionEntity
import com.example.data.local.PassengerEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.RideEntity
import com.example.data.local.UserPreferences
import com.example.data.local.WalletTransactionEntity
import com.example.data.remote.AdminUserDoc
import com.example.data.remote.BookingRequestDoc
import com.example.data.remote.CommissionLedgerDoc
import com.example.data.remote.DriverProfileDoc
import com.example.data.remote.FareOfferDoc
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.TripRecordDoc
import com.example.data.remote.WithdrawalRequestDoc
import com.example.data.repository.ApniSawariRepository
import com.example.model.AppLanguage
import com.example.model.CommissionPaymentItem
import com.example.model.CommissionPaymentStatus
import com.example.model.CommissionSettlementCalculator
import com.example.model.DailySettlementRecordSnapshot
import com.example.model.DriverSettlementAdminRow
import com.example.model.DriverSettlementOverview
import com.example.model.OwnerSessionState
import com.example.model.PakistanCities
import com.example.model.PakistanTime
import com.example.model.PaymentMethod
import com.example.model.PaymentValidationResult
import com.example.model.RideStatus
import com.example.model.SettlementPaymentMethod
import com.example.model.SettlementRideFact
import com.example.model.UserRole
import com.example.model.ValidationFailureReason
import com.example.model.VehicleType
import com.example.model.VerificationStatus
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

data class BookingDraft(
    val pickup: String = "Liberty Market",
    val dropoff: String = "DHA Phase 5",
    val selectedVehicle: VehicleType = VehicleType.RICKSHAW,
    val fareAdjustmentPkr: Int = 0,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH
)

/**
 * Sensitive administrative & financial data only populated when Owner session is verified by Firebase.
 */
data class OwnerDashboardData(
    val passengers: List<PassengerEntity> = emptyList(),
    val drivers: List<DriverEntity> = emptyList(),
    val rides: List<RideEntity> = emptyList(),
    val ownerWalletBalancePkr: Int = 0,
    val ownerWalletTransactions: List<OwnerWalletTransactionEntity> = emptyList(),
    val admins: List<AdminUserDoc> = emptyList(),
    val withdrawalRequests: List<WithdrawalRequestDoc> = emptyList(),
    val driverSettlementRows: List<DriverSettlementAdminRow> = emptyList(),
    val commissionPayments: List<CommissionPaymentItem> = emptyList()
)

data class ApniSawariUiState(
    val isReady: Boolean = false,
    val currentUserEmail: String? = null,
    val currentUserDisplayName: String? = null,
    val currentUserPhotoUrl: String? = null,
    val isVerifiedOwnerAccount: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val bookingDraft: BookingDraft = BookingDraft(),
    val currentPassenger: PassengerEntity? = null,
    val passengerActiveRide: RideEntity? = null,
    val passengerRides: List<RideEntity> = emptyList(),
    val incomingFareOffers: List<FareOfferDoc> = emptyList(),
    val openRequests: List<RideEntity> = emptyList(),
    val currentDriver: DriverEntity? = null,
    val driverActiveRide: RideEntity? = null,
    val driverCompletedRides: List<RideEntity> = emptyList(),
    val driverSettlementOverview: DriverSettlementOverview = DriverSettlementOverview(),
    val driverCommissionPayments: List<CommissionPaymentItem> = emptyList(),
    val walletBalancePkr: Int = 0,
    val walletTransactions: List<WalletTransactionEntity> = emptyList(),
    val driverWithdrawals: List<WithdrawalRequestDoc> = emptyList(),
    val fareConfigs: Map<VehicleType, FareConfigEntity> = emptyMap(),
    val ownerSession: OwnerSessionState = OwnerSessionState(),
    val ownerVerifying: Boolean = false,
    val ownerData: OwnerDashboardData? = null,
    val skippedRequestIds: Set<Long> = emptySet(),
    val feedbackMessage: String? = null
) {
    val isTestMode: Boolean get() = preferences.isTestMode
}

@OptIn(ExperimentalCoroutinesApi::class)
class ApniSawariViewModel(
    private val user: FirebaseUser,
    localDb: ApniSawariDatabase,
    private val prefs: PreferencesManager,
    firestoreDb: FirebaseFirestore,
    auth: FirebaseAuth
) : ViewModel() {
    private val repository = ApniSawariRepository(localDb, prefs)
    private val firestoreRepo = FirestoreRepository(firestoreDb, auth)

    // Tracks whether a public-mode RideEntity came from trips (true) or bookings (false) + docId
    private val rideDocMap = ConcurrentHashMap<Long, Pair<Boolean, String>>()
    private val openBookingDocsByStableId = ConcurrentHashMap<Long, BookingRequestDoc>()

    private val draftFlow = MutableStateFlow(BookingDraft())
    private val ownerSessionFlow = MutableStateFlow(OwnerSessionState())
    private val ownerVerifyingFlow = MutableStateFlow(false)
    private val isVerifiedOwnerFlow = MutableStateFlow(false)
    private val skippedIdsFlow = MutableStateFlow<Set<Long>>(emptySet())
    private val feedbackFlow = MutableStateFlow<String?>(null)
    private val readyFlow = MutableStateFlow(false)
    private val testWithdrawalsFlow = MutableStateFlow<List<WithdrawalRequestDoc>>(emptyList())
    private val testCommissionPaymentsFlow = MutableStateFlow<List<CommissionPaymentItem>>(emptyList())
    private val pendingSyncPaymentsFlow = MutableStateFlow<List<CommissionPaymentItem>>(emptyList())

    private fun <T> Flow<T>.safeCloud(fallback: T, tag: String): Flow<T> =
        this.catch { e ->
            if (e is CancellationException) throw e
            Log.e("FirestoreFlow:$tag", e.message ?: "Firestore listener error", e)
            emit(fallback)
        }

    private fun mergeBookingsAndTrips(
        bookings: List<BookingRequestDoc>,
        trips: List<TripRecordDoc>
    ): List<RideEntity> {
        val tripBookingIds = trips.map { it.bookingId }.toSet()
        val tripEntities = trips.map { t ->
            val entity = with(firestoreRepo) { t.toEntity() }
            rideDocMap[entity.id] = true to t.id
            entity
        }
        val unassignedBookingEntities = bookings
            .filter { it.id !in tripBookingIds }
            .map { b ->
                val entity = with(firestoreRepo) { b.toEntity() }
                rideDocMap[entity.id] = false to b.id
                entity
            }
        return (tripEntities + unassignedBookingEntities).sortedByDescending { it.createdAt }
    }

    private val currentPassengerFlow = repository.preferencesFlow.flatMapLatest { pref ->
        if (pref.isTestMode) {
            combine(
                repository.observePassengerById(pref.activePassengerId, true),
                repository.observeAllPassengers(true)
            ) { byId, allInPartition ->
                byId ?: allInPartition.firstOrNull()
            }
        } else {
            firestoreRepo.observeMyPassengerProfile(user.uid)
                .safeCloud(null, "myPassenger")
        }
    }

    private val passengerRidesFlow = repository.preferencesFlow.flatMapLatest { pref ->
        if (pref.isTestMode) {
            repository.observePassengerRides(true)
        } else {
            combine(
                firestoreRepo.observePassengerBookings(user.uid).safeCloud(emptyList(), "paxBookings"),
                firestoreRepo.observePassengerTrips(user.uid).safeCloud(emptyList(), "paxTrips")
            ) { bookings, trips ->
                mergeBookingsAndTrips(bookings, trips)
            }
        }
    }

    private val passengerActiveRideFlow = repository.preferencesFlow.flatMapLatest { pref ->
        if (pref.isTestMode) {
            repository.observePassengerActiveRide(true)
        } else {
            passengerRidesFlow.map { rides ->
                rides.firstOrNull { ride ->
                    ride.status == RideStatus.SEARCHING.code ||
                        ride.status == RideStatus.DRIVER_ASSIGNED.code ||
                        ride.status == RideStatus.DRIVER_ARRIVED.code ||
                        ride.status == RideStatus.IN_PROGRESS.code
                }
            }
        }
    }

    private val incomingFareOffersFlow = repository.preferencesFlow.flatMapLatest { pref ->
        if (pref.isTestMode) {
            flowOf(emptyList())
        } else {
            combine(
                firestoreRepo.observePassengerFareOffers(user.uid).safeCloud(emptyList(), "paxOffers"),
                passengerActiveRideFlow
            ) { offers, activeRide ->
                if (activeRide == null || activeRide.status != RideStatus.SEARCHING.code) {
                    emptyList()
                } else {
                    val bookingDocId = rideDocMap[activeRide.id]?.second
                    if (bookingDocId == null) emptyList()
                    else offers.filter { it.bookingId == bookingDocId && it.status == "PENDING" }
                }
            }
        }
    }

    private val currentDriverFlow = repository.preferencesFlow.flatMapLatest { pref ->
        if (pref.isTestMode) {
            combine(
                repository.observeDriverById(pref.activeDriverId, true),
                repository.observeAllDrivers(true)
            ) { byId, allInPartition ->
                byId ?: allInPartition.firstOrNull()
            }
        } else {
            firestoreRepo.observeMyDriverProfile(user.uid)
                .safeCloud(null, "myDriver")
        }
    }

    private val openRequestsFlow = combine(
        repository.preferencesFlow,
        currentDriverFlow
    ) { pref, driver -> pref to driver }.flatMapLatest { (pref, driver) ->
        if (pref.isTestMode) {
            if (driver != null &&
                driver.verificationStatus == VerificationStatus.APPROVED.code &&
                driver.isOnline
            ) {
                val driverCityId = firestoreRepo.normalizeCityId(driver.city)
                repository.observeOpenRequests(true).map { rides ->
                    rides.filter {
                        it.vehicleType == driver.vehicleType &&
                            firestoreRepo.normalizeCityId(it.cityId) == driverCityId
                    }
                }
            } else {
                flowOf(emptyList())
            }
        } else if (driver != null &&
            driver.verificationStatus == VerificationStatus.APPROVED.code &&
            driver.isOnline
        ) {
            val driverCityId = firestoreRepo.normalizeCityId(driver.city)
            firestoreRepo.observeSearchingBookingsForDriver(driver.city, driver.vehicleType)
                .safeCloud(emptyList(), "openBookings")
                .map { docs ->
                    docs
                        .filter {
                            it.passengerUid != user.uid &&
                                it.vehicleType == driver.vehicleType &&
                                firestoreRepo.normalizeCityId(it.cityId) == driverCityId
                        }
                        .map { doc ->
                            val entity = with(firestoreRepo) { doc.toEntity() }
                            rideDocMap[entity.id] = false to doc.id
                            openBookingDocsByStableId[entity.id] = doc
                            entity
                        }
                }
        } else {
            flowOf(emptyList())
        }
    }

    private val driverTripsCloudFlow = repository.preferencesFlow.flatMapLatest { pref ->
        if (pref.isTestMode) {
            flowOf(emptyList())
        } else {
            firestoreRepo.observeDriverTrips(user.uid)
                .safeCloud(emptyList(), "driverTrips")
                .map { trips ->
                    trips.map { t ->
                        val entity = with(firestoreRepo) { t.toEntity() }
                        rideDocMap[entity.id] = true to t.id
                        entity
                    }
                }
        }
    }

    private val driverActiveRideFlow = combine(
        repository.preferencesFlow,
        currentDriverFlow
    ) { pref, drv -> pref to drv }.flatMapLatest { (pref, drv) ->
        if (pref.isTestMode) {
            if (drv != null) repository.observeDriverActiveRide(drv.id, true)
            else flowOf(null)
        } else {
            driverTripsCloudFlow.map { trips ->
                trips.firstOrNull { t ->
                    t.status == RideStatus.DRIVER_ASSIGNED.code ||
                        t.status == RideStatus.DRIVER_ARRIVED.code ||
                        t.status == RideStatus.IN_PROGRESS.code
                }
            }
        }
    }

    private val driverCompletedRidesFlow = combine(
        repository.preferencesFlow,
        currentDriverFlow
    ) { pref, drv -> pref to drv }.flatMapLatest { (pref, drv) ->
        if (pref.isTestMode) {
            if (drv != null) repository.observeDriverCompletedRides(drv.id, true)
            else flowOf(emptyList())
        } else {
            driverTripsCloudFlow.map { trips ->
                trips.filter { it.status == RideStatus.COMPLETED.code }
            }
        }
    }

    private val myDriverDocCloudFlow = repository.preferencesFlow.flatMapLatest { pref ->
        if (pref.isTestMode) flowOf(null)
        else firestoreRepo.observeMyDriverDoc(user.uid).safeCloud(null, "myDriverDoc")
    }

    private val rawDriverTripsCloudFlow = repository.preferencesFlow.flatMapLatest { pref ->
        if (pref.isTestMode) flowOf(emptyList())
        else firestoreRepo.observeDriverTrips(user.uid).safeCloud(emptyList(), "driverTripsRaw")
    }

    private fun buildDriverRideFacts(
        driverUid: String,
        driverName: String,
        driverPlate: String,
        completedTrips: List<TripRecordDoc>,
        ledgerDocs: List<CommissionLedgerDoc>
    ): List<SettlementRideFact> {
        val ledgerByTrip = ledgerDocs.filter { it.tripId.isNotBlank() }.associateBy { it.tripId }
        val fromTrips = completedTrips
            .filter { it.status == RideStatus.COMPLETED.code }
            .map { t ->
                val ledger = ledgerByTrip[t.id]
                if (ledger != null) {
                    with(firestoreRepo) { ledger.toRideFact(driverName.ifBlank { t.driverName }, driverPlate.ifBlank { t.driverPlate }) }
                } else {
                    val millis = t.updatedAt?.toDate()?.time ?: t.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    SettlementRideFact(
                        tripKey = t.id,
                        driverUid = driverUid,
                        driverName = driverName.ifBlank { t.driverName },
                        driverPlate = driverPlate.ifBlank { t.driverPlate },
                        grossFarePkr = t.agreedFarePkr,
                        commissionPkr = CommissionSettlementCalculator.commissionForFare(t.agreedFarePkr),
                        paymentMethod = t.paymentMethod,
                        commissionAlreadyDeducted = CommissionSettlementCalculator.isPreDeductedDigitalMethod(t.paymentMethod),
                        operatingDate = PakistanTime.dateKeyForMillis(millis)
                    )
                }
            }
        val tripIds = fromTrips.map { it.tripKey }.toSet()
        val extraLedger = ledgerDocs
            .filter { it.tripId.isBlank() || it.tripId !in tripIds }
            .map { with(firestoreRepo) { it.toRideFact(driverName, driverPlate) } }
        return fromTrips + extraLedger
    }

    private val driverSettlementPairFlow = combine(
        repository.preferencesFlow,
        currentDriverFlow,
        driverCompletedRidesFlow
    ) { pref, drv, completedRides -> Triple(pref, drv, completedRides) }.flatMapLatest { (pref, drv, completedRides) ->
        if (pref.isTestMode) {
            testCommissionPaymentsFlow.map { testPayments ->
                val drvUid = drv?.id?.let { "test_$it" } ?: "test_driver"
                val drvPayments = testPayments.filter { it.driverUid == drvUid }
                val facts = completedRides.map { ride ->
                    SettlementRideFact(
                        tripKey = "test_ride_${ride.id}",
                        driverUid = drvUid,
                        driverName = drv?.fullName ?: ride.driverName,
                        driverPlate = drv?.plateNumber ?: ride.driverPlate,
                        grossFarePkr = ride.farePkr,
                        commissionPkr = CommissionSettlementCalculator.commissionForFare(ride.farePkr),
                        paymentMethod = ride.paymentMethod,
                        commissionAlreadyDeducted = CommissionSettlementCalculator.isPreDeductedDigitalMethod(ride.paymentMethod),
                        operatingDate = PakistanTime.dateKeyForMillis(ride.createdAt)
                    )
                }
                val overview = CommissionSettlementCalculator.computeDriverOverview(
                    driverUid = drvUid,
                    driverName = drv?.fullName ?: "Test Driver",
                    driverPlate = drv?.plateNumber ?: "",
                    driverExplicitBlocked = false,
                    rides = facts,
                    serverSettlements = emptyList(),
                    payments = drvPayments
                )
                overview to drvPayments
            }
        } else {
            combine(
                myDriverDocCloudFlow,
                rawDriverTripsCloudFlow,
                firestoreRepo.observeDriverCommissionLedger(user.uid).safeCloud(emptyList(), "drvLedger"),
                firestoreRepo.observeDriverDailySettlements(user.uid).safeCloud(emptyList(), "drvDaily"),
                firestoreRepo.observeDriverCommissionPayments(user.uid).safeCloud(emptyList(), "drvPayments"),
                pendingSyncPaymentsFlow
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val doc = values[0] as DriverProfileDoc?
                @Suppress("UNCHECKED_CAST")
                val trips = values[1] as List<TripRecordDoc>
                @Suppress("UNCHECKED_CAST")
                val ledger = values[2] as List<CommissionLedgerDoc>
                @Suppress("UNCHECKED_CAST")
                val settlements = values[3] as List<DailySettlementRecordSnapshot>
                @Suppress("UNCHECKED_CAST")
                val remotePayments = values[4] as List<CommissionPaymentItem>
                @Suppress("UNCHECKED_CAST")
                val pendingSync = (values[5] as List<CommissionPaymentItem>)
                    .filter { p -> p.driverUid == user.uid && remotePayments.none { r -> r.paymentId == p.paymentId || r.idempotencyKey == p.idempotencyKey } }

                val mergedPayments = (pendingSync + remotePayments).sortedByDescending { it.createdAtMillis }
                val drvName = doc?.fullName ?: drv?.fullName ?: "Driver"
                val drvPlate = doc?.plateNumber ?: drv?.plateNumber ?: ""
                val facts = buildDriverRideFacts(user.uid, drvName, drvPlate, trips, ledger)
                val overview = CommissionSettlementCalculator.computeDriverOverview(
                    driverUid = user.uid,
                    driverName = drvName,
                    driverPlate = drvPlate,
                    driverExplicitBlocked = doc?.settlementBlocked == true,
                    rides = facts,
                    serverSettlements = settlements,
                    payments = mergedPayments
                )
                overview to mergedPayments
            }
        }
    }

    private val walletBalanceFlow = repository.preferencesFlow.flatMapLatest { pref ->
        if (pref.isTestMode) {
            repository.observeWalletBalance(true)
        } else {
            firestoreRepo.observeMyWalletBalance(user.uid)
                .safeCloud(0, "walletBalance")
        }
    }

    private val walletTxFlow = repository.preferencesFlow.flatMapLatest { pref ->
        if (pref.isTestMode) {
            repository.observeWalletTransactions(true)
        } else {
            firestoreRepo.observeMyTransactions(user.uid)
                .safeCloud(emptyList(), "walletTx")
        }
    }

    private val driverWithdrawalsFlow = repository.preferencesFlow.flatMapLatest { pref ->
        if (pref.isTestMode) {
            testWithdrawalsFlow
        } else {
            firestoreRepo.observeMyWithdrawals(user.uid)
                .safeCloud(emptyList(), "drvWithdrawals")
        }
    }

    private val fareConfigsFlow = combine(
        repository.fareConfigsFlow,
        firestoreRepo.observeFareConfigs().safeCloud(emptyList(), "fareConfigs")
    ) { localList, remoteList ->
        val map = localList.associateBy { VehicleType.fromId(it.vehicleType) }.toMutableMap()
        remoteList.forEach { cfg ->
            map[VehicleType.fromId(cfg.vehicleType)] = cfg
        }
        map.toMap()
    }

    // Owner sensitive flows: strictly emit null when Owner session is NOT verified by Firebase
    private val ownerDataFlow = combine(
        ownerSessionFlow,
        repository.preferencesFlow
    ) { session, pref -> session.isAuthenticated to pref.isTestMode }.flatMapLatest { (isAuth, isTest) ->
        if (!isAuth) {
            flowOf(null)
        } else if (isTest) {
            combine(
                repository.observeAllPassengers(true),
                repository.observeAllDrivers(true),
                repository.observeAllRides(true),
                repository.observeOwnerWalletBalance(true),
                repository.observeOwnerWalletTransactions(true),
                testWithdrawalsFlow,
                testCommissionPaymentsFlow
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val passengers = values[0] as List<PassengerEntity>
                @Suppress("UNCHECKED_CAST")
                val drivers = values[1] as List<DriverEntity>
                @Suppress("UNCHECKED_CAST")
                val rides = values[2] as List<RideEntity>
                val ownerWalletBal = values[3] as Int
                @Suppress("UNCHECKED_CAST")
                val ownerTx = values[4] as List<OwnerWalletTransactionEntity>
                @Suppress("UNCHECKED_CAST")
                val withdrawals = values[5] as List<WithdrawalRequestDoc>
                @Suppress("UNCHECKED_CAST")
                val testPayments = values[6] as List<CommissionPaymentItem>

                val rows = drivers.map { drv ->
                    val drvUid = "test_${drv.id}"
                    val drvCompleted = rides.filter { it.status == RideStatus.COMPLETED.code && it.driverId == drv.id }
                    val facts = drvCompleted.map { r ->
                        SettlementRideFact(
                            tripKey = "test_ride_${r.id}",
                            driverUid = drvUid,
                            driverName = drv.fullName,
                            driverPlate = drv.plateNumber,
                            grossFarePkr = r.farePkr,
                            commissionPkr = CommissionSettlementCalculator.commissionForFare(r.farePkr),
                            paymentMethod = r.paymentMethod,
                            commissionAlreadyDeducted = CommissionSettlementCalculator.isPreDeductedDigitalMethod(r.paymentMethod),
                            operatingDate = PakistanTime.dateKeyForMillis(r.createdAt)
                        )
                    }
                    val drvPayments = testPayments.filter { it.driverUid == drvUid }
                    val overview = CommissionSettlementCalculator.computeDriverOverview(
                        driverUid = drvUid,
                        driverName = drv.fullName,
                        driverPlate = drv.plateNumber,
                        rides = facts,
                        payments = drvPayments
                    )
                    DriverSettlementAdminRow(
                        driverUid = drvUid,
                        driverId = drv.id,
                        driverName = drv.fullName,
                        driverPlate = drv.plateNumber,
                        vehicleType = drv.vehicleType,
                        verificationStatus = drv.verificationStatus,
                        isOnline = drv.isOnline,
                        isSettlementBlocked = overview.isRideAcceptanceLocked,
                        totalRides = overview.summaries.sumOf { it.completedRidesCount },
                        totalCashCollectedPkr = overview.summaries.sumOf { it.totalCashCollectedPkr },
                        totalDigitalPaymentsPkr = overview.summaries.sumOf { it.totalDigitalPaymentsPkr },
                        totalCommissionOwedPkr = overview.summaries.sumOf { it.totalCommissionOwedPkr },
                        preDeductedDigitalCommissionPkr = overview.summaries.sumOf { it.preDeductedDigitalCommissionPkr },
                        cashCommissionOwedPkr = overview.summaries.sumOf { it.cashCommissionOwedPkr },
                        verifiedPaidPkr = overview.summaries.sumOf { it.verifiedPaidPkr },
                        overdueOutstandingPkr = overview.previousDaysOutstandingPkr,
                        totalOutstandingPkr = overview.totalOutstandingPkr,
                        dailySummaries = overview.summaries
                    )
                }.sortedWith(compareByDescending<DriverSettlementAdminRow> { it.overdueOutstandingPkr }.thenByDescending { it.totalOutstandingPkr })

                OwnerDashboardData(
                    passengers = passengers,
                    drivers = drivers,
                    rides = rides,
                    ownerWalletBalancePkr = ownerWalletBal,
                    ownerWalletTransactions = ownerTx,
                    withdrawalRequests = withdrawals,
                    driverSettlementRows = rows,
                    commissionPayments = testPayments.sortedByDescending { it.createdAtMillis }
                )
            }
        } else {
            val allAdminRidesFlow = combine(
                firestoreRepo.observeAllBookingsAdmin().safeCloud(emptyList(), "adminBookings"),
                firestoreRepo.observeAllTripsAdmin().safeCloud(emptyList(), "adminTrips")
            ) { bookings, trips ->
                mergeBookingsAndTrips(bookings, trips)
            }
            val adminSettlementFlow = combine(
                firestoreRepo.observeAllDriverDocsAdmin().safeCloud(emptyList(), "adminDriverDocs"),
                firestoreRepo.observeAllTripsAdmin().safeCloud(emptyList(), "adminRawTrips"),
                firestoreRepo.observeAllCommissionLedgerAdmin().safeCloud(emptyList(), "adminLedger"),
                firestoreRepo.observeAllDailySettlementsAdmin().safeCloud(emptyList(), "adminDaily"),
                firestoreRepo.observeAllCommissionPaymentsAdmin().safeCloud(emptyList(), "adminPayments")
            ) { driverDocs, rawTrips, ledgerDocs, dailySnapshots, allPayments ->
                val tripsByDriver = rawTrips.filter { it.status == RideStatus.COMPLETED.code }.groupBy { it.driverUid }
                val ledgerByDriver = ledgerDocs.groupBy { it.driverUid }
                val dailyByDriver = dailySnapshots.groupBy { it.driverUid }
                val paymentsByDriver = allPayments.groupBy { it.driverUid }
                val allDriverUids = (driverDocs.map { it.userId.ifBlank { it.id } } +
                    tripsByDriver.keys +
                    ledgerByDriver.keys +
                    dailyByDriver.keys +
                    paymentsByDriver.keys)
                    .filter { it.isNotBlank() }
                    .distinct()
                val docByUid = driverDocs.associateBy { it.userId.ifBlank { it.id } }

                val rows = allDriverUids.map { drvUid ->
                    val drvDoc = docByUid[drvUid]
                    val drvPayments = paymentsByDriver[drvUid].orEmpty()
                    val drvName = drvDoc?.fullName?.ifBlank { null }
                        ?: drvPayments.firstOrNull()?.driverName
                        ?: tripsByDriver[drvUid]?.firstOrNull()?.driverName
                        ?: "Driver"
                    val drvPlate = drvDoc?.plateNumber?.ifBlank { null }
                        ?: drvPayments.firstOrNull()?.driverPlate
                        ?: tripsByDriver[drvUid]?.firstOrNull()?.driverPlate
                        ?: ""
                    val facts = buildDriverRideFacts(
                        driverUid = drvUid,
                        driverName = drvName,
                        driverPlate = drvPlate,
                        completedTrips = tripsByDriver[drvUid].orEmpty(),
                        ledgerDocs = ledgerByDriver[drvUid].orEmpty()
                    )
                    val overview = CommissionSettlementCalculator.computeDriverOverview(
                        driverUid = drvUid,
                        driverName = drvName,
                        driverPlate = drvPlate,
                        driverExplicitBlocked = drvDoc?.settlementBlocked == true,
                        rides = facts,
                        serverSettlements = dailyByDriver[drvUid].orEmpty(),
                        payments = drvPayments
                    )
                    DriverSettlementAdminRow(
                        driverUid = drvUid,
                        driverId = firestoreRepo.stableLongFor("driver", drvUid),
                        driverName = drvName,
                        driverPlate = drvPlate,
                        vehicleType = drvDoc?.vehicleType ?: VehicleType.RICKSHAW.id,
                        verificationStatus = drvDoc?.verificationStatus ?: VerificationStatus.PENDING.code,
                        isOnline = drvDoc?.online ?: false,
                        isSettlementBlocked = overview.isRideAcceptanceLocked,
                        totalRides = overview.summaries.sumOf { it.completedRidesCount },
                        totalCashCollectedPkr = overview.summaries.sumOf { it.totalCashCollectedPkr },
                        totalDigitalPaymentsPkr = overview.summaries.sumOf { it.totalDigitalPaymentsPkr },
                        totalCommissionOwedPkr = overview.summaries.sumOf { it.totalCommissionOwedPkr },
                        preDeductedDigitalCommissionPkr = overview.summaries.sumOf { it.preDeductedDigitalCommissionPkr },
                        cashCommissionOwedPkr = overview.summaries.sumOf { it.cashCommissionOwedPkr },
                        verifiedPaidPkr = overview.summaries.sumOf { it.verifiedPaidPkr },
                        overdueOutstandingPkr = overview.previousDaysOutstandingPkr,
                        totalOutstandingPkr = overview.totalOutstandingPkr,
                        dailySummaries = overview.summaries
                    )
                }.sortedWith(compareByDescending<DriverSettlementAdminRow> { it.overdueOutstandingPkr }.thenByDescending { it.totalOutstandingPkr })

                rows to allPayments
            }

            combine(
                firestoreRepo.observeAllPassengersAdmin().safeCloud(emptyList(), "adminPassengers"),
                firestoreRepo.observeAllDriversAdmin().safeCloud(emptyList(), "adminDrivers"),
                allAdminRidesFlow,
                firestoreRepo.observeMyWalletBalance(user.uid).safeCloud(0, "adminWallet"),
                firestoreRepo.observeOwnerTransactionsAdmin(user.uid).safeCloud(emptyList(), "adminTx"),
                firestoreRepo.observeAdminsAdmin().safeCloud(emptyList(), "adminUsers"),
                firestoreRepo.observeAllWithdrawalsAdmin().safeCloud(emptyList(), "adminWithdrawals"),
                adminSettlementFlow
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val settlementPair = values[7] as Pair<List<DriverSettlementAdminRow>, List<CommissionPaymentItem>>
                @Suppress("UNCHECKED_CAST")
                OwnerDashboardData(
                    passengers = values[0] as List<PassengerEntity>,
                    drivers = values[1] as List<DriverEntity>,
                    rides = values[2] as List<RideEntity>,
                    ownerWalletBalancePkr = values[3] as Int,
                    ownerWalletTransactions = values[4] as List<OwnerWalletTransactionEntity>,
                    admins = values[5] as List<AdminUserDoc>,
                    withdrawalRequests = values[6] as List<WithdrawalRequestDoc>,
                    driverSettlementRows = settlementPair.first,
                    commissionPayments = settlementPair.second
                )
            }
        }
    }

    private val coreStreams = combine(
        repository.preferencesFlow,
        passengerActiveRideFlow,
        passengerRidesFlow,
        openRequestsFlow,
        currentPassengerFlow
    ) { preferences, activeRide, passengerRides, openReqs, passenger ->
        CoreBundle(preferences, activeRide, passengerRides, openReqs, passenger)
    }

    private val secondaryStreams = combine(
        walletBalanceFlow,
        walletTxFlow,
        fareConfigsFlow,
        currentDriverFlow,
        driverActiveRideFlow,
        driverCompletedRidesFlow,
        driverWithdrawalsFlow,
        driverSettlementPairFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val settlementPair = values[7] as Pair<DriverSettlementOverview, List<CommissionPaymentItem>>
        @Suppress("UNCHECKED_CAST")
        SecondaryBundle(
            walletBalance = values[0] as Int,
            walletTx = values[1] as List<WalletTransactionEntity>,
            fareConfigs = values[2] as Map<VehicleType, FareConfigEntity>,
            currentDriver = values[3] as DriverEntity?,
            driverActiveRide = values[4] as RideEntity?,
            driverCompletedRides = values[5] as List<RideEntity>,
            driverWithdrawals = values[6] as List<WithdrawalRequestDoc>,
            driverSettlementOverview = settlementPair.first,
            driverCommissionPayments = settlementPair.second
        )
    }

    private val localUiStreams = combine(
        readyFlow,
        draftFlow,
        ownerSessionFlow,
        ownerVerifyingFlow,
        ownerDataFlow,
        skippedIdsFlow,
        feedbackFlow,
        incomingFareOffersFlow,
        isVerifiedOwnerFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        LocalUiBundle(
            isReady = values[0] as Boolean,
            draft = values[1] as BookingDraft,
            ownerSession = values[2] as OwnerSessionState,
            ownerVerifying = values[3] as Boolean,
            ownerData = values[4] as OwnerDashboardData?,
            skippedIds = values[5] as Set<Long>,
            feedback = values[6] as String?,
            incomingOffers = values[7] as List<FareOfferDoc>,
            isVerifiedOwnerAccount = values[8] as Boolean
        )
    }

    val uiState: StateFlow<ApniSawariUiState> = combine(
        coreStreams,
        secondaryStreams,
        localUiStreams
    ) { core, sec, local ->
        ApniSawariUiState(
            isReady = local.isReady,
            currentUserEmail = user.email,
            currentUserDisplayName = user.displayName,
            currentUserPhotoUrl = user.photoUrl?.toString(),
            isVerifiedOwnerAccount = local.isVerifiedOwnerAccount,
            preferences = core.preferences,
            bookingDraft = local.draft,
            currentPassenger = core.currentPassenger,
            passengerActiveRide = core.activeRide,
            passengerRides = core.passengerRides,
            incomingFareOffers = local.incomingOffers,
            openRequests = core.openRequests.filterNot { it.id in local.skippedIds },
            currentDriver = sec.currentDriver,
            driverActiveRide = sec.driverActiveRide,
            driverCompletedRides = sec.driverCompletedRides,
            driverSettlementOverview = sec.driverSettlementOverview,
            driverCommissionPayments = sec.driverCommissionPayments,
            walletBalancePkr = sec.walletBalance,
            walletTransactions = sec.walletTx,
            driverWithdrawals = sec.driverWithdrawals,
            fareConfigs = sec.fareConfigs,
            ownerSession = local.ownerSession,
            ownerVerifying = local.ownerVerifying,
            ownerData = local.ownerData,
            skippedRequestIds = local.skippedIds,
            feedbackMessage = local.feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ApniSawariUiState(
            currentUserEmail = user.email,
            currentUserDisplayName = user.displayName,
            currentUserPhotoUrl = user.photoUrl?.toString()
        )
    )

    init {
        viewModelScope.launch {
            repository.ensureBaseRatesSeeded()
            val initialPrefs = repository.awaitInitialPreferences()
            if (initialPrefs.isTestMode) {
                repository.ensureTestSandboxSeeded()
            }
            firestoreRepo.ensureUserAccount(
                user = user,
                role = initialPrefs.role,
                language = initialPrefs.language,
                cityId = initialPrefs.activeCityId
            )
            firestoreRepo.syncCurrentFcmToken(user.uid)

            val isOwner = firestoreRepo.verifyOwnerAccess().getOrDefault(false)
            isVerifiedOwnerFlow.value = isOwner
            if (isOwner && initialPrefs.ownerSessionUid == user.uid) {
                ownerSessionFlow.value = OwnerSessionState(
                    isAuthenticated = true,
                    sessionToken = OwnerAuthManager.newSessionToken(),
                    loginTimestamp = System.currentTimeMillis()
                )
            } else if (initialPrefs.ownerSessionUid != null && !isOwner) {
                repository.setOwnerSessionUid(null)
            }

            readyFlow.value = true
        }
    }

    fun clearFeedback() {
        feedbackFlow.value = null
    }

    fun showFeedback(message: String) {
        feedbackFlow.value = message
    }

    private fun syncUserDocInBackground(pref: UserPreferences) {
        viewModelScope.launch {
            firestoreRepo.ensureUserAccount(
                user = user,
                role = pref.role,
                language = pref.language,
                cityId = pref.activeCityId
            )
        }
    }

    // Onboarding & Public Preferences
    fun selectLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setLanguage(language)
            syncUserDocInBackground(uiState.value.preferences.copy(language = language))
        }
    }

    fun completeOnboardingWithRole(role: UserRole) {
        val publicRole = if (role == UserRole.DRIVER) UserRole.DRIVER else UserRole.PASSENGER
        val currentPrefs = uiState.value.preferences
        viewModelScope.launch {
            repository.completeOnboarding(currentPrefs.language, publicRole)
            syncUserDocInBackground(currentPrefs.copy(role = publicRole))
        }
    }

    fun switchRole(role: UserRole) {
        val publicRole = if (role == UserRole.DRIVER) UserRole.DRIVER else UserRole.PASSENGER
        viewModelScope.launch {
            repository.setRole(publicRole)
            syncUserDocInBackground(uiState.value.preferences.copy(role = publicRole))
        }
    }

    fun setLargeSimpleMode(enabled: Boolean) {
        viewModelScope.launch { repository.setLargeSimpleMode(enabled) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { repository.setDarkTheme(enabled) }
    }

    fun setActiveCity(cityId: String) {
        viewModelScope.launch {
            repository.setActiveCity(cityId)
            syncUserDocInBackground(uiState.value.preferences.copy(activeCityId = cityId))
            val city = PakistanCities.findById(cityId)
            if (city.landmarks.size >= 2) {
                draftFlow.update {
                    it.copy(
                        pickup = city.landmarks[0].nameEn,
                        dropoff = city.landmarks[1].nameEn,
                        fareAdjustmentPkr = 0
                    )
                }
            }
        }
    }

    // Isolated Test Mode Toggle
    fun setTestMode(enabled: Boolean, enabledMsg: String, disabledMsg: String) {
        viewModelScope.launch {
            skippedIdsFlow.value = emptySet()
            if (enabled) {
                repository.ensureTestSandboxSeeded()
            }
            repository.setTestMode(enabled)
            feedbackFlow.value = if (enabled) enabledMsg else disabledMsg
        }
    }

    fun resetTestSandboxData(msg: String) {
        viewModelScope.launch {
            if (!uiState.value.isTestMode) return@launch
            skippedIdsFlow.value = emptySet()
            testWithdrawalsFlow.value = emptyList()
            testCommissionPaymentsFlow.value = emptyList()
            repository.resetTestSandboxData()
            feedbackFlow.value = msg
        }
    }

    // Passenger Profile Registration & Updates
    fun savePassengerProfile(
        fullName: String,
        phone: String,
        emptyErrorMsg: String,
        savedMsg: String
    ) {
        if (fullName.isBlank()) {
            feedbackFlow.value = emptyErrorMsg
            return
        }
        val state = uiState.value
        val city = PakistanCities.findById(state.preferences.activeCityId).nameEn
        viewModelScope.launch {
            if (state.isTestMode) {
                repository.savePassengerProfile(
                    existingId = state.currentPassenger?.id ?: 0L,
                    fullName = fullName,
                    phone = phone,
                    city = city,
                    isTestData = true
                )
                feedbackFlow.value = savedMsg
            } else {
                firestoreRepo.savePassengerProfile(
                    uid = user.uid,
                    fullName = fullName,
                    phone = phone,
                    city = city
                ).onSuccess {
                    feedbackFlow.value = savedMsg
                }.onFailure { e ->
                    feedbackFlow.value = e.localizedMessage ?: "Failed to save passenger profile"
                }
            }
        }
    }

    // Passenger Booking Draft
    fun updatePickup(value: String) {
        draftFlow.update { it.copy(pickup = value) }
    }

    fun updateDropoff(value: String) {
        draftFlow.update { it.copy(dropoff = value) }
    }

    fun selectVehicle(type: VehicleType) {
        draftFlow.update { it.copy(selectedVehicle = type, fareAdjustmentPkr = 0) }
    }

    fun adjustFare(deltaPkr: Int) {
        draftFlow.update { draft ->
            val next = (draft.fareAdjustmentPkr + deltaPkr).coerceIn(-60, 300)
            draft.copy(fareAdjustmentPkr = next)
        }
    }

    fun selectPaymentMethod(method: PaymentMethod) {
        draftFlow.update { it.copy(paymentMethod = method) }
    }

    fun estimateDistanceKm(cityId: String, pickup: String, dropoff: String): Double {
        if (pickup.isBlank() || dropoff.isBlank()) return 4.5
        return repository.calculateDistanceKm(cityId, pickup, dropoff)
    }

    fun estimateStandardFarePkr(cityId: String, pickup: String, dropoff: String, vehicleType: VehicleType): Int {
        val dist = estimateDistanceKm(cityId, pickup, dropoff)
        val config = uiState.value.fareConfigs[vehicleType] ?: FareConfigEntity(vehicleType.id, 100, 30, 150)
        return repository.calculateFarePkr(dist, config)
    }

    fun bookRide(
        passengerNameInput: String,
        passengerPhoneInput: String,
        emptyErrorMsg: String,
        sameErrorMsg: String,
        passengerRequiredMsg: String,
        insufficientWalletMsg: String
    ) {
        val state = uiState.value
        val draft = state.bookingDraft
        val existingPassenger = state.currentPassenger
        val fallbackGoogleName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: ""
        val effectiveName = passengerNameInput.trim().ifBlank { existingPassenger?.fullName ?: fallbackGoogleName }
        val effectivePhone = passengerPhoneInput.trim().ifBlank { existingPassenger?.phone ?: "" }

        if (!state.isTestMode && effectiveName.isBlank()) {
            feedbackFlow.value = passengerRequiredMsg
            return
        }
        if (draft.pickup.isBlank() || draft.dropoff.isBlank()) {
            feedbackFlow.value = emptyErrorMsg
            return
        }
        if (draft.pickup.trim().equals(draft.dropoff.trim(), ignoreCase = true)) {
            feedbackFlow.value = sameErrorMsg
            return
        }
        val dist = estimateDistanceKm(state.preferences.activeCityId, draft.pickup, draft.dropoff)
        val baseEstimate = estimateStandardFarePkr(state.preferences.activeCityId, draft.pickup, draft.dropoff, draft.selectedVehicle)
        val finalFare = (baseEstimate + draft.fareAdjustmentPkr).coerceAtLeast(60)

        if (draft.paymentMethod == PaymentMethod.DEMO_WALLET && state.walletBalancePkr < finalFare) {
            feedbackFlow.value = insufficientWalletMsg
            return
        }

        val cityName = PakistanCities.findById(state.preferences.activeCityId).nameEn
        viewModelScope.launch {
            if (state.isTestMode) {
                val passengerId = existingPassenger?.id ?: if (effectiveName.isNotBlank()) {
                    repository.savePassengerProfile(
                        existingId = 0L,
                        fullName = effectiveName,
                        phone = effectivePhone.ifBlank { "0300-0000000" },
                        city = cityName,
                        isTestData = true
                    )
                } else {
                    0L
                }
                repository.bookPassengerRide(
                    passengerId = passengerId,
                    passengerName = effectiveName,
                    cityId = state.preferences.activeCityId,
                    pickup = draft.pickup,
                    dropoff = draft.dropoff,
                    distanceKm = dist,
                    vehicleType = draft.selectedVehicle,
                    farePkr = finalFare,
                    paymentMethod = draft.paymentMethod,
                    isTestData = true
                )
            } else {
                if (existingPassenger == null) {
                    val saved = firestoreRepo.savePassengerProfile(
                        uid = user.uid,
                        fullName = effectiveName,
                        phone = effectivePhone,
                        city = cityName
                    )
                    if (saved.isFailure) {
                        feedbackFlow.value = saved.exceptionOrNull()?.localizedMessage ?: "Failed to save profile"
                        return@launch
                    }
                }
                firestoreRepo.createBooking(
                    uid = user.uid,
                    passengerName = effectiveName,
                    cityId = state.preferences.activeCityId,
                    pickup = draft.pickup,
                    dropoff = draft.dropoff,
                    distanceKm = dist,
                    vehicleType = draft.selectedVehicle,
                    offeredFarePkr = finalFare,
                    paymentMethod = draft.paymentMethod
                ).onFailure { e ->
                    feedbackFlow.value = e.localizedMessage ?: "Failed to create booking"
                }
            }
        }
    }

    fun acceptCounterOffer(offer: FareOfferDoc) {
        if (uiState.value.isTestMode) return
        viewModelScope.launch {
            firestoreRepo.acceptCounterOffer(offer).onFailure { e ->
                feedbackFlow.value = e.localizedMessage ?: "Unable to accept driver offer"
            }
        }
    }

    fun rejectCounterOffer(offer: FareOfferDoc, rejectedMsg: String) {
        if (uiState.value.isTestMode) return
        viewModelScope.launch {
            firestoreRepo.rejectCounterOffer(offer.id)
                .onSuccess { feedbackFlow.value = rejectedMsg }
                .onFailure { e ->
                    feedbackFlow.value = e.localizedMessage ?: "Unable to reject driver offer"
                }
        }
    }

    fun bookAgain(ride: RideEntity) {
        draftFlow.update {
            it.copy(
                pickup = ride.pickup,
                dropoff = ride.dropoff,
                selectedVehicle = VehicleType.fromId(ride.vehicleType),
                fareAdjustmentPkr = 0,
                paymentMethod = PaymentMethod.fromCode(ride.paymentMethod)
            )
        }
    }

    fun simulateTestDriverAccept(rideId: Long, noDriverMsg: String) {
        if (!uiState.value.isTestMode) return
        viewModelScope.launch {
            val assigned = repository.assignTestDriver(rideId)
            if (!assigned) {
                feedbackFlow.value = noDriverMsg
            }
        }
    }

    fun advancePassengerRideTestStep(ride: RideEntity, noDriverMsg: String) {
        if (!uiState.value.isTestMode) return
        viewModelScope.launch {
            when (RideStatus.fromCode(ride.status)) {
                RideStatus.SEARCHING -> {
                    if (!repository.assignTestDriver(ride.id)) {
                        feedbackFlow.value = noDriverMsg
                    }
                }
                RideStatus.DRIVER_ASSIGNED -> repository.advanceRideStatus(ride.id, RideStatus.DRIVER_ARRIVED)
                RideStatus.DRIVER_ARRIVED -> repository.advanceRideStatus(ride.id, RideStatus.IN_PROGRESS)
                RideStatus.IN_PROGRESS -> repository.advanceRideStatus(ride.id, RideStatus.COMPLETED)
                else -> Unit
            }
        }
    }

    fun cancelPassengerRide(rideId: Long) {
        viewModelScope.launch {
            if (uiState.value.isTestMode) {
                repository.cancelRide(rideId)
            } else {
                val target = rideDocMap[rideId] ?: return@launch
                val res = if (target.first) {
                    firestoreRepo.cancelActiveTrip(target.second)
                } else {
                    firestoreRepo.cancelBooking(target.second)
                }
                res.onFailure { e ->
                    feedbackFlow.value = e.localizedMessage ?: "Unable to cancel ride"
                }
            }
        }
    }

    fun submitRideRating(rideId: Long, stars: Int) {
        viewModelScope.launch {
            if (uiState.value.isTestMode) {
                repository.rateCompletedRide(rideId, stars)
            } else {
                val target = rideDocMap[rideId] ?: return@launch
                if (target.first) {
                    firestoreRepo.rateCompletedTrip(target.second, stars).onFailure { e ->
                        feedbackFlow.value = e.localizedMessage ?: "Unable to submit rating"
                    }
                }
            }
        }
    }

    // Test Mode Sandbox Wallet Top-Up (strictly blocked in Public Mode)
    fun topUpTestWallet(amountPkr: Int, methodLabel: String, toastMsg: String) {
        if (!uiState.value.isTestMode) return
        viewModelScope.launch {
            repository.topUpTestWallet(amountPkr, methodLabel)
            feedbackFlow.value = toastMsg
        }
    }

    // Driver Mode
    fun toggleDriverOnline(
        online: Boolean,
        approvalRequiredMsg: String,
        settlementBlockedMsg: String = "Previous day's cash commission must be settled first."
    ) {
        val driver = uiState.value.currentDriver ?: return
        if (online && VerificationStatus.fromCode(driver.verificationStatus) != VerificationStatus.APPROVED) {
            feedbackFlow.value = approvalRequiredMsg
            return
        }
        if (online && uiState.value.driverSettlementOverview.isRideAcceptanceLocked) {
            feedbackFlow.value = settlementBlockedMsg
            return
        }
        viewModelScope.launch {
            if (uiState.value.isTestMode) {
                repository.toggleDriverOnline(driver.id, online)
            } else {
                firestoreRepo.toggleDriverOnline(user.uid, online).onFailure { e ->
                    feedbackFlow.value = e.localizedMessage ?: "Failed to update online status"
                }
            }
        }
    }

    fun generateNewTestRequest() {
        if (!uiState.value.isTestMode) return
        viewModelScope.launch {
            val driver = uiState.value.currentDriver
            val targetCity = driver?.let { firestoreRepo.normalizeCityId(it.city) }
                ?: uiState.value.preferences.activeCityId
            val targetVehicle = driver?.vehicleType?.let { VehicleType.fromId(it) }
            repository.generateTestPassengerRequest(targetCity, targetVehicle)
        }
    }

    fun driverAcceptRequest(
        ride: RideEntity,
        fareOverride: Int? = null,
        approvalRequiredMsg: String,
        counterOfferSentMsg: String = "Counter-offer sent!",
        settlementBlockedMsg: String = "Previous day's cash commission must be settled first."
    ) {
        val driver = uiState.value.currentDriver ?: return
        if (VerificationStatus.fromCode(driver.verificationStatus) != VerificationStatus.APPROVED) {
            feedbackFlow.value = approvalRequiredMsg
            return
        }
        if (uiState.value.driverSettlementOverview.isRideAcceptanceLocked) {
            feedbackFlow.value = settlementBlockedMsg
            return
        }
        val effectiveDriver = if (driver.driverPhotoUrl.isBlank() && user.photoUrl != null) {
            driver.copy(driverPhotoUrl = user.photoUrl.toString())
        } else {
            driver
        }
        viewModelScope.launch {
            if (uiState.value.isTestMode) {
                repository.driverAcceptRide(ride.id, effectiveDriver, fareOverride)
            } else {
                val bookingDoc = openBookingDocsByStableId[ride.id] ?: return@launch
                if (fareOverride == null) {
                    firestoreRepo.driverAcceptBooking(bookingDoc.id, user.uid, effectiveDriver).onFailure { e ->
                        feedbackFlow.value = e.localizedMessage ?: "Failed to accept booking"
                    }
                } else {
                    firestoreRepo.driverSendCounterOffer(bookingDoc, user.uid, effectiveDriver, fareOverride)
                        .onSuccess {
                            feedbackFlow.value = counterOfferSentMsg
                        }
                        .onFailure { e ->
                            feedbackFlow.value = e.localizedMessage ?: "Failed to send counter-offer"
                        }
                }
            }
        }
    }

    fun skipRequest(rideId: Long) {
        skippedIdsFlow.update { it + rideId }
    }

    fun driverMarkArrived(rideId: Long) {
        viewModelScope.launch {
            if (uiState.value.isTestMode) {
                repository.advanceRideStatus(rideId, RideStatus.DRIVER_ARRIVED)
            } else {
                val target = rideDocMap[rideId] ?: return@launch
                if (target.first) {
                    firestoreRepo.driverAdvanceTripStatus(target.second, RideStatus.DRIVER_ARRIVED)
                        .onFailure { e -> feedbackFlow.value = e.localizedMessage }
                }
            }
        }
    }

    fun driverVerifyPinAndStart(ride: RideEntity, enteredPin: String, invalidPinMsg: String): Boolean {
        val cleanPin = enteredPin.trim()
        if (!cleanPin.matches(Regex("^[0-9]{4}$")) || ride.ridePin == "----" || cleanPin != ride.ridePin) {
            feedbackFlow.value = invalidPinMsg
            return false
        }
        viewModelScope.launch {
            if (uiState.value.isTestMode) {
                repository.advanceRideStatus(ride.id, RideStatus.IN_PROGRESS)
            } else {
                val target = rideDocMap[ride.id] ?: return@launch
                if (target.first) {
                    firestoreRepo.driverAdvanceTripStatus(target.second, RideStatus.IN_PROGRESS)
                        .onFailure { e -> feedbackFlow.value = e.localizedMessage }
                }
            }
        }
        return true
    }

    fun driverCompleteTrip(rideId: Long) {
        viewModelScope.launch {
            if (uiState.value.isTestMode) {
                repository.advanceRideStatus(rideId, RideStatus.COMPLETED)
            } else {
                val target = rideDocMap[rideId] ?: return@launch
                if (target.first) {
                    firestoreRepo.driverAdvanceTripStatus(target.second, RideStatus.COMPLETED)
                        .onFailure { e -> feedbackFlow.value = e.localizedMessage }
                }
            }
        }
    }

    fun submitDriverVerification(
        fullName: String,
        city: String,
        phone: String,
        cnic: String,
        licenseNumber: String,
        vehicleType: VehicleType,
        vehicleModel: String,
        plateNumber: String,
        photoUri: String,
        successMsg: String,
        errorMsg: String
    ) {
        if (fullName.isBlank() || phone.isBlank() || cnic.isBlank() || licenseNumber.isBlank() || plateNumber.isBlank()) {
            feedbackFlow.value = errorMsg
            return
        }
        val isTest = uiState.value.isTestMode
        val driverGooglePhotoUrl = user.photoUrl?.toString()
        viewModelScope.launch {
            if (isTest) {
                repository.submitDriverVerification(
                    fullName = fullName,
                    city = city,
                    phone = phone,
                    cnic = cnic,
                    licenseNumber = licenseNumber,
                    vehicleType = vehicleType,
                    vehicleModel = vehicleModel,
                    plateNumber = plateNumber,
                    photoUri = photoUri,
                    isTestData = true
                )
                feedbackFlow.value = successMsg
            } else {
                firestoreRepo.submitDriverVerification(
                    uid = user.uid,
                    fullName = fullName,
                    city = city,
                    phone = phone,
                    cnic = cnic,
                    licenseNumber = licenseNumber,
                    vehicleType = vehicleType,
                    vehicleModel = vehicleModel,
                    plateNumber = plateNumber,
                    photoUri = photoUri,
                    driverPhotoUrl = driverGooglePhotoUrl
                ).onSuccess {
                    feedbackFlow.value = successMsg
                }.onFailure { e ->
                    feedbackFlow.value = e.localizedMessage ?: "Driver submission failed"
                }
            }
        }
    }

    // Server-Verified Firebase Admin Session (Zero hardcoded Owner passwords/codes)
    fun verifyOwnerAccessWithServer(notAuthorizedMsg: String) {
        if (ownerVerifyingFlow.value) return
        viewModelScope.launch {
            ownerVerifyingFlow.value = true
            val isAuthorized = firestoreRepo.verifyOwnerAccess().getOrDefault(false)
            ownerVerifyingFlow.value = false
            isVerifiedOwnerFlow.value = isAuthorized
            if (isAuthorized) {
                repository.setOwnerSessionUid(user.uid)
                ownerSessionFlow.value = OwnerSessionState(
                    isAuthenticated = true,
                    sessionToken = OwnerAuthManager.newSessionToken(),
                    loginTimestamp = System.currentTimeMillis()
                )
            } else {
                repository.setOwnerSessionUid(null)
                ownerSessionFlow.value = OwnerSessionState()
                feedbackFlow.value = notAuthorizedMsg
            }
        }
    }

    fun logoutOwnerSession() {
        ownerSessionFlow.value = OwnerSessionState()
        viewModelScope.launch { repository.setOwnerSessionUid(null) }
    }

    fun ownerProvisionAdmin(
        uid: String,
        email: String,
        displayName: String,
        active: Boolean,
        invalidMsg: String,
        successMsg: String
    ) {
        if (!ownerSessionFlow.value.isAuthenticated || uiState.value.isTestMode) return
        viewModelScope.launch {
            firestoreRepo.ownerProvisionAdmin(uid, email, displayName, active)
                .onSuccess { feedbackFlow.value = successMsg }
                .onFailure { e ->
                    feedbackFlow.value = if (e is IllegalArgumentException) invalidMsg
                    else e.localizedMessage ?: invalidMsg
                }
        }
    }

    fun ownerApproveDriver(driverId: Long) {
        if (!ownerSessionFlow.value.isAuthenticated) return
        viewModelScope.launch {
            if (uiState.value.isTestMode) {
                repository.updateDriverVerification(driverId, VerificationStatus.APPROVED)
            } else {
                val driverUid = firestoreRepo.docIdFor(driverId) ?: return@launch
                firestoreRepo.ownerUpdateDriverVerification(driverUid, VerificationStatus.APPROVED)
                    .onFailure { e -> feedbackFlow.value = e.localizedMessage }
            }
        }
    }

    fun ownerRejectDriver(driverId: Long) {
        if (!ownerSessionFlow.value.isAuthenticated) return
        viewModelScope.launch {
            if (uiState.value.isTestMode) {
                repository.updateDriverVerification(driverId, VerificationStatus.REJECTED)
            } else {
                val driverUid = firestoreRepo.docIdFor(driverId) ?: return@launch
                firestoreRepo.ownerUpdateDriverVerification(driverUid, VerificationStatus.REJECTED)
                    .onFailure { e -> feedbackFlow.value = e.localizedMessage }
            }
        }
    }

    fun ownerUpdateFareRate(vehicleType: VehicleType, baseFare: Int, perKm: Int, savedMsg: String) {
        if (!ownerSessionFlow.value.isAuthenticated) return
        viewModelScope.launch {
            if (uiState.value.isTestMode) {
                repository.updateFareRate(vehicleType, baseFare, perKm)
                feedbackFlow.value = savedMsg
            } else {
                firestoreRepo.ownerUpdateFareRate(vehicleType, baseFare, perKm)
                    .onSuccess {
                        repository.updateFareRate(vehicleType, baseFare, perKm)
                        feedbackFlow.value = savedMsg
                    }
                    .onFailure { e -> feedbackFlow.value = e.localizedMessage }
            }
        }
    }

    fun ownerRecordWithdrawal(
        amountPkr: Int,
        methodLabel: String,
        accountReference: String,
        invalidAmountMsg: String,
        insufficientMsg: String,
        successMsg: String,
        cloudNoticeMsg: String = ""
    ) {
        if (!ownerSessionFlow.value.isAuthenticated) return
        val cleanMethod = methodLabel.trim().ifBlank { "Bank Transfer" }
        val cleanAccount = accountReference.trim()
        val ownerBal = uiState.value.ownerData?.ownerWalletBalancePkr ?: 0
        if (amountPkr <= 0 ||
            (!uiState.value.isTestMode && amountPkr !in 100..5_000_000) ||
            cleanAccount.length < 4
        ) {
            feedbackFlow.value = invalidAmountMsg
            return
        }
        if (amountPkr > ownerBal) {
            feedbackFlow.value = insufficientMsg
            return
        }
        viewModelScope.launch {
            if (uiState.value.isTestMode) {
                repository.recordOwnerWithdrawal(
                    amountPkr = amountPkr,
                    methodLabel = cleanMethod,
                    accountReference = cleanAccount,
                    isTestData = true
                )
                val now = Timestamp.now()
                val ownerDoc = WithdrawalRequestDoc(
                    id = "test_ow_${System.currentTimeMillis()}",
                    userId = user.uid,
                    role = "OWNER",
                    amountPkr = amountPkr,
                    methodLabel = cleanMethod,
                    accountReference = cleanAccount,
                    status = "PAID",
                    createdAt = now,
                    updatedAt = now
                )
                testWithdrawalsFlow.update { listOf(ownerDoc) + it }
                feedbackFlow.value = successMsg
            } else {
                firestoreRepo.ownerRecordWithdrawal(amountPkr, cleanMethod, cleanAccount)
                    .onSuccess { feedbackFlow.value = successMsg }
                    .onFailure { e ->
                        feedbackFlow.value = e.localizedMessage ?: cloudNoticeMsg.ifBlank { invalidAmountMsg }
                    }
            }
        }
    }

    fun submitDriverWithdrawal(
        amountPkr: Int,
        methodLabel: String,
        accountReference: String,
        invalidInputMsg: String,
        insufficientMsg: String,
        submittedMsg: String
    ) {
        val state = uiState.value
        val cleanAccount = accountReference.trim()
        val cleanMethod = methodLabel.trim()
        if (amountPkr !in 100..5_000_000 || cleanAccount.length < 4 || cleanMethod.length < 2) {
            feedbackFlow.value = invalidInputMsg
            return
        }
        if (amountPkr > state.walletBalancePkr) {
            feedbackFlow.value = insufficientMsg
            return
        }
        viewModelScope.launch {
            if (state.isTestMode) {
                val now = Timestamp.now()
                val newDoc = WithdrawalRequestDoc(
                    id = "test_w_${System.currentTimeMillis()}",
                    userId = user.uid,
                    role = "DRIVER",
                    amountPkr = amountPkr,
                    methodLabel = cleanMethod,
                    accountReference = cleanAccount,
                    status = "REQUESTED",
                    createdAt = now,
                    updatedAt = now
                )
                testWithdrawalsFlow.update { listOf(newDoc) + it }
                feedbackFlow.value = submittedMsg
            } else {
                firestoreRepo.submitDriverWithdrawal(
                    uid = user.uid,
                    amountPkr = amountPkr,
                    methodLabel = cleanMethod,
                    accountReference = cleanAccount
                ).onSuccess {
                    feedbackFlow.value = submittedMsg
                }.onFailure { e ->
                    feedbackFlow.value = e.localizedMessage ?: invalidInputMsg
                }
            }
        }
    }

    fun ownerUpdateWithdrawalStatus(
        withdrawalId: String,
        nextStatus: String,
        updatedMsg: String
    ) {
        if (!ownerSessionFlow.value.isAuthenticated) return
        viewModelScope.launch {
            if (uiState.value.isTestMode) {
                val now = Timestamp.now()
                val target = testWithdrawalsFlow.value.firstOrNull { it.id == withdrawalId }
                if (target != null && target.status != "PAID" && nextStatus == "PAID" && target.role == "DRIVER") {
                    repository.recordTestWithdrawalDebit(
                        amountPkr = target.amountPkr,
                        methodLabel = target.methodLabel,
                        accountReference = target.accountReference
                    )
                }
                testWithdrawalsFlow.update { current ->
                    current.map { w ->
                        if (w.id == withdrawalId && w.status != "PAID") {
                            w.copy(status = nextStatus, updatedAt = now)
                        } else w
                    }
                }
                feedbackFlow.value = updatedMsg
            } else {
                firestoreRepo.ownerUpdateWithdrawalStatus(withdrawalId, nextStatus)
                    .onSuccess { feedbackFlow.value = updatedMsg }
                    .onFailure { e -> feedbackFlow.value = e.localizedMessage ?: "Failed to update withdrawal" }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Daily Driver Cash Commission Settlement Actions
    // -----------------------------------------------------------------------
    fun submitCommissionPayment(
        operatingDate: String,
        amountPkr: Int,
        method: SettlementPaymentMethod,
        referenceNumber: String,
        proofUri: String?,
        driverNote: String?,
        emptyRefErrorMsg: String,
        invalidAmountErrorMsg: String,
        overpaymentErrorMsg: String,
        duplicateRefErrorMsg: String,
        submittedMsg: String,
        syncPendingMsg: String
    ) {
        val state = uiState.value
        val driver = state.currentDriver ?: return
        val driverUid = if (state.isTestMode) "test_${driver.id}" else user.uid
        val targetDate = operatingDate.ifBlank {
            state.driverSettlementOverview.oldestDueDateKey ?: PakistanTime.todayDateKey()
        }
        val daySummary = state.driverSettlementOverview.summaries.firstOrNull { it.operatingDate == targetDate }
        val remainingDue = daySummary?.remainingPayablePkr ?: 0
        val cleanRef = referenceNumber.trim()
        val idempotencyKey = "${driverUid}_${targetDate}_${method.code}_${cleanRef.lowercase()}_$amountPkr"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)

        when (val validation = CommissionSettlementCalculator.validateSubmission(
            amountPkr = amountPkr,
            method = method,
            referenceNumber = cleanRef,
            idempotencyKey = idempotencyKey,
            remainingPayableForDatePkr = remainingDue,
            existingPayments = state.driverCommissionPayments
        )) {
            is PaymentValidationResult.Invalid -> {
                feedbackFlow.value = when (validation.reasonKey) {
                    ValidationFailureReason.EMPTY_OR_SHORT_REFERENCE -> emptyRefErrorMsg
                    ValidationFailureReason.INVALID_AMOUNT -> invalidAmountErrorMsg
                    ValidationFailureReason.OVERPAYMENT_EXCEEDS_DUE -> overpaymentErrorMsg
                    ValidationFailureReason.DUPLICATE_REFERENCE,
                    ValidationFailureReason.DUPLICATE_IDEMPOTENCY -> duplicateRefErrorMsg
                }
                return
            }
            PaymentValidationResult.Valid -> Unit
        }

        val paymentId = "cp_${System.currentTimeMillis()}_${Random.nextInt(1000, 9999)}"
        val item = CommissionPaymentItem(
            paymentId = paymentId,
            driverUid = driverUid,
            driverName = driver.fullName.ifBlank { "Driver" },
            driverPlate = driver.plateNumber.ifBlank { "N/A" },
            operatingDate = targetDate,
            amountPkr = amountPkr,
            method = method,
            referenceNumber = cleanRef,
            proofUri = proofUri?.takeIf { it.isNotBlank() },
            idempotencyKey = idempotencyKey,
            status = CommissionPaymentStatus.PENDING_VERIFICATION,
            driverNote = driverNote?.takeIf { it.isNotBlank() }
        )

        viewModelScope.launch {
            if (state.isTestMode) {
                testCommissionPaymentsFlow.update { listOf(item) + it }
                feedbackFlow.value = submittedMsg
            } else {
                firestoreRepo.submitCommissionPayment(item)
                    .onSuccess {
                        pendingSyncPaymentsFlow.update { list -> list.filterNot { it.paymentId == paymentId } }
                        feedbackFlow.value = submittedMsg
                    }
                    .onFailure { e ->
                        if (firestoreRepo.isTransientError(e)) {
                            val queued = item.copy(status = CommissionPaymentStatus.SYNC_PENDING)
                            pendingSyncPaymentsFlow.update { list ->
                                if (list.any { it.idempotencyKey == queued.idempotencyKey }) list else listOf(queued) + list
                            }
                            feedbackFlow.value = syncPendingMsg
                        } else {
                            feedbackFlow.value = e.localizedMessage ?: duplicateRefErrorMsg
                        }
                    }
            }
        }
    }

    fun retryPendingSyncPayment(
        paymentId: String,
        submittedMsg: String,
        syncPendingMsg: String
    ) {
        val state = uiState.value
        if (state.isTestMode) return
        val queued = pendingSyncPaymentsFlow.value.firstOrNull { it.paymentId == paymentId } ?: return
        viewModelScope.launch {
            val retrying = queued.copy(status = CommissionPaymentStatus.PENDING_VERIFICATION)
            firestoreRepo.submitCommissionPayment(retrying)
                .onSuccess {
                    pendingSyncPaymentsFlow.update { list -> list.filterNot { it.paymentId == paymentId } }
                    feedbackFlow.value = submittedMsg
                }
                .onFailure { e ->
                    feedbackFlow.value = if (firestoreRepo.isTransientError(e)) {
                        syncPendingMsg
                    } else {
                        pendingSyncPaymentsFlow.update { list -> list.filterNot { it.paymentId == paymentId } }
                        e.localizedMessage ?: "Submission rejected"
                    }
                }
        }
    }

    fun ownerReviewCommissionPayment(
        payment: CommissionPaymentItem,
        nextStatus: CommissionPaymentStatus,
        adminNote: String?,
        updatedMsg: String
    ) {
        if (!ownerSessionFlow.value.isAuthenticated) return
        val state = uiState.value
        viewModelScope.launch {
            if (state.isTestMode) {
                val now = System.currentTimeMillis()
                testCommissionPaymentsFlow.update { list ->
                    list.map { item ->
                        if (item.paymentId == payment.paymentId && item.status != CommissionPaymentStatus.VERIFIED) {
                            item.copy(
                                status = nextStatus,
                                adminNote = adminNote?.takeIf { it.isNotBlank() },
                                reviewedByUid = user.uid,
                                reviewedAtMillis = now
                            )
                        } else item
                    }
                }
                feedbackFlow.value = updatedMsg
            } else {
                val ownerData = state.ownerData
                val driverRow = ownerData?.driverSettlementRows?.firstOrNull { it.driverUid == payment.driverUid }
                val existingDriverPayments = ownerData?.commissionPayments
                    ?.filter { it.driverUid == payment.driverUid }
                    .orEmpty()
                val updatedPayments = existingDriverPayments.map { item ->
                    if (item.paymentId == payment.paymentId) {
                        item.copy(status = nextStatus, adminNote = adminNote)
                    } else item
                }
                val ridesFacts = driverRow?.dailySummaries.orEmpty().flatMap { day ->
                    val facts = mutableListOf<SettlementRideFact>()
                    if (day.totalDigitalPaymentsPkr > 0 || day.preDeductedDigitalCommissionPkr > 0) {
                        facts.add(
                            SettlementRideFact(
                                tripKey = "sum_dig_${day.operatingDate}",
                                driverUid = payment.driverUid,
                                driverName = driverRow?.driverName ?: payment.driverName,
                                driverPlate = driverRow?.driverPlate ?: payment.driverPlate,
                                grossFarePkr = day.totalDigitalPaymentsPkr,
                                commissionPkr = day.preDeductedDigitalCommissionPkr,
                                paymentMethod = PaymentMethod.DEMO_WALLET.code,
                                commissionAlreadyDeducted = true,
                                operatingDate = day.operatingDate
                            )
                        )
                    }
                    if (day.totalCashCollectedPkr > 0 || day.cashCommissionOwedPkr > 0) {
                        facts.add(
                            SettlementRideFact(
                                tripKey = "sum_cash_${day.operatingDate}",
                                driverUid = payment.driverUid,
                                driverName = driverRow?.driverName ?: payment.driverName,
                                driverPlate = driverRow?.driverPlate ?: payment.driverPlate,
                                grossFarePkr = day.totalCashCollectedPkr,
                                commissionPkr = day.cashCommissionOwedPkr,
                                paymentMethod = PaymentMethod.CASH.code,
                                commissionAlreadyDeducted = false,
                                operatingDate = day.operatingDate
                            )
                        )
                    }
                    facts
                }
                val recomputedOverview = CommissionSettlementCalculator.computeDriverOverview(
                    driverUid = payment.driverUid,
                    driverName = payment.driverName,
                    driverPlate = payment.driverPlate,
                    driverExplicitBlocked = false,
                    rides = ridesFacts,
                    serverSettlements = emptyList(),
                    payments = updatedPayments
                )
                val updatedDaySummary = recomputedOverview.summaries.firstOrNull { it.operatingDate == payment.operatingDate }

                firestoreRepo.ownerReviewCommissionPayment(
                    payment = payment,
                    nextStatus = nextStatus,
                    adminNote = adminNote,
                    daySummaryAfterReview = updatedDaySummary,
                    remainingPriorDayOutstandingPkr = recomputedOverview.previousDaysOutstandingPkr,
                    totalDriverOutstandingPkr = recomputedOverview.totalOutstandingPkr
                ).onSuccess {
                    feedbackFlow.value = updatedMsg
                }.onFailure { e ->
                    feedbackFlow.value = e.localizedMessage ?: "Failed to update commission payment"
                }
            }
        }
    }

    fun deleteMyAccount(
        testModeMsg: String,
        recentLoginMsg: String,
        successMsg: String,
        onDeletedSignOut: () -> Unit
    ) {
        val state = uiState.value
        viewModelScope.launch {
            if (state.isTestMode) {
                repository.resetTestSandboxData()
                prefs.setTestMode(false)
                feedbackFlow.value = testModeMsg
            } else {
                logoutOwnerSession()
                when (val outcome = firestoreRepo.deleteCurrentAccount(user)) {
                    is FirestoreRepository.AccountDeleteOutcome.Success -> {
                        prefs.clearAccountSession()
                        feedbackFlow.value = successMsg
                        onDeletedSignOut()
                    }
                    is FirestoreRepository.AccountDeleteOutcome.RequiresRecentLogin -> {
                        feedbackFlow.value = recentLoginMsg
                    }
                    is FirestoreRepository.AccountDeleteOutcome.Failed -> {
                        feedbackFlow.value = outcome.reason?.takeIf { it.isNotBlank() } ?: recentLoginMsg
                    }
                }
            }
        }
    }

    private data class CoreBundle(
        val preferences: UserPreferences,
        val activeRide: RideEntity?,
        val passengerRides: List<RideEntity>,
        val openRequests: List<RideEntity>,
        val currentPassenger: PassengerEntity?
    )

    private data class SecondaryBundle(
        val walletBalance: Int,
        val walletTx: List<WalletTransactionEntity>,
        val fareConfigs: Map<VehicleType, FareConfigEntity>,
        val currentDriver: DriverEntity?,
        val driverActiveRide: RideEntity?,
        val driverCompletedRides: List<RideEntity>,
        val driverWithdrawals: List<WithdrawalRequestDoc>,
        val driverSettlementOverview: DriverSettlementOverview,
        val driverCommissionPayments: List<CommissionPaymentItem>
    )

    private data class LocalUiBundle(
        val isReady: Boolean,
        val draft: BookingDraft,
        val ownerSession: OwnerSessionState,
        val ownerVerifying: Boolean,
        val ownerData: OwnerDashboardData?,
        val skippedIds: Set<Long>,
        val feedback: String?,
        val incomingOffers: List<FareOfferDoc>,
        val isVerifiedOwnerAccount: Boolean
    )
}
