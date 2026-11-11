package com.rideprofitanalyzer.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorInt
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.domain.ProfitabilityLevel
import com.rideprofitanalyzer.domain.model.RidePlatform
import com.rideprofitanalyzer.ui.components.labelRes
import java.util.Locale
import kotlin.math.roundToInt

/** What the overlay should display. Produced by [OverlayService], rendered by [RideOverlayView]. */
sealed interface OverlayUiState {
    /** Reader is running but no ride request has been seen yet. */
    data object Waiting : OverlayUiState

    /** No vehicle profile is active, so profit can't be calculated. */
    data object NoActiveProfile : OverlayUiState

    data class Ride(
        val platform: RidePlatform,
        /** Vehicle profile used to price the ride, e.g. "Bike". */
        val vehicleName: String,
        val tripKm: Double,
        /** Distance to the pickup, or null when the screen didn't show one. */
        val pickupKm: Double?,
        /** Profit per km driven, pickup included: the headline number. */
        val profitPerKmDriven: Double,
        /** What the driver keeps for the whole ride, LKR. */
        val profitLkr: Double,
        val level: ProfitabilityLevel,
        /**
         * Pro: the exact LKR/km and LKR figures. Free: only the colour rating
         * (the level pill and a coloured symbol), with a hint about Pro.
         */
        val showExactProfit: Boolean = true,
        /**
         * Profit per hour of the ride (trip time + the drive to the pickup), or
         * null when the screen showed no trip time. Shown only with [showExactProfit] (Pro).
         */
        val profitPerHour: Double? = null,
        /** Pro: the ride reached the driver's "big ride" limits, so the card shows a gold banner. */
        val bigRide: Boolean = false,
    ) : OverlayUiState
}

/**
 * The floating overlay, in two forms:
 *
 * Expanded card (dark glass, readable over any map):
 * ```
 *  ┌──────────────────────────────┐
 *  │ [PickMe · Bike]    ! AMBER   │  platform + priced vehicle, level pill
 *  │ 41                           │  profit per km driven, level colour
 *  │ LKR/km you drive · incl. pickup
 *  │ ──────────────────────────── │
 *  │ 5.0 km    4.0 km    366      │  trip · pickup · total profit
 *  │ Trip      Pickup    Profit LKR
 *  └──────────────────────────────┘
 * ```
 * Collapsed bubble: dark circle with a level-coloured ring and the net value.
 *
 * Built with plain Views rather than Compose: a view added directly to
 * WindowManager has no Activity, so Compose would need a hand-wired
 * Lifecycle / SavedStateRegistry owner. Dragging and taps are attached by
 * [OverlayService], which owns the WindowManager.LayoutParams.
 */
@SuppressLint("ViewConstructor", "SetTextI18n")
class RideOverlayView(context: Context) : FrameLayout(context) {

    var isExpanded: Boolean = true
        private set

    // ---- Backgrounds -----------------------------------------------------

