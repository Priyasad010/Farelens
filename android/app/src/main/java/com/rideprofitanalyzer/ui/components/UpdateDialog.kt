package com.rideprofitanalyzer.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.domain.UpdateAction
import com.rideprofitanalyzer.domain.UpdatePolicy

/**
 * "Update available" prompt. REQUIRED cannot be dismissed (no Later button, back and
 * outside taps do nothing). The download link only opens when it is an https URL.
 */
@Composable
fun UpdateDialog(
    action: UpdateAction,
    policy: UpdatePolicy,
    onLater: () -> Unit,
) {
    if (action == UpdateAction.NONE) return
    val context = LocalContext.current
    val required = action == UpdateAction.REQUIRED
    val canDownload = policy.downloadUrl.startsWith("https://")

    AlertDialog(
        onDismissRequest = { if (!required) onLater() },
        title = {
            Text(stringResource(if (required) R.string.update_required_title else R.string.update_available_title))
        },
        text = {
            Text(
                stringResource(
                    if (required) R.string.update_required_text else R.string.update_available_text,
                    policy.latestVersionName.ifBlank { policy.latestVersionCode.toString() },
                ),
            )
        },
        confirmButton = {
            if (canDownload) {
                TextButton(onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(policy.downloadUrl)))
                    } catch (_: ActivityNotFoundException) {
                        // No browser installed: nothing to open.
                    }
                }) { Text(stringResource(R.string.update_download)) }
            }
        },
        dismissButton = {
            if (!required) TextButton(onClick = onLater) { Text(stringResource(R.string.update_later)) }
        },
    )
}
