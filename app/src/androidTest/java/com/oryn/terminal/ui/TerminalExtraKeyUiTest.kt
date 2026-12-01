package com.oryn.terminal.ui
import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.*
import org.junit.Assert.*

class TerminalExtraKeyUiTest {
 @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()

 private class RecordingHapticFeedback : HapticFeedback {
  val events = mutableListOf<HapticFeedbackType>()
  override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
   events += hapticFeedbackType
  }
 }
 private class RecordingView(context: Context) : View(context) {
  val hapticEvents = mutableListOf<Int>()
  override fun performHapticFeedback(feedbackConstant: Int): Boolean {
   hapticEvents += feedbackConstant
   return true
  }
 }

 @Test fun tapDispatchesExactlyOnce() {
  var taps=0
  ui.setContent { MaterialTheme { TerminalExtraKey(label="Esc",description="Test escape",onClick={taps++}) } }
  ui.onNodeWithContentDescription("Test escape").performClick()
  ui.runOnIdle { assertEquals(1,taps) }
 }
 @Test fun tapUsesKeyboardHapticAndDispatchesKeyOnce() {
  var taps=0
  val view=RecordingView(ui.activity)
  ui.setContent {
   CompositionLocalProvider(LocalView provides view) {
    MaterialTheme { TerminalExtraKey(label="Esc",description="Test escape",onClick={taps++}) }
   }
  }
  ui.onNodeWithContentDescription("Test escape").performClick()
  ui.runOnIdle {
   assertEquals(1,taps)
   assertEquals(listOf(HapticFeedbackConstants.KEYBOARD_TAP),view.hapticEvents)
  }
 }
 @Test fun longPressDoesNotAlsoSendShortKey() {
  var taps=0;var holds=0
  ui.setContent { MaterialTheme { TerminalExtraKey(label="Left",description="Test left",onLongClick={holds++},onClick={taps++}) } }
  ui.onNodeWithContentDescription("Test left").performTouchInput { longClick() }
  ui.runOnIdle { assertEquals(1,holds);assertEquals(0,taps) }
 }
 @Test fun longPressDispatchesOnlyLongPressHapticAndAction() {
  var taps=0;var holds=0
  val haptics=RecordingHapticFeedback()
  ui.setContent {
   CompositionLocalProvider(LocalHapticFeedback provides haptics) {
    MaterialTheme {
     TerminalExtraKey(label="Left",description="Test left",onLongClick={holds++},onClick={taps++})
    }
   }
  }
  ui.onNodeWithContentDescription("Test left").performTouchInput { longClick() }
  ui.runOnIdle {
   assertEquals(1,holds)
   assertEquals(0,taps)
   assertEquals(listOf(HapticFeedbackType.LongPress),haptics.events)
  }
 }
 @Test fun largeFontCanExpandBeyondOldFixedHeight() {
  ui.setContent { val density=LocalDensity.current
   CompositionLocalProvider(LocalDensity provides Density(density.density,3f)) {
    MaterialTheme { TerminalExtraKey(label="End",description="Test end",onClick={}) }
   }
  }
  ui.onNodeWithContentDescription("Test end").assertHeightIsAtLeast(51.dp)
 }
}
