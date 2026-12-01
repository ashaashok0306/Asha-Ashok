package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "passengers")
data class PassengerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val phone: String,
    val city: String,
    val totalRides: Int = 0,
    val totalSpentPkr: Int = 0,
    val isTestData: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "rides")
data class RideEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val passengerId: Long = 0,
    val passengerName: String,
    val cityId: String,
    val pickup: String,
    val dropoff: String,
    val distanceKm: Double,
    val vehicleType: String,
    val farePkr: Int,
    val paymentMethod: String,
    val status: String,
    val driverId: Long? = null,
    val driverName: String = "",
    val driverPlate: String = "",
    val driverPhone: String = "",
    val driverVehicleModel: String = "",
    val driverPhotoUrl: String = "",
    val driverVehiclePhotoUri: String = "",
    val driverRating: Double = 4.9,
    val ridePin: String = "4829",
    val ratingGiven: Int = 0,
    val isPassengerSelfBooked: Boolean = true,
    val isTestData: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "drivers")
data class DriverEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val city: String,
    val phone: String,
    val cnic: String,
    val licenseNumber: String,
    val vehicleType: String,
    val vehicleModel: String,
    val plateNumber: String,
    val photoUri: String = "",
    val driverPhotoUrl: String = "",
    val verificationStatus: String,
    val rating: Double = 4.9,
    val totalTrips: Int = 0,
    val earningsPkr: Int = 0,
    val isOnline: Boolean = false,
    val isTestData: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "wallet_transactions")
data class WalletTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titleEn: String,
    val titleUr: String,
    val amountPkr: Int,
    val isCredit: Boolean,
    val methodLabel: String,
    val isTestData: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "owner_wallet_transactions")
data class OwnerWalletTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titleEn: String,
    val titleUr: String,
    val rideId: Long? = null,
    val amountPkr: Int,
    val isCredit: Boolean,
    val methodLabel: String,
    val isTestData: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "fare_configs")
data class FareConfigEntity(
    @PrimaryKey val vehicleType: String,
    val baseFarePkr: Int,
    val perKmPkr: Int,
    val minFarePkr: Int
)
