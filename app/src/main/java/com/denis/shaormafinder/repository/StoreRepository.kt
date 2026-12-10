package com.denis.shaormafinder.repository

import android.content.SharedPreferences
import androidx.lifecycle.LiveData
import com.denis.shaormafinder.data.CacheMetadataDao
import com.denis.shaormafinder.data.StoreDao
import com.denis.shaormafinder.domain.CacheMetadata
import com.denis.shaormafinder.domain.Cities
import com.denis.shaormafinder.domain.StoreModel
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class StoreRepository(
    private val storeDao: StoreDao,
    private val cacheMetadataDao: CacheMetadataDao,
    private val prefs: SharedPreferences
) {
    private val firebaseDatabase = FirebaseDatabase.getInstance()

    private var lastRefreshTime = 0L
    private val MIN_REFRESH_INTERVAL = 300_000L // 5 minute

    /** Ultima încercare (reușită sau nu) per oraș, ca să nu repetăm cererile la fiecare revenire în aplicație. */
    private val lastCityAttempt = java.util.concurrent.ConcurrentHashMap<String, Long>()

    val allStores: LiveData<List<StoreModel>> = storeDao.getAllStores()

    companion object {
        private const val CACHE_KEY_STORES = "stores"
        private const val CACHE_KEY_CITIES = "cities_index"
        private const val CACHE_PREFIX_CITY = "stores_city_"
        private const val PREF_CITY_INDEX = "city_index"
        private const val CACHE_VALIDITY_HOURS = 12L
        private const val CITY_RETRY_MS = 60_000L
        private const val NODE_CITIES = "Cities"
        private const val NODE_STORES_BY_CITY = "StoresByCity"
    }

    private suspend fun isCacheValid(key: String = CACHE_KEY_STORES): Boolean = try {
        val metadata = cacheMetadataDao.getMetadata(key)
        metadata != null && System.currentTimeMillis() < metadata.expiresAt
    } catch (e: Exception) {
        false
    }

    private suspend fun markFresh(key: String, count: Int) {
        val now = System.currentTimeMillis()
        cacheMetadataDao.saveMetadata(
            CacheMetadata(key = key, timestamp = now, expiresAt = now + CACHE_VALIDITY_HOURS * 3_600_000L, itemCount = count)
        )
    }

    /** Lista de orașe salvată pe telefon (goală până la prima descărcare reușită). */
    fun cachedCityIndex(): List<Cities.CityInfo> = Cities.decodeIndex(prefs.getString(PREF_CITY_INDEX, null))

    /**
     * Lista de orașe ("Cities"), descărcată cel mult o dată la 12 ore (are câteva sute de bytes).
     * Dacă nodul nu există sau nu poate fi citit, rămâne lista salvată; o listă goală
     * înseamnă că aplicația folosește nodul vechi "Stores".
     */
    suspend fun loadCityIndex(): List<Cities.CityInfo> = withContext(Dispatchers.IO) {
        if (isCacheValid(CACHE_KEY_CITIES)) return@withContext cachedCityIndex()
        try {
            val snapshot = withTimeoutOrNull(15000L) { firebaseDatabase.getReference(NODE_CITIES).get().await() }
                ?: return@withContext cachedCityIndex()
            val index = if (snapshot.exists()) Cities.parseIndex(snapshot.value as? Map<*, *>) else emptyList()
            prefs.edit().putString(PREF_CITY_INDEX, Cities.encodeIndex(index)).apply()
            markFresh(CACHE_KEY_CITIES, index.size)
            index
        } catch (e: Exception) {
            // Ex: regula de citire lipsește încă pentru "Cities" -> continuăm cu ce avem.
            cachedCityIndex()
        }
    }

    /**
     * Descarcă doar orașele cerute și doar dacă datele lor au peste 12 ore.
     * La final șterge de pe telefon orașele care nu mai există în listă (și datele din nodul vechi).
     * Întoarce true dacă s-au descărcat date noi.
     */
    suspend fun refreshCities(slugs: List<String>, index: List<Cities.CityInfo>): Boolean = withContext(Dispatchers.IO) {
        var updated = false
        for (slug in slugs.distinct()) {
            if (isCacheValid(CACHE_PREFIX_CITY + slug)) continue
            val now = System.currentTimeMillis()
            if (now - (lastCityAttempt[slug] ?: 0L) < CITY_RETRY_MS) continue
            lastCityAttempt[slug] = now
            try {
                val snapshot = withTimeoutOrNull(15000L) {
                    firebaseDatabase.getReference(NODE_STORES_BY_CITY).child(slug).get().await()
                } ?: continue
                val fresh = parseChildren(snapshot).onEach { it.CityKey = slug }
                // Un oraș gol în Firebase e o stare validă (localurile au fost scoase).
                storeDao.replaceCity(slug, fresh)
                markFresh(CACHE_PREFIX_CITY + slug, fresh.size)
                updated = true
            } catch (e: Exception) {
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
            }
        }
        // Curățăm doar după ce orașele cerute sunt pe telefon, ca să nu rămână ecranul gol la o eroare de rețea.
        val known = index.map { it.slug }
        if (known.isNotEmpty() && slugs.all { isCacheValid(CACHE_PREFIX_CITY + it) }) {
            storeDao.deleteCitiesNotIn(known)
            cacheMetadataDao.deleteMetadata(CACHE_KEY_STORES)
        }
        updated
    }

    /**
     * Varianta veche (v1.1): tot nodul "Stores". Folosită doar cât timp nodul "Cities" lipsește.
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

            val freshStores = parseChildren(snapshot)
            if (freshStores.isEmpty()) return@withContext false

            storeDao.replaceAll(freshStores)
            markFresh(CACHE_KEY_STORES, freshStores.size)
            true
        } catch (e: Exception) {
            lastRefreshTime = 0L
            com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
            false
        }
    }

    private fun parseChildren(snapshot: DataSnapshot): List<StoreModel> =
        snapshot.children.mapNotNull { child ->
            StoreParser.parse(child.value as? Map<*, *>)?.takeIf { it.isValid() }?.apply {
                firebaseKey = child.key ?: "${CategoryIds.firstOrNull()}_${Id}"
            }
        }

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
