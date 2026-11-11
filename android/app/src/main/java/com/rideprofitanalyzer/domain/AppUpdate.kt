package com.rideprofitanalyzer.domain

/** What the app should tell the driver about updating. */
enum class UpdateAction {
    /** Up to date, or the server could not be asked. Show nothing. */
    NONE,

    /** A newer version exists; the driver may dismiss the prompt. */
    OPTIONAL,

    /** This version is too old to work with the server; the driver must update. */
    REQUIRED,
}

/** The server's update policy (GET /api/app-version). */
data class UpdatePolicy(
    val minVersionCode: Int,
    val latestVersionCode: Int,
    val latestVersionName: String,
    val downloadUrl: String,
)

object AppUpdate {
    /**
     * Compares the installed versionCode with the server's policy.
     * A required update wins over an optional one.
     */
    fun decide(installedVersionCode: Int, policy: UpdatePolicy?): UpdateAction = when {
        policy == null -> UpdateAction.NONE
        installedVersionCode < policy.minVersionCode -> UpdateAction.REQUIRED
        installedVersionCode < policy.latestVersionCode -> UpdateAction.OPTIONAL
        else -> UpdateAction.NONE
    }
}
