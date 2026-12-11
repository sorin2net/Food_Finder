package com.denis.shaormafinder.domain

import android.os.Parcelable
import com.denis.shaormafinder.utils.normalizedForSearch
import kotlinx.parcelize.Parcelize

/**
 * Filtrele din ecranul unei categorii. Aceleași filtre merg mai departe în „Vezi toate”,
 * ca lista completă să arate exact ce ai ales (ex: doar „Deschise acum”).
 */
@Parcelize
data class StoreFilter(
    val categoryId: String,
    val tag: String = "",
    val query: String = "",
    val openNowOnly: Boolean = false
) : Parcelable {

    fun matches(store: StoreModel, statusOf: (StoreModel) -> OpeningHours.Status?): Boolean {
        if (!store.CategoryIds.contains(categoryId) || !store.isValid()) return false
        if (tag.isNotEmpty() && !store.hasTag(tag)) return false
        val q = query.normalizedForSearch()
        if (q.isNotEmpty() &&
            !store.Title.normalizedForSearch().contains(q) &&
            !store.Address.normalizedForSearch().contains(q)
        ) return false
        if (openNowOnly) {
            val status = statusOf(store)
            if (status == null || status == OpeningHours.Status.CLOSED) return false
        }
        return true
    }

    fun apply(
        stores: List<StoreModel>,
        sort: StoreSort,
        statusOf: (StoreModel) -> OpeningHours.Status? = { OpeningHours.statusFor(it) }
    ): List<StoreModel> = sort.sort(stores.filter { matches(it, statusOf) })
}
