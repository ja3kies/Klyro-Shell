package com.oryn.terminal.ui
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import com.oryn.terminal.R
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.*
import org.junit.Assert.*

class TerminalExtraKeyUiTest {
 @get:Rule val ui=createComposeRule()

 private class RecordingHapticFeedback : HapticFeedback {
  val events = mutableListOf<HapticFeedbackType>()
  override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
   events += hapticFeedbackType
  }
 }

 @Test fun tapUsesTheSoftSegmentTickAndDispatchesOnce() {
  var taps=0
  val haptics=RecordingHapticFeedback()
  ui.setContent {
   CompositionLocalProvider(LocalHapticFeedback provides haptics) {
    MaterialTheme { TerminalExtraKey(label="Esc",description="Test escape",onClick={taps++}) }
   }
  }
  ui.onNodeWithContentDescription("Test escape").performClick()
  ui.runOnIdle {
   assertEquals(1,taps)
   assertEquals(listOf(HapticFeedbackType.TextHandleMove),haptics.events)
  }
 }

 @Test fun longPressUsesOnlyTheLongPressCue() {
  var taps=0;var holds=0
  val haptics=RecordingHapticFeedback()
  ui.setContent {
   CompositionLocalProvider(LocalHapticFeedback provides haptics) {
    MaterialTheme {
     TerminalExtraKey(label="Left",description="Test left",
       onLongClick={holds++},onClick={taps++})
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

 @Test fun tapDispatchesExactlyOnce() {
  var taps=0
  ui.setContent { MaterialTheme { TerminalExtraKey(label="Esc",description="Test escape",onClick={taps++}) } }
  ui.onNodeWithContentDescription("Test escape").performClick()
  ui.runOnIdle { assertEquals(1,taps) }
 }
 @Test fun longPressDoesNotAlsoSendShortKey() {
  var taps=0;var holds=0
  ui.setContent { MaterialTheme { TerminalExtraKey(label="Left",description="Test left",onLongClick={holds++},onClick={taps++}) } }
  ui.onNodeWithContentDescription("Test left").performTouchInput { longClick() }
  ui.runOnIdle { assertEquals(1,holds);assertEquals(0,taps) }
 }
 @Test fun largeFontCanExpandBeyondOldFixedHeight() {
  ui.setContent { val density=LocalDensity.current
   CompositionLocalProvider(LocalDensity provides Density(density.density,3f)) {
    MaterialTheme { TerminalExtraKey(label="End",description="Test end",onClick={}) }
   }
  }
  ui.onNodeWithContentDescription("Test end").assertHeightIsAtLeast(51.dp)
 }

 @Test fun iconActionExposesUnavailableAndReadyStatesWithoutStickyAccent() {
  val available=mutableStateOf(false)
  var taps=0
  ui.setContent { MaterialTheme {
   TerminalExtraKey(label="PASTE",glyph=R.drawable.hugeicons_clipboard_paste,
     description="Paste fixture",enabled=available.value,onClick={taps++})
  } }
  val node=ui.onNodeWithContentDescription("Paste fixture")
  node.assertIsNotEnabled().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Unavailable"))
  ui.runOnIdle { available.value=true }
  node.assertIsEnabled().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Ready"))
  node.performClick()
  ui.waitForIdle()
  node.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Ready"))
  ui.runOnIdle { assertEquals(1,taps) }
 }
 @Test fun modifierReportsPersistentActiveStateAndDisabledTakesPrecedence() {
  val active=mutableStateOf(false)
  val available=mutableStateOf(true)
  ui.setContent { MaterialTheme {
   TerminalExtraKey(label="CTRL",description="Control fixture",active=active.value,
     enabled=available.value,onClick={active.value=!active.value})
  } }
  val node=ui.onNodeWithContentDescription("Control fixture")
  node.performClick()
  ui.waitForIdle()
  node.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Active"))
  ui.runOnIdle { available.value=false }
  node.assertIsNotEnabled().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Unavailable"))
 }
}
