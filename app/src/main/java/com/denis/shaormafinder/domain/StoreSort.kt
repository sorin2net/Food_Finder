package com.denis.shaormafinder.domain

/** Opțiunile din "Sortează după". Localurile fără preț ajung la final. */
enum class StoreSort(val label: String) {
    DISTANCE("Distanță"),
    PRICE("Preț");

    fun sort(stores: List<StoreModel>): List<StoreModel> {
        val byDistance = compareBy<StoreModel> { if (it.distanceToUser < 0) Float.MAX_VALUE else it.distanceToUser }
        return when (this) {
            DISTANCE -> stores.sortedWith(byDistance)
            PRICE -> stores.sortedWith(
                compareBy<StoreModel> { if (it.AvgPrice > 0) it.AvgPrice else Int.MAX_VALUE }.then(byDistance)
            )
        }
    }

    companion object {
        fun fromName(name: String?): StoreSort = entries.firstOrNull { it.name == name } ?: DISTANCE
    }
}

/** "Shaorma de pui: 38 lei" sau "Shaorma: 38 lei". */
fun StoreModel.priceText(): String = "${PriceLabel.ifBlank { "Shaorma" }}: $AvgPrice lei"
