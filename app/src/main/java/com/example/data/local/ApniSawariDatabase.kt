package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PassengerEntity::class,
        RideEntity::class,
        DriverEntity::class,
        WalletTransactionEntity::class,
        OwnerWalletTransactionEntity::class,
        FareConfigEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class ApniSawariDatabase : RoomDatabase() {
    abstract fun passengerDao(): PassengerDao
    abstract fun rideDao(): RideDao
    abstract fun driverDao(): DriverDao
    abstract fun walletDao(): WalletDao
    abstract fun ownerWalletDao(): OwnerWalletDao
    abstract fun fareConfigDao(): FareConfigDao

    companion object {
        @Volatile
        private var INSTANCE: ApniSawariDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS passengers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        fullName TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        city TEXT NOT NULL,
                        totalRides INTEGER NOT NULL DEFAULT 0,
                        totalSpentPkr INTEGER NOT NULL DEFAULT 0,
                        isTestData INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS owner_wallet_transactions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        titleEn TEXT NOT NULL,
                        titleUr TEXT NOT NULL,
                        rideId INTEGER,
                        amountPkr INTEGER NOT NULL,
                        isCredit INTEGER NOT NULL,
                        methodLabel TEXT NOT NULL,
                        isTestData INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE rides ADD COLUMN passengerId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE rides ADD COLUMN isTestData INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE drivers ADD COLUMN isTestData INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE wallet_transactions ADD COLUMN isTestData INTEGER NOT NULL DEFAULT 0")

                // Quarantine previously seeded v1 demo rows into Test Mode so Public Mode stays clean
                db.execSQL(
                    """
                    UPDATE drivers SET isTestData = 1
                    WHERE cnic IN (
                        '35202-4819201-3',
                        '35201-7712304-5',
                        '42101-6629104-1',
                        '61101-3319022-7',
                        '35202-9910244-9'
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE rides SET isTestData = 1
                    WHERE passengerName LIKE '%Demo%'
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE wallet_transactions SET isTestData = 1
                    WHERE titleEn LIKE '%Demo%' OR methodLabel LIKE '%DEMO%' OR methodLabel LIKE '%Demo%'
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE rides ADD COLUMN driverPhone TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rides ADD COLUMN driverVehicleModel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rides ADD COLUMN driverPhotoUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE rides ADD COLUMN driverVehiclePhotoUri TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE drivers ADD COLUMN driverPhotoUrl TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): ApniSawariDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApniSawariDatabase::class.java,
                    "apni_sawari_demo.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
