package com.rideprofitanalyzer.ui.permissions

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rideprofitanalyzer.BuildConfig
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.utils.PermissionUtils
import java.util.Locale

/**
 * Plain-language explanation of every permission, shown before the driver is sent to
 * Android's Accessibility settings (Google Play's "prominent disclosure"). It says what is
 * read, what is not, and what leaves the phone, and links to the full privacy policy.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text(stringResource(R.string.perm_title), style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(stringResource(R.string.perm_intro), style = MaterialTheme.typography.bodyLarge)
            }
            // The accessibility permission is the sensitive one, so it comes first and in full.
            item {
                PermissionCard(
                    title = stringResource(R.string.perm_accessibility_title),
                    lines = listOf(
                        stringResource(R.string.perm_accessibility_reads),
                        stringResource(R.string.perm_accessibility_not_reads),
                        stringResource(R.string.perm_accessibility_no_actions),
                    ),
                ) {
                    Button(onClick = { PermissionUtils.openAccessibilitySettings(context) }) {
                        Text(stringResource(R.string.perm_open_accessibility))
                    }
                }
            }
            item {
                PermissionCard(
                    title = stringResource(R.string.perm_overlay_title),
                    lines = listOf(stringResource(R.string.perm_overlay_text)),
                ) {
                    OutlinedButton(onClick = { PermissionUtils.openOverlaySettings(context) }) {
                        Text(stringResource(R.string.perm_open_overlay))
                    }
                }
            }
            item {
                PermissionCard(
                    title = stringResource(R.string.perm_notifications_title),
                    lines = listOf(stringResource(R.string.perm_notifications_text)),
                )
            }
            item {
                PermissionCard(
                    title = stringResource(R.string.perm_internet_title),
                    lines = listOf(stringResource(R.string.perm_internet_text)),
                )
            }
            item {
                PermissionCard(
                    title = stringResource(R.string.perm_other_title),
                    lines = listOf(stringResource(R.string.perm_other_text)),
                )
            }
            item {
                OutlinedButton(
                    onClick = { openPrivacyPolicy(context) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.perm_privacy_policy)) }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    lines: List<String>,
    action: (@Composable () -> Unit)? = null,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            action?.invoke()
        }
    }
}

/** The policy lives on the backend host, next to the API: ".../api/" becomes ".../privacy". */
private fun privacyPolicyUrl(): String {
    val language = when (Locale.getDefault().language) {
        "si" -> "si"
        "ta" -> "ta"
        else -> "en"
    }
    return BuildConfig.API_BASE_URL.removeSuffix("api/") + "privacy?lang=$language"
}

private fun openPrivacyPolicy(context: android.content.Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(privacyPolicyUrl())))
    } catch (_: ActivityNotFoundException) {
        // No browser installed: nothing to open.
    }
}
