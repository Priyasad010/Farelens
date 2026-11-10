package com.rideprofitanalyzer.ui.pro

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.domain.ProPhase
import com.rideprofitanalyzer.domain.ProStatus

/** What the banner says, already translated. */
private data class BannerText(val title: String, val text: String, val urgent: Boolean)

/**
 * Home-screen banner about the plan: trial days left, trial ended, renew soon,
 * or how to start the trial. Draws nothing for a healthy paid plan and for
 * admins. Tapping opens the Upgrade screen.
 */
@Composable
fun ProBanner(status: ProStatus, onClick: () -> Unit) {
    val now = remember(status) { System.currentTimeMillis() }
    val phase = status.phase(now)
    val days = status.daysLeft(now)

    val banner: BannerText = when (phase) {
        ProPhase.NO_ACCOUNT -> BannerText(
            stringResource(R.string.pro_banner_no_account_title),
            stringResource(R.string.pro_banner_no_account_text),
            urgent = false,
        )
        ProPhase.NOT_CHECKED -> BannerText(
            stringResource(R.string.pro_banner_not_checked_title),
            stringResource(R.string.pro_banner_not_checked_text),
            urgent = false,
        )
        ProPhase.TRIAL -> BannerText(
            stringResource(R.string.pro_banner_trial_title, days ?: 0),
            stringResource(R.string.pro_banner_trial_text),
            urgent = (days ?: 0) <= URGENT_DAYS_TRIAL,
        )
        ProPhase.EXPIRED -> BannerText(
            stringResource(R.string.pro_banner_expired_title),
            stringResource(R.string.pro_banner_expired_text),
            urgent = true,
        )
        // A healthy paid plan only needs a nudge in the last week.
        ProPhase.PAID -> if ((days ?: Int.MAX_VALUE) <= RENEW_REMINDER_DAYS) {
            BannerText(
                stringResource(R.string.pro_banner_renew_title, days ?: 0),
                stringResource(R.string.pro_banner_renew_text),
                urgent = true,
            )
        } else {
            return
        }
        ProPhase.ADMIN -> return
    }

    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (banner.urgent) colors.errorContainer else colors.primaryContainer,
            contentColor = if (banner.urgent) colors.onErrorContainer else colors.onPrimaryContainer,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(24.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(banner.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(banner.text, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
        }
    }
}

/** A trial this close to its end is shown in the warning colour. */
private const val URGENT_DAYS_TRIAL = 3

/** Paid plans get a "renew" banner in their last week. */
private const val RENEW_REMINDER_DAYS = 7
