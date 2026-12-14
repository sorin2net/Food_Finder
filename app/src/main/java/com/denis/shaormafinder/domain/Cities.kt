package com.denis.shaormafinder.domain

/**
 * Logica de oraș pentru extinderea la nivel național.
 * Orașul unui local vine din câmpul "City" din Firebase; dacă lipsește, îl deducem din adresă
 * ("Strada Moldovei Nr. 18, Iași" -> "Iași").
 */
object Cities {

    /** Modul de filtrare salvat în preferințe. */
    sealed class Selection {
        /** Orașul celui mai apropiat local (după GPS). */
        object NearMe : Selection()
        object All : Selection()
        data class Specific(val name: String) : Selection()
    }

    /** Dacă cel mai apropiat local e mai departe de atât, nu ghicim orașul și arătăm tot. */
    const val NEAR_ME_MAX_DISTANCE_METERS = 50_000f

    fun fromAddress(address: String): String {
        val last = address.split(",").map { it.trim() }.lastOrNull { it.isNotEmpty() } ?: return ""
        // Ultima bucată trebuie să arate a nume de oraș, nu a număr/cod poștal.
        return if (last.any { it.isDigit() }) "" else last
    }

    fun cityOf(store: StoreModel): String = store.City.trim().ifEmpty { fromAddress(store.Address) }

