package com.rideprofitanalyzer.alerts

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.annotation.MainThread
import com.rideprofitanalyzer.R
import com.rideprofitanalyzer.domain.ProfitabilityLevel
import com.rideprofitanalyzer.domain.RideAlertPolicy
import com.rideprofitanalyzer.domain.RideAlertSettings
import com.rideprofitanalyzer.domain.RideProfit
import com.rideprofitanalyzer.domain.model.RideData
import com.rideprofitanalyzer.utils.AppLanguage
import java.util.Locale

/**
 * Tells the driver how good a ride request is without them looking at the
 * phone: a vibration rhythm per rating, and a short spoken sentence in the
 * app's language ("Good ride. 70 rupees per kilometre").
 *
 * Speech:
 * - Uses the phone's text-to-speech engine. Not every phone has a Sinhala
 *   voice; when the app language isn't available it speaks English.
 * - Plays as navigation guidance and asks other audio (music, Maps) to duck,
 *   not stop, while it speaks.
 * - A newer ride interrupts an older sentence (QUEUE_FLUSH).
 *
 * One process-wide instance (RideProfitApplication). Call from the main
 * thread only (TextToSpeech's init callback also runs there; the
 * utterance callbacks only release audio focus, which is thread-safe).
 */
@MainThread
class RideAlerter(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(AudioManager::class.java)

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Vibrator::class.java)
        }
    }

    private val speechAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(speechAttributes)
        .build()

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsFailed = false
    private var engineGeneration = 0

    /** Sentence waiting for the engine to finish starting. */
    private var pendingSpeech: (() -> Unit)? = null

    /** Last ride announced, so the same request isn't announced twice. */
    private var lastAlerted: RideData? = null

    /**
     * Alerts for a new ride request, unless it is a repeat of the last one.
     * [simpleVibration] (Free plan): one short buzz whatever the rating.
     * [bigRide]: the ride reached the driver's big-ride limits. It always gets the three-buzz
     * pattern (even when the normal vibration is off) and, if voice is on, "big ride" is said first.
     */
    fun alert(
        ride: RideData,
        profit: RideProfit,
        settings: RideAlertSettings,
        simpleVibration: Boolean = false,
        bigRide: Boolean = false,
    ) {
        if (!settings.anyEnabled && !bigRide) return
        if (RideAlertPolicy.isRepeat(lastAlerted, ride)) return
        lastAlerted = ride
        play(profit.level, profit.profitPerKmDriven, settings, simpleVibration, bigRide)
    }

    /** Settings "Test" button: a sample good ride at 70 LKR/km. */
    fun playSample(settings: RideAlertSettings, simpleVibration: Boolean = false) {
        play(ProfitabilityLevel.GREEN, SAMPLE_PROFIT_PER_KM, settings, simpleVibration)
    }

    /** Frees the speech engine (overlay stopped). It restarts on the next alert. */
    fun release() {
        tts?.shutdown()
        tts = null
        engineGeneration++
        ttsReady = false
        ttsFailed = false
        pendingSpeech = null
        audioManager?.abandonAudioFocusRequest(focusRequest)
    }

    private fun play(
        level: ProfitabilityLevel,
        profitPerKm: Double,
        settings: RideAlertSettings,
        simpleVibration: Boolean,
        bigRide: Boolean = false,
    ) {
        if (bigRide) vibrate(RideAlertPolicy.BIG_RIDE_VIBRATION) else if (settings.vibrate) vibrate(level, simpleVibration)
        if (settings.voice) speak(level, RideAlertPolicy.spokenAmount(profitPerKm, settings), bigRide)
    }

    // ---------------------------------------------------------------------
    // Vibration
    // ---------------------------------------------------------------------

    private fun vibrate(level: ProfitabilityLevel, simple: Boolean) =
        vibrate(RideAlertPolicy.vibrationPattern(level, simple))

    private fun vibrate(pattern: LongArray) {
        val vibrator = vibrator?.takeIf { it.hasVibrator() } ?: return
        val effect = VibrationEffect.createWaveform(pattern, NO_REPEAT)
        try {
            // Notification usage: still buzzes in vibrate/silent-with-vibrate
            // mode and is allowed from our foreground service.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_NOTIFICATION))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(
                    effect,
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build(),
                )
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Vibration failed", e)
        }
    }

    // ---------------------------------------------------------------------
    // Speech
    // ---------------------------------------------------------------------

    private fun speak(level: ProfitabilityLevel, amount: Int?, bigRide: Boolean) {
        if (ttsFailed) return
        val speakNow = { say(level, amount, bigRide) }
        if (ttsReady) {
            speakNow()
            return
        }
        // Keep only the newest sentence while the engine starts.
        pendingSpeech = speakNow
        if (tts == null) startEngine()
    }

    private fun startEngine() {
        // Some engines report init before the constructor returns, so handle
        // it on a later main-thread turn, once [tts] is assigned.
        // The generation check drops a late init from an engine already released.
        val generation = ++engineGeneration
        tts = TextToSpeech(appContext) { status ->
            mainHandler.post { if (generation == engineGeneration) onEngineInit(status) }
        }
    }

    private fun onEngineInit(status: Int) {
        val engine = tts ?: return // released meanwhile
        if (status != TextToSpeech.SUCCESS) {
            Log.w(TAG, "Text-to-speech unavailable (status $status)")
            ttsFailed = true
            pendingSpeech = null
            return
        }
        engine.setAudioAttributes(speechAttributes)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = releaseFocus()

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = releaseFocus()
        })
        ttsReady = true
        pendingSpeech?.invoke()
        pendingSpeech = null
    }

    private fun say(level: ProfitabilityLevel, amount: Int?, bigRide: Boolean) {
        val engine = tts ?: return
        // App language if the phone has a voice for it, else English.
        val wanted = appLocale()
        val locale = if (engine.isLanguageAvailable(wanted) >= TextToSpeech.LANG_AVAILABLE) wanted else Locale.ENGLISH
        engine.setLanguage(locale)
        val resources = resourcesFor(locale)
        val text = sentence(resources, level, amount).let {
            if (bigRide) resources.getString(R.string.alert_voice_big_ride, it) else it
        }

        audioManager?.requestAudioFocus(focusRequest)
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
        if (result != TextToSpeech.SUCCESS) releaseFocus()
    }

    private fun releaseFocus() {
        audioManager?.abandonAudioFocusRequest(focusRequest)
    }

    private fun sentence(res: Resources, level: ProfitabilityLevel, amount: Int?): String {
        val rating = res.getString(
            when (level) {
                ProfitabilityLevel.GREEN -> R.string.alert_voice_green
                ProfitabilityLevel.AMBER -> R.string.alert_voice_amber
                ProfitabilityLevel.RED -> R.string.alert_voice_red
            },
        )
        return if (amount == null) rating else res.getString(R.string.alert_voice_with_amount, rating, amount)
    }

    /** The language chosen in the app, or the phone's if "System". */
    private fun appLocale(): Locale =
        AppLanguage.current().tag?.let(Locale::forLanguageTag)
            ?: appContext.resources.configuration.locales[0]

    /** String resources in [locale], so the words match the voice. */
    private fun resourcesFor(locale: Locale): Resources {
        val config = Configuration(appContext.resources.configuration).apply { setLocale(locale) }
        return appContext.createConfigurationContext(config).resources
    }

    private companion object {
        const val TAG = "RideAlerter"
        const val UTTERANCE_ID = "ride_alert"
        const val NO_REPEAT = -1
        const val SAMPLE_PROFIT_PER_KM = 70.0
    }
}
