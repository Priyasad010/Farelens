package com.rideprofitanalyzer.data.model

/**
 * Fuels sold by Ceypetco (CPC). Stored in Room by [name]: never rename an
 * entry without a migration. Names also match the backend API's price keys.
 *
 * @property defaultPriceLkr price per litre in the Ceypetco revision effective
 *   1 Nov 2026: only used until the first automatic update arrives.
 */
enum class FuelType(val defaultPriceLkr: Double) {
    PETROL_92(424.0),
    PETROL_95(490.0),
    AUTO_DIESEL(397.0),
    SUPER_DIESEL(543.0),
}

/**
 * Current fuel prices (LKR per litre) and the date they took effect (ISO yyyy-MM-dd).
 *
 * @property source where they came from: [SOURCE_DEFAULT] (built into the
 *   app), [SOURCE_AUTO] (Ceypetco, via our backend or directly) or
 *   [SOURCE_MANUAL] (typed in by the driver).
 */
data class FuelPrices(
    val pricesLkrPerLitre: Map<FuelType, Double>,
    val effectiveFrom: String,
    val source: String = SOURCE_DEFAULT,
) {
    fun priceOf(type: FuelType): Double = pricesLkrPerLitre[type] ?: type.defaultPriceLkr

    /** Same prices and date, ignoring [source]. */
    fun samePricesAs(other: FuelPrices): Boolean =
        effectiveFrom == other.effectiveFrom && FuelType.entries.all { priceOf(it) == other.priceOf(it) }

    companion object {
        const val SOURCE_DEFAULT = "default"
        const val SOURCE_AUTO = "auto"
        const val SOURCE_MANUAL = "manual"

        /** Ceypetco revision effective from midnight 1 November 2026. */
        const val DEFAULT_EFFECTIVE_FROM = "2026-11-01"

        val DEFAULT = FuelPrices(
            pricesLkrPerLitre = FuelType.entries.associateWith { it.defaultPriceLkr },
            effectiveFrom = DEFAULT_EFFECTIVE_FROM,
        )
    }
}
