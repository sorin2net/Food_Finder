package com.denis.shaormafinder.repository

import androidx.lifecycle.LiveData
import com.denis.shaormafinder.data.CacheMetadataDao
import com.denis.shaormafinder.data.StoreDao
import com.denis.shaormafinder.domain.CacheMetadata
import com.denis.shaormafinder.domain.StoreModel
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class StoreRepository(
    private val storeDao: StoreDao,
    private val cacheMetadataDao: CacheMetadataDao
) {
    private val firebaseDatabase = FirebaseDatabase.getInstance()

    private var lastRefreshTime = 0L
    private val MIN_REFRESH_INTERVAL = 300_000L // 5 minute

    val allStores: LiveData<List<StoreModel>> = storeDao.getAllStores()

    companion object {
        private const val CACHE_KEY_STORES = "stores"
        private const val CACHE_VALIDITY_HOURS = 6L
    }


    private suspend fun isCacheValid(): Boolean {
        return try {
            val metadata = cacheMetadataDao.getMetadata(CACHE_KEY_STORES)
            if (metadata == null) return false

            val now = System.currentTimeMillis()
            val isValid = now < metadata.expiresAt

            if (isValid) {
                val remainingMinutes = (metadata.expiresAt - now) / 60000
            } else {
            }
            isValid
        } catch (e: Exception) {
            false
        }
    }


    /**
     * Descarcă localurile din Firebase doar dacă cache-ul local e mai vechi de 6 ore (sau lipsește).
     * Întoarce true dacă s-au descărcat date noi.
     */
    suspend fun refreshStores(): Boolean = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        // Protecție la apeluri repetate (ex: utilizatorul intră/iese des din aplicație).
        if (now - lastRefreshTime < MIN_REFRESH_INTERVAL) return@withContext false

        try {
            if (isCacheValid()) return@withContext false
            lastRefreshTime = now

            val snapshot = withTimeoutOrNull(15000L) {
                firebaseDatabase.getReference("Stores").get().await()
            }
            if (snapshot == null || !snapshot.exists()) return@withContext false

            val freshStores = snapshot.children.mapNotNull { child ->
                parseStoreFromSnapshot(child)?.takeIf { it.isValid() }?.apply {
                    firebaseKey = child.key ?: "${CategoryIds.firstOrNull()}_${Id}"
                }
            }
            if (freshStores.isEmpty()) return@withContext false

            storeDao.replaceAll(freshStores)
            cacheMetadataDao.saveMetadata(
                CacheMetadata(
                    key = CACHE_KEY_STORES,
                    timestamp = now,
                    expiresAt = now + CACHE_VALIDITY_HOURS * 3_600_000L,
                    itemCount = freshStores.size
                )
            )
            true
        } catch (e: Exception) {
            lastRefreshTime = 0L
            com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
            false
        }
    }


    private fun parseStoreFromSnapshot(snapshot: DataSnapshot): StoreModel? =
        StoreParser.parse(snapshot.value as? Map<*, *>)

    suspend fun hasCachedData(): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                storeDao.getStoreCount() > 0
            } catch (e: Exception) {
                false
            }
        }
    }

    suspend fun clearCache() {
        withContext(Dispatchers.IO) {
            try {
                storeDao.deleteAll()
                cacheMetadataDao.deleteMetadata(CACHE_KEY_STORES)
            } catch (e: Exception) {
                //fail fara log
            }
        }
    }
}

/** Transformă un local din Firebase (Map) în StoreModel. Separat, ca să poată fi testat fără Firebase. */
object StoreParser {
    fun parse(map: Map<*, *>?): StoreModel? {
        if (map == null) return null
        return try {

            val categoryIds = convertToList(map["CategoryIds"] ?: map["CategoryId"])
            val subCategoryIds = convertToList(map["SubCategoryIds"] ?: map["SubCategoryId"])
            val tags = convertToList(map["Tags"])

            val latitude = (map["Latitude"] as? Number)?.toDouble() ?: 0.0
            val longitude = (map["Longitude"] as? Number)?.toDouble() ?: 0.0

            if (latitude == 0.0 || longitude == 0.0) {
                return null
            }

            StoreModel(
                Id = (map["Id"] as? Number)?.toInt() ?: 0,
                CategoryIds = categoryIds,
                SubCategoryIds = subCategoryIds,
                Title = map["Title"] as? String ?: "",
                Address = map["Address"] as? String ?: "",
                ShortAddress = map["ShortAddress"] as? String ?: "",
                Activity = map["Activity"] as? String ?: "",
                Call = map["Call"] as? String ?: "",
                Hours = map["Hours"] as? String ?: "",
                Latitude = latitude,
                Longitude = longitude,
                ImagePath = map["ImagePath"] as? String ?: "",
                IsPopular = map["IsPopular"] as? Boolean ?: false,
                Tags = tags,
                City = (map["City"] as? String)?.trim().orEmpty(),
                Website = (map["Website"] as? String)?.trim().orEmpty(),
                AvgPrice = (map["AvgPrice"] as? Number)?.toInt() ?: 0,
                PriceLabel = (map["PriceLabel"] as? String)?.trim().orEmpty(),
                Rating = ((map["Rating"] as? Number)?.toDouble() ?: 0.0).takeIf { it in 1.0..5.0 } ?: 0.0,
                RatingCount = (map["RatingCount"] as? Number)?.toInt() ?: 0,
                RatingSource = (map["RatingSource"] as? String)?.trim().orEmpty(),
                Delivery = stringMap(map["Delivery"]).mapKeys { it.key.lowercase() }
                    .filterValues { it.startsWith("http") },
                Schedule = stringMap(map["Schedule"]).mapKeys { it.key.lowercase() }
            )
        } catch (e: Exception) {
            //fail fara logcat
            null
        }
    }


    private fun stringMap(data: Any?): Map<String, String> =
        (data as? Map<*, *>)
            ?.mapNotNull { (k, v) -> if (k is String && v is String && v.isNotBlank()) k to v.trim() else null }
            ?.toMap()
            .orEmpty()

    private fun convertToList(data: Any?): List<String> {
        return when (data) {
            is List<*> -> data.mapNotNull { it?.toString() }
            is Long, is Int, is String -> listOf(data.toString())
            else -> emptyList()
        }
    }
}
