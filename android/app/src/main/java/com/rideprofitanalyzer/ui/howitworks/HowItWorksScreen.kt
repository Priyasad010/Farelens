package com.rideprofitanalyzer.ui.howitworks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.app
import com.rideprofitanalyzer.data.model.FuelPrices
import com.rideprofitanalyzer.data.model.VehicleProfile
import com.rideprofitanalyzer.domain.CommissionRates
import com.rideprofitanalyzer.domain.ProfitabilityLevel
import com.rideprofitanalyzer.domain.RideBreakdown
import com.rideprofitanalyzer.domain.model.RidePlatform
import com.rideprofitanalyzer.ui.components.LevelPill
import com.rideprofitanalyzer.ui.components.StatusDot
import com.rideprofitanalyzer.ui.components.labelRes
import com.rideprofitanalyzer.ui.theme.color
import com.rideprofitanalyzer.ui.theme.onColor
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * "How it is calculated" (Free and Pro): the profit of one ride worked out step by step. Each step shows
 * its name, the formula in words and the same formula with the numbers filled in. The driver can change the
 * fare and distances to try any ride. The numbers come from [RideBreakdown], which uses the same function
 * as the overlay card, so this screen always agrees with what the card shows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HowItWorksScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val profile by context.app.vehicleRepository.activeProfile.collectAsStateWithLifecycle()
    val fuelPrices by context.app.appSettings.fuelPrices.collectAsStateWithLifecycle(initialValue = FuelPrices.DEFAULT)

    var platform by rememberSaveable { mutableStateOf(RidePlatform.PICKME) }
    var fareText by rememberSaveable { mutableStateOf("600") }
    var tripText by rememberSaveable { mutableStateOf("5") }
    var pickupText by rememberSaveable { mutableStateOf("2") }

    val currentProfile = profile
    val breakdown = remember(currentProfile, platform, fareText, tripText, pickupText) {
        currentProfile?.let {
            RideBreakdown.of(
                fare = fareText.toNumber() ?: Double.NaN,
                tripKm = tripText.toNumber() ?: Double.NaN,
                // A blank pickup box means no pickup drive.
                pickupKm = if (pickupText.isBlank()) 0.0 else pickupText.toNumber() ?: Double.NaN,
                profile = it,
                platform = platform,
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text(stringResource(R.string.how_title), style = MaterialTheme.typography.titleLarge) },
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
                Text(
                    stringResource(R.string.how_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                Text(
                    text = if (currentProfile != null) {
                        stringResource(R.string.how_vehicle, currentProfile.displayName)
                    } else {
                        stringResource(R.string.how_no_vehicle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (currentProfile == null) return@LazyColumn

            item {
                Panel {
                    Text(
                        stringResource(R.string.how_try_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RidePlatform.entries.forEach { option ->
                            FilterChip(
                                selected = option == platform,
                                onClick = { platform = option },
                                label = { Text(option.displayName()) },
                            )
                        }
                    }
                    NumberField(fareText, { fareText = it }, stringResource(R.string.how_field_fare))
                    NumberField(tripText, { tripText = it }, stringResource(R.string.how_field_trip))
                    NumberField(pickupText, { pickupText = it }, stringResource(R.string.how_field_pickup))
                }
            }

            if (breakdown == null) {
                item {
                    Text(
                        stringResource(R.string.how_invalid),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                steps(breakdown, currentProfile, fuelPrices)
            }

            item {
                Panel {
                    Text(
                        stringResource(R.string.how_pickup_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(stringResource(R.string.how_pickup_body), style = MaterialTheme.typography.bodyMedium)
                }
            }

            item {
                Panel {
                    Text(
                        stringResource(R.string.how_limits_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    listOf(
                        R.string.how_limit_1,
                        R.string.how_limit_2,
                        R.string.how_limit_3,
                        R.string.how_limit_4,
                        R.string.how_limit_5,
                    ).forEach { res ->
                        Text("• " + stringResource(res), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/** The seven steps, the running-cost detail and the colour limits. */
private fun androidx.compose.foundation.lazy.LazyListScope.steps(
    b: RideBreakdown,
    profile: VehicleProfile,
    fuelPrices: FuelPrices,
) {
    item { StepCard(stringResource(R.string.how_s1_title), stringResource(R.string.how_s1_formula), stringResource(R.string.how_s1_numbers, fmt(b.fare))) }
    item {
        StepCard(
            stringResource(R.string.how_s2_title),
            stringResource(R.string.how_s2_formula),
            stringResource(R.string.how_s2_numbers, fmt(b.fare), CommissionRates.toPercentText(b.commissionRate), fmt(b.commission)),
        )
    }
    item {
        StepCard(
            stringResource(R.string.how_s3_title),
            stringResource(R.string.how_s3_formula),
            stringResource(R.string.how_s3_numbers, fmt(b.fare), fmt(b.commission), fmt(b.earnings)),
        )
    }
    item {
        StepCard(
            stringResource(R.string.how_s4_title),
            stringResource(R.string.how_s4_formula),
            stringResource(R.string.how_s4_numbers, fmt(b.pickupKm), fmt(b.tripKm), fmt(b.totalKm)),
        )
    }
    item {
        StepCard(
            stringResource(R.string.how_s5_title),
            stringResource(R.string.how_s5_formula),
            stringResource(R.string.how_s5_numbers, fmt(b.runningCostPerKm), fmt(b.totalKm), fmt(b.runningCost)),
            notes = runningCostNotes(profile, fuelPrices),
        )
    }
    item {
        StepCard(
            stringResource(R.string.how_s6_title),
            stringResource(R.string.how_s6_formula),
            stringResource(R.string.how_s6_numbers, fmt(b.earnings), fmt(b.runningCost), fmt(b.profit)),
            notes = if (b.profit < 0.0) listOf(stringResource(R.string.how_s6_loss)) else emptyList(),
        )
    }
    item {
        StepCard(
            stringResource(R.string.how_s7_title),
            stringResource(R.string.how_s7_formula),
            stringResource(R.string.how_s7_numbers, fmt(b.profit), fmt(b.totalKm), fmt(b.profitPerKm)),
            level = b.level,
        )
    }
    item { ColourCard(b) }
}

/** Where the running cost per km comes from: fuel and wear, or the figure the driver typed. */
@Composable
private fun runningCostNotes(profile: VehicleProfile, fuelPrices: FuelPrices): List<String> {
    val title = stringResource(R.string.how_run_title)
    return if (profile.usesFuelPrice) {
        val price = fuelPrices.priceOf(profile.fuelType)
        listOf(
            title,
            stringResource(R.string.how_run_fuel, fmt(price), fmt(profile.kmPerLitre), fmt(price / profile.kmPerLitre)),
            stringResource(R.string.how_run_maint, fmt(profile.maintenancePerKm)),
            stringResource(R.string.how_run_total, fmt(profile.runningCostPerKm)),
        )
    } else {
        listOf(title, stringResource(R.string.how_run_manual, fmt(profile.runningCostPerKm)))
    }
}

@Composable
private fun StepCard(
    title: String,
    formula: String,
    numbers: String,
    level: ProfitabilityLevel? = null,
    notes: List<String> = emptyList(),
) {
    val container = level?.color ?: MaterialTheme.colorScheme.surfaceContainer
    val content = level?.onColor ?: MaterialTheme.colorScheme.onSurface
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(formula, style = MaterialTheme.typography.bodySmall)
            Text(
                numbers,
                style = if (level != null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
            )
            notes.forEachIndexed { index, note ->
                Text(
                    note,
                    style = if (index == 0) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
                    fontWeight = if (index == 0) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

/** What green, amber and red mean for this vehicle, with this ride's colour marked. */
@Composable
private fun ColourCard(b: RideBreakdown) {
    Panel {
        Text(
            stringResource(R.string.how_colour_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        ColourLine(ProfitabilityLevel.GREEN, stringResource(R.string.how_colour_green, fmt(b.greenFrom)), b.level)
        ColourLine(ProfitabilityLevel.AMBER, stringResource(R.string.how_colour_amber, fmt(b.amberFrom), fmt(b.greenFrom)), b.level)
        ColourLine(ProfitabilityLevel.RED, stringResource(R.string.how_colour_red, fmt(b.amberFrom)), b.level)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.how_colour_this, stringResource(b.level.labelRes)),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
            )
            LevelPill(b.level)
        }
    }
}

@Composable
private fun ColourLine(level: ProfitabilityLevel, text: String, current: ProfitabilityLevel) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatusDot(level.color, size = 12.dp)
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (level == current) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun NumberField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(MAX_INPUT_CHARS)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

private fun RidePlatform.displayName(): String = when (this) {
    RidePlatform.PICKME -> "PickMe"
    RidePlatform.UBER -> "Uber"
}

/** "600", "12.5" or "12,5" -> the number; null when it is not one. */
private fun String.toNumber(): Double? = trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

/** At most 2 decimals, no trailing zeros: 600 -> "600", 47.5714 -> "47.57", 20.9 -> "20.9". */
private fun fmt(value: Double): String =
    BigDecimal(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

private const val MAX_INPUT_CHARS = 8
