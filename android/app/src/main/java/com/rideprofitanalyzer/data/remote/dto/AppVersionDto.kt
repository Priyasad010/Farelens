package com.rideprofitanalyzer.data.remote.dto

import com.google.gson.annotations.SerializedName

/** GET /api/app-version. In this package so R8 keeps the field names (see proguard-rules.pro). */
data class AppVersionDto(
    @SerializedName("minVersionCode") val minVersionCode: Int?,
    @SerializedName("latestVersionCode") val latestVersionCode: Int?,
    @SerializedName("latestVersionName") val latestVersionName: String?,
    @SerializedName("downloadUrl") val downloadUrl: String?,
)
