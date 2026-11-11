package com.rideprofitanalyzer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AppUpdateTest {
    private fun policy(min: Int, latest: Int) = UpdatePolicy(min, latest, "x", "https://example.com/a.apk")

    @Test fun `no policy means no prompt`() = assertEquals(UpdateAction.NONE, AppUpdate.decide(1, null))
    @Test fun `up to date`() = assertEquals(UpdateAction.NONE, AppUpdate.decide(3, policy(1, 3)))
    @Test fun `newer than latest is fine`() = assertEquals(UpdateAction.NONE, AppUpdate.decide(5, policy(1, 3)))
    @Test fun `behind latest is optional`() = assertEquals(UpdateAction.OPTIONAL, AppUpdate.decide(2, policy(1, 3)))
    @Test fun `exactly at minimum is optional not required`() =
        assertEquals(UpdateAction.OPTIONAL, AppUpdate.decide(2, policy(2, 3)))
    @Test fun `below minimum is required`() = assertEquals(UpdateAction.REQUIRED, AppUpdate.decide(1, policy(2, 3)))
    @Test fun `required wins when min equals latest`() =
        assertEquals(UpdateAction.REQUIRED, AppUpdate.decide(1, policy(3, 3)))
}
