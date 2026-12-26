package com.lowindex.core.feedback

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView

/**
 * Pure native Android hardware haptics engine (pattern shared with lowfreq).
 * Gives quiet physical detents on category switches, outline toggles, bookmarks,
 * polarity flips, and offline fallback saves.
 */
class TactileEngine(private val view: View) {

    /** Whisper-light detent for category tabs, section outline toggles, and jump links. */
    fun tick() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code)
    }

    /** Crisp mechanical detent for theme polarity, font, and Brief/Full switches. */
    fun click() {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    /** Positive confirmation for saving a bookmark or caching an article offline. */
    fun confirm() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        view.performHapticFeedback(code)
    }

    /** Distinct cue for removing a bookmark or clearing read history. */
    fun remove() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(code)
    }
}

val LocalTactile = staticCompositionLocalOf<TactileEngine?> { null }

@Composable
fun ProvideTactileEngine(content: @Composable () -> Unit) {
    val view = LocalView.current
    val engine = remember(view) { TactileEngine(view) }
    CompositionLocalProvider(LocalTactile provides engine, content = content)
}
