package com.rideprofitanalyzer.data.remote.dto

import com.google.gson.annotations.SerializedName

/*
 * Wire formats for the Pro plan (backend/src/lib/plan.ts, routes/billing.ts).
 * In this package so proguard-rules.pro keeps the field names under R8; the
 * billing response is also cached as JSON, so Gson must see the same names
 * when it reads it back.
 */

/** The server's verdict on the driver's plan. Also returned by POST /api/auth/token. */
data class PlanStatusDto(
    /** "PRO" or "FREE". */
    @SerializedName("plan") val plan: String?,
    /** "PAID", "TRIAL", "ADMIN" or "NONE". */
    @SerializedName("source") val source: String?,
    /** ISO-8601 instant when Pro ends, or null. */
    @SerializedName("proUntil") val proUntil: String?,
    @SerializedName("daysLeft") val daysLeft: Int?,
)

data class PlanOptionDto(
    @SerializedName("plan") val plan: String?,
    @SerializedName("priceLkr") val priceLkr: Int?,
    @SerializedName("days") val days: Int?,
)

data class BankDto(
    @SerializedName("bankName") val bankName: String?,
    @SerializedName("branch") val branch: String?,
    @SerializedName("accountName") val accountName: String?,
    @SerializedName("accountNumber") val accountNumber: String?,
)

data class PaymentInfoDto(
    @SerializedName("reference") val reference: String?,
    @SerializedName("bank") val bank: BankDto?,
    @SerializedName("whatsappNumber") val whatsappNumber: String?,
)

/** GET /api/billing response. */
data class BillingResponse(
    @SerializedName("status") val status: PlanStatusDto?,
    @SerializedName("plans") val plans: List<PlanOptionDto>?,
    @SerializedName("payment") val payment: PaymentInfoDto?,
)
