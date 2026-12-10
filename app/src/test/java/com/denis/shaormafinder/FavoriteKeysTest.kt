package com.denis.shaormafinder

import com.denis.shaormafinder.domain.FavoriteKeys
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteKeysTest {

    @Test
    fun movedStoreKeepsItsFavorite() {
        val favs = setOf("bucuresti_3amici_chiajna_tineretului", "iasi_mesopotamia_moldova_mall")
        val keys = listOf("ilfov_3amici_chiajna_tineretului", "iasi_mesopotamia_moldova_mall")
        assertEquals(mapOf("bucuresti_3amici_chiajna_tineretului" to "ilfov_3amici_chiajna_tineretului"), FavoriteKeys.movedKeys(favs, keys))
    }

    @Test
    fun oldIasiKeysAndRemovedStoresAreLeftAlone() {
        // "store_42" nu are oraș în cheie; un local scos nu are pereche.
        val favs = setOf("store_42", "bucuresti_local_inchis_strada")
        val keys = listOf("cluj-napoca_store_42_x", "ilfov_alt_local_strada")
        assertEquals(emptyMap<String, String>(), FavoriteKeys.movedKeys(favs, keys))
    }

    @Test
    fun ambiguousMatchIsNotGuessed() {
        val favs = setOf("bucuresti_kebab_centru")
        val keys = listOf("ilfov_kebab_centru", "galati_kebab_centru")
        assertEquals(emptyMap<String, String>(), FavoriteKeys.movedKeys(favs, keys))
    }
}
