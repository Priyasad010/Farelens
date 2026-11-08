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
        val distanceKm: Double,
        val grossRatePerKm: Double,
        val netProfitPerKm: Double,
        val level: ProfitabilityLevel,
    ) : OverlayUiState
}

/**
 * The floating overlay: an expanded card, or a collapsed circular bubble.
 *
 * Built with plain Views rather than Compose: a view added directly to
 * WindowManager has no Activity, so Compose would need a hand-wired
 * Lifecycle / SavedStateRegistry / ViewModelStore owner. Plain Views avoid
 * that and keep the overlay light.
 *
 * Dragging and click handling are attached by [OverlayService], which owns
 * the WindowManager.LayoutParams. This class only draws.
 */
@SuppressLint("ViewConstructor")
class RideOverlayView(context: Context) : FrameLayout(context) {

    var isExpanded: Boolean = true
        private set

    private val cardBackground = GradientDrawable().apply { cornerRadius = dp(16f) }
    private val bubbleBackground = GradientDrawable().apply { shape = GradientDrawable.OVAL }

    private val headerText = label(sizeSp = 13f, bold = true)
    private val distanceText = label(sizeSp = 14f)
    private val grossText = label(sizeSp = 14f)
    private val netText = label(sizeSp = 20f, bold = true)

    private val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = cardBackground
        val pad = dp(12f).roundToInt()
        setPadding(pad, pad, pad, pad)
        minimumWidth = dp(168f).roundToInt()
        addView(headerText)
        addView(distanceText)
        addView(grossText)
        addView(netText)
    }

    private val bubble = TextView(context).apply {
        background = bubbleBackground
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        typeface = Typeface.DEFAULT_BOLD
        val size = dp(56f).roundToInt()
        layoutParams = FrameLayout.LayoutParams(size, size)
        visibility = View.GONE
    }

    init {
        addView(
            card,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ),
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
            OverlayUiState.Waiting -> {
                setColor(COLOR_NEUTRAL)
                headerText.text = context.getString(R.string.overlay_waiting)
                distanceText.text = ""
                grossText.text = ""
                netText.text = ""
                bubble.text = "…"
            }

            OverlayUiState.NoActiveProfile -> {
                setColor(COLOR_NEUTRAL)
                headerText.text = context.getString(R.string.overlay_no_profile)
                distanceText.text = ""
                grossText.text = ""
                netText.text = ""
                bubble.text = "!"
            }

            is OverlayUiState.Ride -> {
                setColor(colorFor(state.level))
                headerText.text = context.getString(
                    R.string.overlay_header,
                    platformLabel(state.platform),
                    state.level.name,
                )
                distanceText.text = context.getString(
                    R.string.overlay_distance,
                    String.format(Locale.US, "%.1f", state.distanceKm),
                )
                grossText.text = context.getString(
                    R.string.overlay_gross,
                    formatRate(state.grossRatePerKm),
                )
                netText.text = context.getString(
                    R.string.overlay_net,
                    formatRate(state.netProfitPerKm),
                )
                bubble.text = formatRate(state.netProfitPerKm)
            }
        }
        // Hide empty rows so the waiting card stays compact.
        listOf(distanceText, grossText, netText).forEach {
            it.visibility = if (it.text.isNullOrEmpty()) View.GONE else View.VISIBLE
        }
    }

    private fun setColor(@ColorInt color: Int) {
        cardBackground.setColor(color)
        bubbleBackground.setColor(color)
    }

    private fun label(sizeSp: Float, bold: Boolean = false) = TextView(context).apply {
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun platformLabel(platform: RidePlatform) = when (platform) {
        RidePlatform.PICKME -> "PickMe"
        RidePlatform.UBER -> "Uber"
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    companion object {
        @ColorInt val COLOR_GREEN: Int = Color.parseColor("#4CAF50")
        @ColorInt val COLOR_AMBER: Int = Color.parseColor("#FF9800")
        @ColorInt val COLOR_RED: Int = Color.parseColor("#F44336")
        @ColorInt val COLOR_NEUTRAL: Int = Color.parseColor("#616161")

        @ColorInt
        fun colorFor(level: ProfitabilityLevel): Int = when (level) {
            ProfitabilityLevel.GREEN -> COLOR_GREEN
            ProfitabilityLevel.AMBER -> COLOR_AMBER
            ProfitabilityLevel.RED -> COLOR_RED
        }

        /** Whole LKR with thousands separators; negatives keep their sign. */
        private fun formatRate(value: Double): String = String.format(Locale.US, "%,.0f", value)
    }
}
