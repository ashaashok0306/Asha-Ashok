package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PassengerDao {
    @Query("SELECT * FROM passengers WHERE isTestData = :isTestData ORDER BY createdAt DESC")
    fun observeAllPassengers(isTestData: Boolean): Flow<List<PassengerEntity>>

    @Query("SELECT * FROM passengers WHERE id = :id AND isTestData = :isTestData LIMIT 1")
    fun observePassengerById(id: Long, isTestData: Boolean): Flow<PassengerEntity?>

    @Query("SELECT * FROM passengers WHERE id = :id LIMIT 1")
    suspend fun getPassengerById(id: Long): PassengerEntity?

    @Query("SELECT * FROM passengers WHERE isTestData = :isTestData ORDER BY createdAt DESC LIMIT 1")
    suspend fun getFirstPassenger(isTestData: Boolean): PassengerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPassenger(passenger: PassengerEntity): Long

    @Update
    suspend fun updatePassenger(passenger: PassengerEntity)

    @Query("DELETE FROM passengers WHERE isTestData = 1")
    suspend fun clearTestData()
}

@Dao
interface RideDao {
    @Query("SELECT * FROM rides WHERE isTestData = :isTestData ORDER BY createdAt DESC")
    fun observeAllRides(isTestData: Boolean): Flow<List<RideEntity>>

    @Query("SELECT * FROM rides WHERE isPassengerSelfBooked = 1 AND isTestData = :isTestData ORDER BY createdAt DESC")
    fun observePassengerRides(isTestData: Boolean): Flow<List<RideEntity>>

    @Query("SELECT * FROM rides WHERE isPassengerSelfBooked = 1 AND isTestData = :isTestData AND status IN ('SEARCHING', 'DRIVER_ASSIGNED', 'DRIVER_ARRIVED', 'IN_PROGRESS') ORDER BY createdAt DESC LIMIT 1")
    fun observePassengerActiveRide(isTestData: Boolean): Flow<RideEntity?>

    @Query("SELECT * FROM rides WHERE status = 'SEARCHING' AND isTestData = :isTestData ORDER BY createdAt DESC")
    fun observeOpenRequests(isTestData: Boolean): Flow<List<RideEntity>>

    @Query("SELECT * FROM rides WHERE status IN ('DRIVER_ASSIGNED', 'DRIVER_ARRIVED', 'IN_PROGRESS') AND driverId = :driverId AND isTestData = :isTestData ORDER BY createdAt DESC LIMIT 1")
    fun observeDriverActiveRide(driverId: Long, isTestData: Boolean): Flow<RideEntity?>

    @Query("SELECT * FROM rides WHERE status = 'COMPLETED' AND driverId = :driverId AND isTestData = :isTestData ORDER BY createdAt DESC")
    fun observeDriverCompletedRides(driverId: Long, isTestData: Boolean): Flow<List<RideEntity>>

    @Query("SELECT * FROM rides WHERE id = :id LIMIT 1")
    suspend fun getRideById(id: Long): RideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRide(ride: RideEntity): Long

    @Update
    suspend fun updateRide(ride: RideEntity)

    @Query("DELETE FROM rides WHERE isTestData = 1")
    suspend fun clearTestData()
}

@Dao
interface DriverDao {
    @Query("SELECT * FROM drivers WHERE isTestData = :isTestData ORDER BY createdAt DESC")
    fun observeAllDrivers(isTestData: Boolean): Flow<List<DriverEntity>>

    @Query("SELECT * FROM drivers WHERE id = :id AND isTestData = :isTestData LIMIT 1")
    fun observeDriverById(id: Long, isTestData: Boolean): Flow<DriverEntity?>

    @Query("SELECT * FROM drivers WHERE id = :id LIMIT 1")
    suspend fun getDriverById(id: Long): DriverEntity?

    @Query("SELECT * FROM drivers WHERE isTestData = :isTestData ORDER BY createdAt DESC LIMIT 1")
    suspend fun getFirstDriver(isTestData: Boolean): DriverEntity?

    @Query("SELECT * FROM drivers WHERE verificationStatus = 'APPROVED' AND vehicleType = :vehicleType AND isTestData = :isTestData LIMIT 1")
    suspend fun findApprovedDriverForVehicle(vehicleType: String, isTestData: Boolean): DriverEntity?

    @Query("SELECT * FROM drivers WHERE verificationStatus = 'APPROVED' AND isTestData = :isTestData LIMIT 1")
    suspend fun findAnyApprovedDriver(isTestData: Boolean): DriverEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDriver(driver: DriverEntity): Long

    @Update
    suspend fun updateDriver(driver: DriverEntity)

    @Query("DELETE FROM drivers WHERE isTestData = 1")
    suspend fun clearTestData()
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallet_transactions WHERE isTestData = :isTestData ORDER BY createdAt DESC")
    fun observeTransactions(isTestData: Boolean): Flow<List<WalletTransactionEntity>>

    @Query("SELECT COALESCE(SUM(CASE WHEN isCredit = 1 THEN amountPkr ELSE -amountPkr END), 0) FROM wallet_transactions WHERE isTestData = :isTestData")
    fun observeBalance(isTestData: Boolean): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: WalletTransactionEntity): Long

    @Query("DELETE FROM wallet_transactions WHERE isTestData = 1")
    suspend fun clearTestData()
}

@Dao
interface OwnerWalletDao {
    @Query("SELECT * FROM owner_wallet_transactions WHERE isTestData = :isTestData ORDER BY createdAt DESC")
    fun observeOwnerTransactions(isTestData: Boolean): Flow<List<OwnerWalletTransactionEntity>>

    @Query("SELECT COALESCE(SUM(CASE WHEN isCredit = 1 THEN amountPkr ELSE -amountPkr END), 0) FROM owner_wallet_transactions WHERE isTestData = :isTestData")
    fun observeOwnerBalance(isTestData: Boolean): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOwnerTransaction(tx: OwnerWalletTransactionEntity): Long

    @Query("DELETE FROM owner_wallet_transactions WHERE isTestData = 1")
    suspend fun clearTestData()
}

@Dao
interface FareConfigDao {
    @Query("SELECT * FROM fare_configs")
    fun observeFareConfigs(): Flow<List<FareConfigEntity>>

    @Query("SELECT * FROM fare_configs WHERE vehicleType = :vehicleType LIMIT 1")
    suspend fun getFareConfig(vehicleType: String): FareConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(configs: List<FareConfigEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(config: FareConfigEntity)
}
