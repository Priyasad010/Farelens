package com.rideprofitanalyzer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirportShuttle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ElectricRickshaw
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.data.model.VehicleType
import com.rideprofitanalyzer.domain.ProfitabilityLevel
import com.rideprofitanalyzer.ui.theme.color
import com.rideprofitanalyzer.ui.theme.onColor

/** Icon for each vehicle category. */
val VehicleType.icon: ImageVector
    get() = when (this) {
        VehicleType.BIKE -> Icons.Rounded.TwoWheeler
        VehicleType.TUK_TUK -> Icons.Rounded.ElectricRickshaw
        VehicleType.ZIP -> Icons.Rounded.DirectionsCar
        VehicleType.CAR -> Icons.Rounded.DirectionsCar
        VehicleType.SEDAN -> Icons.Rounded.LocalTaxi
        VehicleType.VAN_XL -> Icons.Rounded.AirportShuttle
        VehicleType.COURIER -> Icons.Rounded.DeliveryDining
    }

/** Translated name of the level (GREEN / කොළ / பச்சை). */
@get:StringRes
val ProfitabilityLevel.labelRes: Int
    get() = when (this) {
        ProfitabilityLevel.GREEN -> R.string.level_green
        ProfitabilityLevel.AMBER -> R.string.level_amber
        ProfitabilityLevel.RED -> R.string.level_red
    }

val ProfitabilityLevel.icon: ImageVector
    get() = when (this) {
        ProfitabilityLevel.GREEN -> Icons.Rounded.Check
        ProfitabilityLevel.AMBER -> Icons.Rounded.PriorityHigh
        ProfitabilityLevel.RED -> Icons.Rounded.Close
    }

/** Vehicle icon in a rounded tile. Highlighted when [active]. */
@Composable
fun VehicleBadge(type: VehicleType?, active: Boolean = true, size: Dp = 48.dp) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .background(
                color = if (active) colors.primary else colors.surfaceContainerHighest,
                shape = RoundedCornerShape(size * 0.3f),
            ),
    ) {
        Icon(
            imageVector = type?.icon ?: Icons.Rounded.DirectionsCar,
            contentDescription = null, // the vehicle name is always shown next to it
            tint = if (active) colors.onPrimary else colors.onSurfaceVariant,
            modifier = Modifier.size(size * 0.55f),
        )
    }
}

/** Coloured pill with icon + label, e.g. "✓ GREEN". Never colour alone. */
@Composable
fun LevelPill(level: ProfitabilityLevel, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .background(level.color, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Icon(level.icon, contentDescription = null, tint = level.onColor, modifier = Modifier.size(12.dp))
        Text(
            text = stringResource(level.labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = level.onColor,
        )
    }
}

/** Small round status dot. */
@Composable
fun StatusDot(color: androidx.compose.ui.graphics.Color, size: Dp = 8.dp) {
    Box(Modifier.size(size).background(color, CircleShape))
}
