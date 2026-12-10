package com.denis.shaormafinder.domain

/**
 * Ce localuri intră în "Roata indecisului":
 * 1. doar cele deschise acum (programul necunoscut contează ca deschis);
 * 2. dacă știm locația: cele sub 10 km, sau — dacă sunt prea puține — cele mai apropiate 20.
 * Așa, după extinderea la nivel național, roata nu recomandă o shaormerie din alt oraș.
 * Dacă utilizatorul a ales alt oraș decât cel în care se află (useDistance = false),
 * distanța nu contează: alegem din tot orașul ales.
 */
object WheelCandidates {
    const val MAX_DISTANCE_METERS = 10_000f
    const val FALLBACK_NEAREST = 20
    private const val MIN_NEARBY = 3

    fun pick(
        stores: List<StoreModel>,
        isOpen: (StoreModel) -> Boolean = { OpeningHours.statusFor(it) != OpeningHours.Status.CLOSED },
        useDistance: Boolean = true
    ): List<StoreModel> {
        val pool = stores.filter(isOpen).ifEmpty { stores }
        if (!useDistance) return pool
        val located = pool.filter { it.distanceToUser >= 0 }
        if (located.isEmpty()) return pool
        val nearby = located.filter { it.distanceToUser <= MAX_DISTANCE_METERS }
        return if (nearby.size >= MIN_NEARBY) nearby
        else located.sortedBy { it.distanceToUser }.take(FALLBACK_NEAREST)
    }
}
