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
}