    /** Orașele disponibile, cu numărul de localuri, cele mai mari primele. */
    fun available(stores: List<StoreModel>): List<Pair<String, Int>> =
        stores.groupingBy { cityOf(it) }
            .eachCount()
            .filterKeys { it.isNotEmpty() }
            .toList()
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })

    /** Orașul activ pentru "Lângă mine": orașul celui mai apropiat local, dacă e destul de aproape. */
    fun nearestCity(stores: List<StoreModel>): String? =
        stores.filter { it.distanceToUser >= 0 }
            .minByOrNull { it.distanceToUser }
            ?.takeIf { it.distanceToUser <= NEAR_ME_MAX_DISTANCE_METERS }
            ?.let { cityOf(it) }
            ?.ifEmpty { null }

    /** Orașul efectiv după care filtrăm (null = toate orașele). */
    fun activeCity(selection: Selection, stores: List<StoreModel>): String? = when (selection) {
        Selection.All -> null
        Selection.NearMe -> nearestCity(stores)
        is Selection.Specific -> selection.name
    }

    fun filter(stores: List<StoreModel>, city: String?): List<StoreModel> =
        if (city == null) stores else stores.filter { cityOf(it).equals(city, ignoreCase = true) }

    fun encode(selection: Selection): String = when (selection) {
        Selection.NearMe -> "near_me"
        Selection.All -> "all"
        is Selection.Specific -> "city:" + selection.name
    }

    fun decode(value: String?): Selection = when {
        value == null || value == "near_me" -> Selection.NearMe
        value == "all" -> Selection.All
        value.startsWith("city:") -> Selection.Specific(value.removePrefix("city:"))
        else -> Selection.NearMe
    }

    // ---------- v1.2: localurile se descarcă pe orașe (Firebase: Cities + StoresByCity) ----------

    /** Un oraș din nodul "Cities": cheia (slug) e și numele nodului din "StoresByCity". */
    data class CityInfo(
        val slug: String,
        val name: String,
        val latitude: Double,
        val longitude: Double,
        val count: Int
    )

    /** Distanța în metri între două puncte (formula haversine). */
    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = Math.sin(dLat / 2).let { it * it } +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLng / 2).let { it * it }
        return 2 * r * Math.asin(Math.sqrt(a.coerceIn(0.0, 1.0)))
    }

    /**
     * Un oraș aflat în interiorul unui județ care apare și el ca „oraș” în listă (ex: București în Ilfov).
     * Județul înconjoară orașul, deci centrul lui poate fi mai aproape decât centrul orașului chiar
     * pentru cineva din oraș. Până la [radiusMeters] de centrul orașului, alegem orașul.
     */
    data class Enclave(val countySlug: String, val citySlug: String, val radiusMeters: Double)

    /** București: centrul Ilfovului e la doar 9 km nord de centrul Bucureștiului. */
    val ENCLAVES = listOf(Enclave(countySlug = "ilfov", citySlug = "bucuresti", radiusMeters = 11_000.0))

    /** Orașul cu centrul cel mai apropiat de utilizator, oricât de departe ar fi (cu regula [ENCLAVES]). */
    fun nearestCityInfo(cities: List<CityInfo>, lat: Double, lng: Double): CityInfo? {
        val nearest = cities.minByOrNull { distanceMeters(lat, lng, it.latitude, it.longitude) } ?: return null
        for (e in ENCLAVES) {
            if (nearest.slug != e.countySlug) continue
            val city = cities.firstOrNull { it.slug == e.citySlug } ?: continue
            if (distanceMeters(lat, lng, city.latitude, city.longitude) <= e.radiusMeters) return city
        }
        return nearest
    }

    /** Orașul în care se află utilizatorul: cel mai apropiat, dacă e la cel mult 50 km. */
    fun cityOfUser(cities: List<CityInfo>, lat: Double, lng: Double): CityInfo? =
        nearestCityInfo(cities, lat, lng)
            ?.takeIf { distanceMeters(lat, lng, it.latitude, it.longitude) <= NEAR_ME_MAX_DISTANCE_METERS }

    /**
     * Orașul din profil și din clasamentul „Orașul meu”: orașul în care se află utilizatorul,
     * nu orașul pe care îl răsfoiește (cine e în Iași și se uită la Cluj rămâne în Iași).
     * - Locația e într-un oraș (cel mult 50 km de centru): acel oraș.
     * - Fără locație sau departe de toate orașele: orașul ales explicit din meniu; la „Lângă mine”
     *   departe de orașe, orașul cel mai apropiat (cel afișat); fără locație la „Lângă mine”
     *   sau la „Toate orașele”: null (profilul își păstrează orașul salvat).
     */
    fun profileCity(selection: Selection, cities: List<CityInfo>, userLat: Double?, userLng: Double?): String? {
        val located = userLat != null && userLng != null
        if (located) cityOfUser(cities, userLat!!, userLng!!)?.let { return it.name }
        return when (selection) {
            is Selection.Specific -> selection.name
            Selection.NearMe -> if (located) nearestCityInfo(cities, userLat!!, userLng!!)?.name else null
            Selection.All -> null
        }
    }

    fun findByName(cities: List<CityInfo>, name: String): CityInfo? =
        cities.firstOrNull { it.name.equals(name, ignoreCase = true) }

    /**
     * Ce orașe trebuie descărcate pentru alegerea curentă (cât mai puține, ca să economisim descărcările).
     * null = încă nu știm ("Lângă mine" cu locația permisă, dar fără poziție deocamdată).
     * Listă goală = nu descărcăm nimic până nu alege utilizatorul un oraș.
     * "Lângă mine" departe de toate orașele = cel mai apropiat oraș, nu toate.
     */
    fun slugsToLoad(
        selection: Selection,
        cities: List<CityInfo>,
        userLat: Double?,
        userLng: Double?,
        hasLocationPermission: Boolean
    ): List<String>? {
        val all = cities.map { it.slug }
        return when (selection) {
            Selection.All -> all
            is Selection.Specific -> findByName(cities, selection.name)?.let { listOf(it.slug) } ?: emptyList()
            Selection.NearMe -> when {
                userLat != null && userLng != null ->
                    nearestCityInfo(cities, userLat, userLng)?.let { listOf(it.slug) } ?: emptyList()
                hasLocationPermission -> null
                else -> emptyList()
            }
        }
    }

    /** Lista de orașe salvată pe telefon (o linie pe oraș, câmpuri separate prin tab). */
    fun encodeIndex(cities: List<CityInfo>): String =
        cities.joinToString("\n") { listOf(it.slug, it.name, it.latitude, it.longitude, it.count).joinToString("\t") }

    fun decodeIndex(text: String?): List<CityInfo> =
        text.orEmpty().lines().mapNotNull { line ->
            val p = line.split("\t")
            if (p.size != 5) return@mapNotNull null
            CityInfo(
                slug = p[0],
                name = p[1],
                latitude = p[2].toDoubleOrNull() ?: return@mapNotNull null,
                longitude = p[3].toDoubleOrNull() ?: return@mapNotNull null,
                count = p[4].toIntOrNull() ?: 0
            )
        }

    /** Transformă nodul "Cities" din Firebase (slug -> Map) în listă; orașele fără coordonate sunt ignorate. */
    fun parseIndex(raw: Map<*, *>?): List<CityInfo> =
        raw.orEmpty().mapNotNull { (key, value) ->
            val slug = key as? String ?: return@mapNotNull null
            val m = value as? Map<*, *> ?: return@mapNotNull null
            val lat = (m["Latitude"] as? Number)?.toDouble() ?: return@mapNotNull null
            val lng = (m["Longitude"] as? Number)?.toDouble() ?: return@mapNotNull null
            val name = (m["Name"] as? String)?.trim().orEmpty().ifEmpty { return@mapNotNull null }
            CityInfo(slug, name, lat, lng, (m["Count"] as? Number)?.toInt() ?: 0)
        }.sortedWith(compareByDescending<CityInfo> { it.count }.thenBy { it.name })
}
