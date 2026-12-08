package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FarmingType {
    ORGANIC,
    TRADITIONAL,
    MIXED,
    HORTICULTURE,
    DAIRY_CROP;

    companion object {
        fun fromRaw(raw: String?): FarmingType =
            entries.firstOrNull { it.name == raw } ?: MIXED
    }
}

enum class PostCategory {
    CROP_ADVICE,
    MANDI_PRICE,
    WEATHER_SOIL,
    SUCCESS_STORY,
    EQUIPMENT;

    companion object {
        fun fromRaw(raw: String?): PostCategory =
            entries.firstOrNull { it.name == raw } ?: CROP_ADVICE
    }
}

@Keep
@IgnoreExtraProperties
data class PublicFarmer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val state: String = "",
    val district: String = "",
    val village: String = "",
    val crops: List<String> = emptyList(),
    val farmSizeAcres: Double = 0.0,
    val farmingType: String = FarmingType.MIXED.name,
    val preferredLanguage: String = "en",
    val accountStatus: String = "active",
    val mobileVerified: Boolean = false,
    val bio: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedFarmingType: FarmingType get() = FarmingType.fromRaw(farmingType)
    val locationLabel: String get() = listOf(village, district, state).filter { it.isNotBlank() }.joinToString(", ")
}

@Keep
@IgnoreExtraProperties
data class FarmerPrivate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mobileNumber: String = "",
    val email: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class KisanPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorLocation: String = "",
    val category: String = PostCategory.CROP_ADVICE.name,
    val cropTag: String = "",
    val content: String = "",
    val imageBase64: String? = null,
    val visibility: String = "community",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: PostCategory get() = PostCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val postVisibility: String = "community",
    val authorId: String = "",
    val authorName: String = "",
    val authorLocation: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FarmerChat(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val userAId: String = "",
    val userAName: String = "",
    val userBId: String = "",
    val userBName: String = "",
    val lastMessage: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun peerName(myUid: String): String = if (userAId == myUid) userBName else userAName
    fun peerUid(myUid: String): String = if (userAId == myUid) userBId else userAId
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantUids: List<String> = emptyList(),
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MandiRate(
    @DocumentId val id: String = "",
    val cropName: String = "",
    val mandiName: String = "",
    val state: String = "",
    val district: String = "",
    val minPricePerQuintal: Long = 0L,
    val maxPricePerQuintal: Long = 0L,
    val modalPricePerQuintal: Long = 0L,
    val latitude: Double = 20.4625,
    val longitude: Double = 85.8830,
    val reportedByUid: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class RegionalMandiHub(
    val id: String,
    val mandiName: String,
    val state: String,
    val district: String,
    val cropName: String,
    val minPrice: Int,
    val modalPrice: Int,
    val maxPrice: Int,
    val latitude: Double,
    val longitude: Double
)

object IndiaAgriCatalog {
    val commonCrops = listOf(
        "Paddy / Rice",
        "Wheat",
        "Turmeric",
        "Mustard",
        "Maize",
        "Pulses (Arhar/Moong)",
        "Tomato",
        "Potato",
        "Onion",
        "Sugarcane",
        "Cotton",
        "Groundnut",
        "Brinjal",
        "Green Chilli"
    )

    val indianStates = listOf(
        "Odisha",
        "Andhra Pradesh",
        "Bihar",
        "Chhattisgarh",
        "Gujarat",
        "Haryana",
        "Jharkhand",
        "Karnataka",
        "Madhya Pradesh",
        "Maharashtra",
        "Punjab",
        "Rajasthan",
        "Tamil Nadu",
        "Telangana",
        "Uttar Pradesh",
        "West Bengal"
    )

    val referenceMandiHubs = listOf(
        RegionalMandiHub(
            id = "hub_cuttack",
            mandiName = "Cuttack Malgodown Krishi Mandi",
            state = "Odisha",
            district = "Cuttack",
            cropName = "Paddy / Rice",
            minPrice = 2280,
            modalPrice = 2360,
            maxPrice = 2450,
            latitude = 20.4625,
            longitude = 85.8830
        ),
        RegionalMandiHub(
            id = "hub_sambalpur",
            mandiName = "Sambalpur Khetrajpur Mandi",
            state = "Odisha",
            district = "Sambalpur",
            cropName = "Turmeric",
            minPrice = 7400,
            modalPrice = 8100,
            maxPrice = 8650,
            latitude = 21.4669,
            longitude = 83.9812
        ),
        RegionalMandiHub(
            id = "hub_ludhiana",
            mandiName = "Ludhiana Khanna Grain Mandi",
            state = "Punjab",
            district = "Ludhiana",
            cropName = "Wheat",
            minPrice = 2275,
            modalPrice = 2390,
            maxPrice = 2480,
            latitude = 30.7046,
            longitude = 76.2191
        ),
        RegionalMandiHub(
            id = "hub_nashik",
            mandiName = "Lasalgaon APMC Market",
            state = "Maharashtra",
            district = "Nashik",
            cropName = "Onion",
            minPrice = 1650,
            modalPrice = 2120,
            maxPrice = 2480,
            latitude = 20.1456,
            longitude = 74.2292
        ),
        RegionalMandiHub(
            id = "hub_indore",
            mandiName = "Indore Choithram Krishi Mandi",
            state = "Madhya Pradesh",
            district = "Indore",
            cropName = "Soybean / Pulses",
            minPrice = 4450,
            modalPrice = 4780,
            maxPrice = 5100,
            latitude = 22.6815,
            longitude = 75.8577
        ),
        RegionalMandiHub(
            id = "hub_guntur",
            mandiName = "Guntur Mirchi Yard",
            state = "Andhra Pradesh",
            district = "Guntur",
            cropName = "Green Chilli",
            minPrice = 9500,
            modalPrice = 11200,
            maxPrice = 12800,
            latitude = 16.3067,
            longitude = 80.4365
        ),
        RegionalMandiHub(
            id = "hub_varanasi",
            mandiName = "Varanasi Pahadia Mandi",
            state = "Uttar Pradesh",
            district = "Varanasi",
            cropName = "Potato",
            minPrice = 1420,
            modalPrice = 1680,
            maxPrice = 1900,
            latitude = 25.3516,
            longitude = 83.0038
        )
    )
}
