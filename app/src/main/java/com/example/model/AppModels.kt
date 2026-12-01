package com.example.model

import androidx.annotation.DrawableRes
import com.example.R

enum class AppLanguage {
    URDU,
    ENGLISH
}

enum class UserRole {
    PASSENGER,
    DRIVER,
    OWNER
}

enum class VehicleType(
    val id: String,
    val seats: Int,
    val etaMinutes: Int,
    @DrawableRes val photoRes: Int
) {
    BIKE(
        id = "BIKE",
        seats = 1,
        etaMinutes = 3,
        photoRes = R.drawable.img_vehicle_bike
    ),
    RICKSHAW(
        id = "RICKSHAW",
        seats = 3,
        etaMinutes = 4,
        photoRes = R.drawable.img_vehicle_rickshaw
    ),
    MINI(
        id = "MINI",
        seats = 4,
        etaMinutes = 5,
        photoRes = R.drawable.img_vehicle_mini
    ),
    SEDAN(
        id = "SEDAN",
        seats = 4,
        etaMinutes = 6,
        photoRes = R.drawable.img_vehicle_sedan
    ),
    AC_SEDAN(
        id = "AC_SEDAN",
        seats = 4,
        etaMinutes = 6,
        photoRes = R.drawable.img_vehicle_ac_sedan
    ),
    FAMILY_VAN(
        id = "FAMILY_VAN",
        seats = 7,
        etaMinutes = 8,
        photoRes = R.drawable.img_vehicle_family_van
    );

    companion object {
        fun fromId(id: String): VehicleType = entries.firstOrNull { it.id == id } ?: RICKSHAW
    }
}

enum class RideStatus(val code: String) {
    SEARCHING("SEARCHING"),
    DRIVER_ASSIGNED("DRIVER_ASSIGNED"),
    DRIVER_ARRIVED("DRIVER_ARRIVED"),
    IN_PROGRESS("IN_PROGRESS"),
    COMPLETED("COMPLETED"),
    CANCELLED("CANCELLED");

    companion object {
        fun fromCode(code: String): RideStatus = entries.firstOrNull { it.code == code } ?: SEARCHING
    }
}

enum class PaymentMethod(val code: String) {
    CASH("CASH"),
    DEMO_WALLET("DEMO_WALLET"),
    JAZZCASH_DEMO("JAZZCASH_DEMO"),
    EASYPAISA_DEMO("EASYPAISA_DEMO");

    companion object {
        fun fromCode(code: String): PaymentMethod = entries.firstOrNull { it.code == code } ?: CASH
    }
}

enum class VerificationStatus(val code: String) {
    PENDING("PENDING"),
    APPROVED("APPROVED"),
    REJECTED("REJECTED");

    companion object {
        fun fromCode(code: String): VerificationStatus = entries.firstOrNull { it.code == code } ?: PENDING
    }
}

enum class OwnerBookingFilter {
    ALL,
    PENDING,
    ACTIVE,
    COMPLETED,
    CANCELLED
}

enum class OwnerDriverFilter {
    ALL,
    PENDING,
    APPROVED,
    REJECTED
}

enum class OwnerUsersTab {
    DRIVERS,
    PASSENGERS,
    ADMINS
}

data class OwnerSessionState(
    val isAuthenticated: Boolean = false,
    val sessionToken: String? = null,
    val loginTimestamp: Long = 0L,
    val failedAttempts: Int = 0,
    val lockedUntilMillis: Long = 0L
)

data class PakistaniCity(
    val id: String,
    val nameEn: String,
    val nameUr: String,
    val landmarks: List<CityLandmark>
)

data class CityLandmark(
    val id: String,
    val nameEn: String,
    val nameUr: String,
    val mapX: Float,
    val mapY: Float
)

object PakistanCities {
    val all: List<PakistaniCity> = listOf(
        PakistaniCity(
            id = "lahore",
            nameEn = "Lahore",
            nameUr = "لاہور",
            landmarks = listOf(
                CityLandmark("lhr_liberty", "Liberty Market", "لبرٹی مارکیٹ", 0.52f, 0.45f),
                CityLandmark("lhr_johar", "Johar Town", "جوہر ٹاؤن", 0.25f, 0.72f),
                CityLandmark("lhr_dha", "DHA Phase 5", "ڈی ایچ اے فیز 5", 0.80f, 0.76f),
                CityLandmark("lhr_station", "Lahore Railway Station", "لاہور ریلوے اسٹیشن", 0.48f, 0.16f),
                CityLandmark("lhr_model", "Model Town", "ماڈل ٹاؤن", 0.44f, 0.64f),
                CityLandmark("lhr_mall", "Mall Road", "مال روڈ", 0.56f, 0.28f)
            )
        ),
        PakistaniCity(
            id = "karachi",
            nameEn = "Karachi",
            nameUr = "کراچی",
            landmarks = listOf(
                CityLandmark("khi_saddar", "Saddar Empress Market", "صدر ایمپریس مارکیٹ", 0.34f, 0.58f),
                CityLandmark("khi_clifton", "Clifton Block 5", "کلفٹن بلاک 5", 0.28f, 0.84f),
                CityLandmark("khi_gulshan", "Gulshan-e-Iqbal", "گلشن اقبال", 0.66f, 0.36f),
                CityLandmark("khi_tariq", "Tariq Road", "طارق روڈ", 0.52f, 0.50f),
                CityLandmark("khi_dha", "DHA Phase 6", "ڈی ایچ اے فیز 6", 0.46f, 0.86f)
            )
        ),
        PakistaniCity(
            id = "islamabad",
            nameEn = "Islamabad",
            nameUr = "اسلام آباد",
            landmarks = listOf(
                CityLandmark("isb_blue", "Blue Area", "بلیو ایریا", 0.54f, 0.42f),
                CityLandmark("isb_f10", "F-10 Markaz", "ایف-10 مرکز", 0.24f, 0.44f),
                CityLandmark("isb_centaurus", "Centaurus Mall", "سینٹورس مال", 0.44f, 0.48f),
                CityLandmark("isb_faizabad", "Faizabad Interchange", "فیض آباد انٹرچینج", 0.74f, 0.68f),
                CityLandmark("isb_g11", "G-11 Markaz", "جی-11 مرکز", 0.22f, 0.66f)
            )
        )
    )

    fun findById(id: String): PakistaniCity = all.firstOrNull { it.id == id } ?: all.first()
}
