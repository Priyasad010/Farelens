package com.rideprofitanalyzer.data.remote

import com.rideprofitanalyzer.data.model.FuelPrices
import com.rideprofitanalyzer.data.model.FuelType
import com.rideprofitanalyzer.data.remote.dto.CeypetcoProductDto
import com.rideprofitanalyzer.data.remote.dto.FuelPricesDto
import java.time.LocalDate

/**
 * Turns API responses into [FuelPrices], rejecting anything incomplete or
 * implausible (a bad read must never change a driver's running cost).
 * Pure Kotlin, unit-tested in FuelPriceParserTest.
 */
object FuelPriceParser {

    /** LKR per litre; outside this is a misread, not a price. */
    private val PLAUSIBLE = 50.0..5_000.0

    /**
     * Ceypetco product names -> our fuels. Patterns, because Ceypetco renames
     * products now and then ("Lanka Petrol 95 Octane Euro 4").
     */
    private val CEYPETCO_PATTERNS: Map<FuelType, Regex> = mapOf(
        FuelType.PETROL_92 to Regex("""petrol\s*92""", RegexOption.IGNORE_CASE),
        FuelType.PETROL_95 to Regex("""petrol\s*95""", RegexOption.IGNORE_CASE),
        FuelType.AUTO_DIESEL to Regex("""auto\s*diesel""", RegexOption.IGNORE_CASE),
        FuelType.SUPER_DIESEL to Regex("""super\s*diesel""", RegexOption.IGNORE_CASE),
    )

    /** From our backend's GET /api/fuel-prices. Null if anything is missing or off. */
    fun fromBackend(dto: FuelPricesDto?): FuelPrices? {
        val raw = dto?.prices ?: return null
        val date = dto.effectiveFrom?.takeIf { isIsoDate(it) } ?: return null
        val prices = FuelType.entries.associateWith { type ->
            raw[type.name]?.takeIf { it in PLAUSIBLE } ?: return null
        }
        return FuelPrices(prices, date, FuelPrices.SOURCE_AUTO)
    }

    /** From Ceypetco's feed. Null unless all four fuels are present and plausible. */
    fun fromCeypetco(products: List<CeypetcoProductDto>?): FuelPrices? {
        val active = products.orEmpty().filter { it.status == null || it.status == "active" }
        var latestDate: String? = null
        val prices = FuelType.entries.associateWith { type ->
            val pattern = CEYPETCO_PATTERNS.getValue(type)
            val item = active.firstOrNull { it.product != null && pattern.containsMatchIn(it.product) } ?: return null
            val date = item.effectiveDate?.take(10)?.takeIf { isIsoDate(it) }
            if (date != null && (latestDate == null || date > latestDate!!)) latestDate = date
            item.price?.takeIf { it in PLAUSIBLE } ?: return null
        }
        return FuelPrices(prices, latestDate ?: LocalDate.now().toString(), FuelPrices.SOURCE_AUTO)
    }

    private fun isIsoDate(value: String): Boolean =
        try {
            LocalDate.parse(value)
            true
        } catch (e: Exception) {
            false
        }
}
