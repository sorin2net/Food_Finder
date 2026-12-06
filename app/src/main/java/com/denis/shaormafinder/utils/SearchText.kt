package com.denis.shaormafinder.utils

import java.text.Normalizer

private val diacritics = Regex("""\p{Mn}+""")

/** "Iași Ștefan cel Mare" -> "iasi stefan cel mare", ca utilizatorii să poată căuta fără diacritice. */
fun String.normalizedForSearch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(diacritics, "")
        .replace('ş', 's').replace('ţ', 't') // variante cu sedilă, păstrate de unele tastaturi
        .lowercase()
        .trim()
