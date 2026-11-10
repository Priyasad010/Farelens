package com.rideprofitanalyzer.domain

/** The two plans the backend sells. Values match the backend's BillingPlan enum. */
enum class BillingPlan {
    MONTHLY,
    YEARLY,
    ;

    companion object {
        fun fromWire(value: String?): BillingPlan? = entries.firstOrNull { it.name == value }
    }
}

data class PlanPrice(
    val plan: BillingPlan,
    val priceLkr: Int,
    val days: Int,
)

data class BankDetails(
    val bankName: String,
    val branch: String,
    val accountName: String,
    val accountNumber: String,
) {
    /** False until the admin has filled in the bank details on the server. */
    val isComplete: Boolean get() = accountNumber.isNotBlank()
}

/** What the Upgrade screen needs to explain how to pay. Shown offline from the last fetch. */
data class BillingInfo(
    val plans: List<PlanPrice>,
    /** The driver's reference code ("RP-XXXXXX"), written in the transfer remarks. */
    val reference: String,
    val bank: BankDetails,
    /** Where the receipt is sent: international format without "+", or blank. */
    val whatsappNumber: String,
) {
    fun priceOf(plan: BillingPlan): PlanPrice? = plans.firstOrNull { it.plan == plan }

    /** Rupees saved per year by paying yearly instead of 12 months, or null if there is no saving. */
    val yearlySavingLkr: Int?
        get() {
            val monthly = priceOf(BillingPlan.MONTHLY)?.priceLkr ?: return null
            val yearly = priceOf(BillingPlan.YEARLY)?.priceLkr ?: return null
            return (monthly * MONTHS_PER_YEAR - yearly).takeIf { it > 0 }
        }

    private companion object {
        const val MONTHS_PER_YEAR = 12
    }
}
