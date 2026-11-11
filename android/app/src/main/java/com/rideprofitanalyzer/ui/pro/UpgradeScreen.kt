package com.rideprofitanalyzer.ui.pro

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.domain.BillingInfo
import com.rideprofitanalyzer.domain.BillingPlan
import com.rideprofitanalyzer.domain.ProPhase
import com.rideprofitanalyzer.domain.ProStatus
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

/**
 * Upgrade to Pro: the plan status, what Pro gives, the two prices, and how
 * to pay by bank transfer (account details, the driver's reference code, a
 * button that opens WhatsApp for sending the receipt).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpgradeScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ProViewModel = viewModel(factory = ProViewModel.Factory),
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val billing by viewModel.billingInfo.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { resId -> snackbarHostState.showSnackbar(context.getString(resId)) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text(stringResource(R.string.upgrade_title), style = MaterialTheme.typography.titleLarge) },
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                StatusCard(
                    status = status,
                    isRefreshing = isRefreshing,
                    onRefresh = { viewModel.refresh() },
                    onOpenSettings = onOpenSettings,
                )
            }
            item { WhatProGivesCard() }
            // Payment steps only make sense for someone with an account.
            if (status?.hasApiKey == true) {
                item { PaymentCard(billing = billing) }
            }
        }
    }
}

// -------------------------------------------------------------------------
// Status
// -------------------------------------------------------------------------

@Composable
private fun StatusCard(
    status: ProStatus?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val now = remember(status) { System.currentTimeMillis() }
    val phase = status?.phase(now)

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.upgrade_status_title), style = MaterialTheme.typography.titleMedium)
        }
        Text(planSummaryText(status, now), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (phase == ProPhase.NO_ACCOUNT) {
                Button(onClick = onOpenSettings) { Text(stringResource(R.string.upgrade_open_settings)) }
            } else {
                OutlinedButton(onClick = onRefresh, enabled = !isRefreshing) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    }
                    Text(
                        text = stringResource(if (isRefreshing) R.string.upgrade_refreshing else R.string.upgrade_refresh),
                        modifier = Modifier.padding(start = if (isRefreshing) 8.dp else 0.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WhatProGivesCard() {
    SectionCard {
        Text(stringResource(R.string.upgrade_what_title), style = MaterialTheme.typography.titleMedium)
        listOf(
            R.string.upgrade_feature_exact,
            R.string.upgrade_feature_per_hour,
            R.string.upgrade_feature_voice,
            R.string.upgrade_feature_vehicles,
            R.string.upgrade_feature_summaries,
            R.string.upgrade_feature_best_times,
            R.string.upgrade_feature_goal,
            R.string.upgrade_feature_history,
            R.string.upgrade_feature_sync,
        ).forEach { feature ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(stringResource(feature), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

// -------------------------------------------------------------------------
// Payment
// -------------------------------------------------------------------------

@Composable
private fun PaymentCard(billing: BillingInfo?) {
    var selected by rememberSaveable { mutableStateOf(BillingPlan.YEARLY) }

    SectionCard {
        Text(stringResource(R.string.upgrade_plans_title), style = MaterialTheme.typography.titleMedium)

        if (billing == null || billing.plans.isEmpty()) {
            Text(
                stringResource(R.string.upgrade_payment_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }

        billing.plans.forEach { price ->
            PlanOption(
                title = stringResource(if (price.plan == BillingPlan.MONTHLY) R.string.upgrade_plan_monthly else R.string.upgrade_plan_yearly),
                price = formatLkr(price.priceLkr),
                detail = if (price.plan == BillingPlan.YEARLY) {
                    billing.yearlySavingLkr?.let { stringResource(R.string.upgrade_plan_yearly_save, formatLkr(it)) }
                        ?: stringResource(R.string.upgrade_plan_days, price.days)
                } else {
                    stringResource(R.string.upgrade_plan_days, price.days)
                },
                selected = selected == price.plan,
                onClick = { selected = price.plan },
            )
        }

        Text(stringResource(R.string.upgrade_pay_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        Text(stringResource(R.string.upgrade_pay_step1), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.upgrade_pay_step2), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.upgrade_pay_step3), style = MaterialTheme.typography.bodyMedium)

        if (billing.bank.isComplete) {
            CopyRow(stringResource(R.string.upgrade_bank_name), billing.bank.bankName)
            CopyRow(stringResource(R.string.upgrade_bank_branch), billing.bank.branch)
            CopyRow(stringResource(R.string.upgrade_bank_account_name), billing.bank.accountName)
            CopyRow(stringResource(R.string.upgrade_bank_account_number), billing.bank.accountNumber)
        } else {
            Text(
                stringResource(R.string.upgrade_payment_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        CopyRow(stringResource(R.string.upgrade_reference), billing.reference, emphasize = true)

        val price = billing.priceOf(selected)
        val planName = stringResource(if (selected == BillingPlan.MONTHLY) R.string.upgrade_plan_monthly else R.string.upgrade_plan_yearly)
        val message = stringResource(
            R.string.upgrade_whatsapp_message,
            price?.let { formatLkr(it.priceLkr) } ?: "",
            planName,
            billing.reference,
        )
        WhatsAppButton(number = billing.whatsappNumber, message = message)
    }
}

@Composable
private fun PlanOption(title: String, price: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(
                BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
                RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Text(price, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

/** One labelled value with a Copy button, for transferring money from a banking app. */
@Composable
private fun CopyRow(label: String, value: String, emphasize: Boolean = false) {
    if (value.isBlank()) return
    val clipboard = LocalClipboardManager.current
    var copied by remember(value) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Normal,
                fontFamily = if (emphasize) FontFamily.Monospace else null,
                color = if (emphasize) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
        IconButton(
            onClick = {
                clipboard.setText(AnnotatedString(value))
                copied = true
            },
        ) {
            Icon(
                if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = stringResource(if (copied) R.string.upgrade_copied else R.string.upgrade_copy),
            )
        }
    }
}

/** Opens WhatsApp with the receipt message ready. Disabled until the admin sets a WhatsApp number. */
@Composable
private fun WhatsAppButton(number: String, message: String) {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    val digits = number.filter { it.isDigit() }

    Button(
        onClick = {
            val uri = Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}")
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                failed = false
            } catch (e: ActivityNotFoundException) {
                failed = true
            }
        },
        enabled = digits.isNotEmpty(),
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.upgrade_send_receipt)) }

    if (digits.isEmpty()) {
        Text(
            stringResource(R.string.upgrade_no_whatsapp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (failed) {
        Text(
            stringResource(R.string.upgrade_whatsapp_missing_app),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

// -------------------------------------------------------------------------
// Helpers
// -------------------------------------------------------------------------

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            content()
        }
    }
}

/** "Rs. 2,500": whole rupees with thousands separators, in the same digits on every phone language. */
private fun formatLkr(value: Int): String = "Rs. " + NumberFormat.getIntegerInstance(Locale.US).format(value)
