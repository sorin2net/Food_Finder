package com.denis.shaormafinder.domain

/**
 * Favoritele sunt salvate după cheia localului din Firebase (ex: "bucuresti_3amici_chiajna_tineretului").
 * Când un local e mutat în alt oraș, cheia își schimbă doar prefixul ("ilfov_3amici_chiajna_tineretului").
 * Aici găsim aceste mutări, ca favoritele să nu se piardă.
 */
object FavoriteKeys {

    /** Partea de după oraș: "bucuresti_3amici_chiajna" -> "3amici_chiajna". Null pentru chei vechi ca "store_42". */
    private fun rest(key: String): String? {
        val r = key.substringAfter('_', "")
        return r.takeIf { it.contains('_') }
    }

    /**
     * Favoritele care nu mai există, dar au exact o pereche cu altă cheie de oraș și aceeași restul cheii.
     * Întoarce vechea cheie -> cheia nouă.
     */
    fun movedKeys(favorites: Set<String>, storeKeys: Collection<String>): Map<String, String> {
        val existing = storeKeys.toHashSet()
        val byRest = storeKeys.groupBy { rest(it) }
        val result = mutableMapOf<String, String>()
        for (fav in favorites) {
            if (fav in existing) continue
            val r = rest(fav) ?: continue
            val match = byRest[r]?.singleOrNull() ?: continue
            if (match != fav && match !in favorites) result[fav] = match
        }
        return result
    }
}
