package com.denis.shaormafinder.domain

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey
import java.io.Serializable


@Keep
@Entity(
    tableName = "stores",
    indices = [
        Index(value = ["IsPopular"]),
        Index(value = ["CategoryIds"]),
        Index(value = ["Tags"])
    ]
)
data class StoreModel(
    @PrimaryKey
    var firebaseKey: String = "",
    var Id: Int = 0,

    var CategoryIds: List<String> = emptyList(),

    var SubCategoryIds: List<String> = emptyList(),

    var Title: String = "",
    var Latitude: Double = 0.0,
    var Longitude: Double = 0.0,
    var Address: String = "",
    var Call: String = "",
    var Activity: String = "",
    var ShortAddress: String = "",
    var Hours: String = "",
    var ImagePath: String = "",
    var IsPopular: Boolean = false,
    var Tags: List<String> = emptyList(),
    /** Orașul localului (ex: "Iași"). Gol pentru datele vechi -> se deduce din adresă, vezi Cities. */
    var City: String = "",
    /** Site-ul localului (opțional). */
    var Website: String = "",
    /** Prețul produsului de referință, în lei (0 = necunoscut). */
    var AvgPrice: Int = 0,
    /** Ce produs are prețul de mai sus, de ex. "Shaorma mare de pui" (gol = "Shaorma"). */
    var PriceLabel: String = "",
    /** Nefolosite din v1.2 (sortarea după rating a fost scoasă). Coloanele rămân în baza locală. */
    var Rating: Double = 0.0,
    /** Câte recenzii are nota (0 = necunoscut). */
    var RatingCount: Int = 0,
    /** De unde e nota: "Google", "Wolt", "Glovo", "Bolt Food". */
    var RatingSource: String = "",
    /** Platforme de livrare: cheie = wolt / glovo / bolt / tazz, valoare = link-ul localului pe platformă. */
    var Delivery: Map<String, String> = emptyMap(),
    /**
     * Program pe zile (opțional): chei mon..sun, valori ca "10:00 - 22:00" sau "închis".
     * Dacă lipsește, se folosește câmpul Hours (același program în fiecare zi).
     */
    var Schedule: Map<String, String> = emptyMap(),
    /** v1.2: orașul din Firebase "StoresByCity/<CityKey>" din care a venit localul (gol = nodul vechi "Stores"). */
    var CityKey: String = ""
) : Serializable {

    @Ignore
    var distanceToUser: Float = -1f

    fun getUniqueId(): String = if (firebaseKey.isNotEmpty()) firebaseKey else "${CategoryIds.firstOrNull()}_${Id}"

    fun isValid(): Boolean {
        return Title.isNotBlank() &&
                Latitude != 0.0 &&
                Longitude != 0.0 &&
                CategoryIds.isNotEmpty() &&
                Address.isNotBlank()
    }


    @Ignore
    private var _cachedHasTag: MutableMap<String, Boolean>? = null

    fun hasTag(tagName: String): Boolean {
        if (_cachedHasTag == null) {
            _cachedHasTag = mutableMapOf()
        }

        return _cachedHasTag!!.getOrPut(tagName) {
            Tags.any { it.equals(tagName, ignoreCase = true) }
        }
    }

    fun getCleanPhoneNumber(): String {
        return Call.trim()
            .replace("-", "")
            .replace(" ", "")
    }

    fun hasValidPhoneNumber(): Boolean {
        val clean = getCleanPhoneNumber()
        return clean.matches(Regex("^[0-9+]{7,}$"))
    }

    fun hasAnyTag(tagNames: List<String>): Boolean {
        return Tags.any { tag ->
            tagNames.any { it.equals(tag, ignoreCase = true) }
        }
    }


    fun clearTagCache() {
        _cachedHasTag = null
    }
}