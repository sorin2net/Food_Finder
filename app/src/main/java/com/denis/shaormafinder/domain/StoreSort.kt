package com.denis.shaormafinder.domain

/** Opțiunile din "Sortează după". Localurile fără date (preț/notă) ajung la final. */
enum class StoreSort(val label: String) {
    DISTANCE("Distanță"),
    PRICE("Preț"),
    RATING("Rating");

    fun sort(stores: List<StoreModel>): List<StoreModel> {
        val byDistance = compareBy<StoreModel> { if (it.distanceToUser < 0) Float.MAX_VALUE else it.distanceToUser }
        return when (this) {
            DISTANCE -> stores.sortedWith(byDistance)
            PRICE -> stores.sortedWith(
                compareBy<StoreModel> { if (it.AvgPrice > 0) it.AvgPrice else Int.MAX_VALUE }.then(byDistance)
            )
            RATING -> stores.sortedWith(
                compareByDescending<StoreModel> { it.Rating }
                    .thenByDescending { it.RatingCount }
                    .then(byDistance)
            )
        }
    }

    companion object {
        fun fromName(name: String?): StoreSort = entries.firstOrNull { it.name == name } ?: DISTANCE
    }
}

/** "4,7" pentru afișare. */
fun StoreModel.ratingText(): String = String.format(java.util.Locale("ro", "RO"), "%.1f", Rating)

/** "Shaorma de pui: 38 lei" sau "Shaorma: 38 lei". */
fun StoreModel.priceText(): String = "${PriceLabel.ifBlank { "Shaorma" }}: $AvgPrice lei"