    private val cardBackground = GradientDrawable().apply {
        cornerRadius = dp(20f)
        setColor(COLOR_CARD)
        setStroke(dpInt(1f), COLOR_CARD_STROKE)
    }
    private val chipBackground = GradientDrawable().apply {
        cornerRadius = dp(999f)
        setColor(COLOR_CHIP)
    }
    private val pillBackground = GradientDrawable().apply { cornerRadius = dp(999f) }
    private val bubbleBackground = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(COLOR_CARD)
    }

    // ---- Views -----------------------------------------------------------

    private val platformChip = text(sizeSp = 11f, bold = true).apply {
        background = chipBackground
        setPadding(dpInt(8f), dpInt(3f), dpInt(8f), dpInt(3f))
    }
    private val levelPill = text(sizeSp = 11f, bold = true).apply {
        background = pillBackground
        setPadding(dpInt(8f), dpInt(3f), dpInt(8f), dpInt(3f))
    }
    private val statusText = text(sizeSp = 15f, bold = true)
    private val statusHint = text(sizeSp = 12f, color = COLOR_TEXT_MUTED)
    private val netValue = text(sizeSp = 36f, bold = true).apply {
        includeFontPadding = false
        letterSpacing = -0.02f
    }
    private val netCaption = text(sizeSp = 11f, color = COLOR_TEXT_MUTED)
    private val divider = View(context).apply { setBackgroundColor(COLOR_DIVIDER) }
    private val tripValue = text(sizeSp = 15f, bold = true)
    private val pickupValue = text(sizeSp = 15f, bold = true)
    private val profitValue = text(sizeSp = 15f, bold = true)

    private val metricsRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(metric(tripValue, R.string.overlay_trip_label), weighted())
        addView(metric(pickupValue, R.string.overlay_pickup_label), weighted())
        addView(metric(profitValue, R.string.overlay_profit_label), weighted())
    }

    /** "≈ 2,400 LKR per hour" under the metrics (Pro, and only when the screen showed the trip time). */
    private val hourValue = text(sizeSp = 13f, bold = true, color = COLOR_TEXT_MUTED).apply {
        visibility = View.GONE
    }

    /** Gold "BIG RIDE" banner above the header (Pro, when the ride reaches the driver's limits). */
    private val bigBanner = text(sizeSp = 13f, bold = true, color = COLOR_INK).apply {
        background = GradientDrawable().apply {
            setColor(COLOR_BIG_RIDE)
            cornerRadius = dp(8f)
        }
        gravity = Gravity.CENTER
        setPadding(dpInt(8f), dpInt(4f), dpInt(8f), dpInt(4f))
        visibility = View.GONE
    }

    private val headerRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(platformChip)
        addView(View(context), LinearLayout.LayoutParams(0, 0, 1f)) // spacer
        addView(levelPill)
    }

    private val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = cardBackground
        val pad = dpInt(16f)
        setPadding(pad, dpInt(14f), pad, pad)
        minimumWidth = dpInt(236f)
        addView(
            bigBanner,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dpInt(8f) },
        )
        addView(headerRow)
        addView(statusText, topMargin(12f))
        addView(statusHint, topMargin(2f))
        addView(netValue, topMargin(10f))
        addView(netCaption, topMargin(2f))
        addView(divider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dpInt(1f)).apply {
            topMargin = dpInt(12f)
            bottomMargin = dpInt(10f)
        })
        addView(metricsRow)
        addView(hourValue, topMargin(8f))
    }

    private val bubble = text(sizeSp = 16f, bold = true).apply {
        background = bubbleBackground
        gravity = Gravity.CENTER
        val size = dpInt(60f)
        layoutParams = FrameLayout.LayoutParams(size, size)
        visibility = View.GONE
    }

    init {
        addView(
            card,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT),
        )
        addView(bubble)
        contentDescription = context.getString(R.string.overlay_content_description)
        render(OverlayUiState.Waiting)
    }

    /** Switches between the full card and the bubble. */
    fun toggle() {
        isExpanded = !isExpanded
        card.visibility = if (isExpanded) View.VISIBLE else View.GONE
        bubble.visibility = if (isExpanded) View.GONE else View.VISIBLE
    }

    fun render(state: OverlayUiState) {
        when (state) {
            OverlayUiState.Waiting -> renderMessage(
                title = context.getString(R.string.overlay_waiting),
                hint = context.getString(R.string.overlay_waiting_hint),
                bubbleText = "•••",
            )

            OverlayUiState.NoActiveProfile -> renderMessage(
                title = context.getString(R.string.overlay_no_profile),
                hint = context.getString(R.string.overlay_no_profile_hint),
                bubbleText = "!",
            )

            is OverlayUiState.Ride -> renderRide(state)
        }
    }

    private fun renderMessage(title: String, hint: String, bubbleText: String) {
        platformChip.text = context.getString(R.string.brand_name)
        bigBanner.visibility = View.GONE
        levelPill.visibility = View.GONE
        statusText.text = title
        statusHint.text = hint
        setVisible(true, statusText, statusHint)
        setVisible(false, netValue, netCaption, divider, metricsRow, hourValue)
        bubble.text = bubbleText
        bubbleBackground.setStroke(dpInt(3f), COLOR_NEUTRAL_RING)
    }

    private fun renderRide(ride: OverlayUiState.Ride) {
        val levelColor = colorFor(ride.level)

        bigBanner.text = context.getString(R.string.overlay_big_ride)
        bigBanner.visibility = if (ride.bigRide) View.VISIBLE else View.GONE

        // Shows which vehicle profile priced the ride, so a wrong auto-detect is obvious.
        platformChip.text = "${platformLabel(ride.platform)} · ${ride.vehicleName}"
        levelPill.visibility = View.VISIBLE
        levelPill.text = "${levelIcon(ride.level)} ${context.getString(ride.level.labelRes)}"
        levelPill.setTextColor(if (ride.level == ProfitabilityLevel.AMBER) COLOR_INK else Color.WHITE)
        pillBackground.setColor(levelColor)

        // Free drivers see the colour rating only; the exact figures are Pro.
        netValue.text = if (ride.showExactProfit) formatRate(ride.profitPerKmDriven) else levelIcon(ride.level)
        netValue.setTextColor(levelColor)
        netCaption.text = context.getString(
            when {
                !ride.showExactProfit -> R.string.overlay_pro_hint
                ride.pickupKm != null -> R.string.overlay_net_caption_with_pickup
                else -> R.string.overlay_net_caption
            },
        )
        tripValue.text = String.format(Locale.US, "%.1f km", ride.tripKm)
        pickupValue.text = ride.pickupKm?.let { String.format(Locale.US, "%.1f km", it) } ?: "–"
        profitValue.text = if (ride.showExactProfit) formatRate(ride.profitLkr) else context.getString(R.string.overlay_pro_value)

        setVisible(false, statusText, statusHint)
        setVisible(true, netValue, netCaption, divider, metricsRow)

        // Profit per hour needs the trip time from the screen, so it is not always known.
        val perHour = ride.profitPerHour.takeIf { ride.showExactProfit }
        if (perHour != null) {
            hourValue.text = context.getString(R.string.overlay_per_hour, formatRate(perHour))
        }
        setVisible(perHour != null, hourValue)

        val bubbleValue = if (ride.showExactProfit) formatRate(ride.profitPerKmDriven) else levelIcon(ride.level)
        bubble.text = if (ride.bigRide) "\u2605 $bubbleValue" else bubbleValue
        bubbleBackground.setStroke(dpInt(3f), if (ride.bigRide) COLOR_BIG_RIDE else levelColor)
    }

    // ---- View helpers ----------------------------------------------------

    private fun text(sizeSp: Float, bold: Boolean = false, @ColorInt color: Int = Color.WHITE) =
        TextView(context).apply {
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            if (bold) typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

    /** Value over a small muted label. */
    private fun metric(value: TextView, labelRes: Int) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(value)
        addView(text(sizeSp = 11f, color = COLOR_TEXT_MUTED).apply { setText(labelRes) })
    }

    private fun weighted() = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

    private fun topMargin(dpValue: Float) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT,
        LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = dpInt(dpValue) }

    private fun setVisible(visible: Boolean, vararg views: View) {
        views.forEach { it.visibility = if (visible) View.VISIBLE else View.GONE }
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
    private fun dpInt(value: Float): Int = dp(value).roundToInt().coerceAtLeast(1)

    private fun platformLabel(platform: RidePlatform) = when (platform) {
        RidePlatform.PICKME -> "PickMe"
        RidePlatform.UBER -> "Uber"
    }

    companion object {
        // Profit signal colours (also used by the app's Compose theme).
        @ColorInt val COLOR_GREEN: Int = Color.parseColor("#4CAF50")
        @ColorInt val COLOR_AMBER: Int = Color.parseColor("#FF9800")
        @ColorInt val COLOR_RED: Int = Color.parseColor("#F44336")

        // Dark glass surface: readable over both light and dark maps.
        @ColorInt private val COLOR_CARD: Int = Color.parseColor("#EB111418")
        @ColorInt private val COLOR_CARD_STROKE: Int = Color.parseColor("#33FFFFFF")
        @ColorInt private val COLOR_CHIP: Int = Color.parseColor("#26FFFFFF")
        @ColorInt private val COLOR_DIVIDER: Int = Color.parseColor("#1FFFFFFF")
        @ColorInt private val COLOR_TEXT_MUTED: Int = Color.parseColor("#9AA3AF")
        @ColorInt private val COLOR_NEUTRAL_RING: Int = Color.parseColor("#5B6472")
        @ColorInt private val COLOR_INK: Int = Color.parseColor("#0B0D10")
        @ColorInt private val COLOR_BIG_RIDE: Int = Color.parseColor("#FFC107")

        @ColorInt
        fun colorFor(level: ProfitabilityLevel): Int = when (level) {
            ProfitabilityLevel.GREEN -> COLOR_GREEN
            ProfitabilityLevel.AMBER -> COLOR_AMBER
            ProfitabilityLevel.RED -> COLOR_RED
        }

        /** Icon glyph so the level never relies on colour alone. */
        private fun levelIcon(level: ProfitabilityLevel): String = when (level) {
            ProfitabilityLevel.GREEN -> "✓"
            ProfitabilityLevel.AMBER -> "!"
            ProfitabilityLevel.RED -> "✕"
        }

        /** Whole LKR with thousands separators; negatives keep their sign. */
        private fun formatRate(value: Double): String = String.format(Locale.US, "%,.0f", value)
    }
}
