package com.oryn.terminal.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import com.oryn.terminal.R
import com.oryn.terminal.learning.LearningCurriculum
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class KlyroLearningUiTest {
    @get:Rule val ui = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(id: Int) = context.getString(id)

    @Test fun homeLearnUsesItsOwnActionAlongsidePlugins() {
        var learn = 0
        var plugins = 0
        ui.setContent { MaterialTheme {
            KlyroHomeDestinations("Project Birch", {}, { plugins++ }, {}, onLearn = { learn++ })
        } }
        ui.onNodeWithText(text(R.string.learn_title)).performClick()
        ui.runOnIdle {
            assertEquals(1, learn)
            assertEquals(0, plugins)
        }
    }

    @Test fun harnessTrackCreditsItsSourceAndCompletesALessonLocally() {
        val testFile = "learning-harness-${System.nanoTime()}"
        val stored = context.getSharedPreferences(testFile, Context.MODE_PRIVATE)
        val track = LearningCurriculum.tracks.single { it.id == "harness" }
        val lesson = track.lessons.first()
        try {
            ui.setContent { MaterialTheme { KlyroLearningPage({}, preferenceFile = testFile) } }
            ui.onNodeWithTag("learning-track-harness").performScrollTo().performClick()
            ui.onNodeWithTag("learning-source").performScrollTo()
            ui.onNodeWithTag("learning-lesson-${lesson.id}").performScrollTo().performClick()
            lesson.exercises.forEachIndexed { index, exercise ->
                val correct = exercise.choices.single { exercise.check(it.id) }
                if (index == 0) {
                    val wrong = exercise.choices.first { !exercise.check(it.id) }
                    ui.onNodeWithTag("learning-choice-${wrong.id}").performScrollTo().performClick()
                    ui.onNodeWithText(text(R.string.learn_verify)).performScrollTo().performClick()
                    ui.onNodeWithText(text(R.string.learn_retry)).assertExists()
                }
                ui.onNodeWithTag("learning-choice-${correct.id}").performScrollTo().performClick()
                ui.onNodeWithText(text(R.string.learn_verify)).performScrollTo().performClick()
                val action = if (index == lesson.exercises.lastIndex) R.string.learn_finish else R.string.learn_continue
                ui.onNodeWithText(text(action)).performScrollTo().performClick()
            }
            ui.runOnIdle { assertEquals(setOf(lesson.id), stored.getStringSet("completed", emptySet())) }
        } finally {
            context.deleteSharedPreferences(testFile)
        }
    }

    @Test fun validatesAndResumesAnUnfinishedLessonWithoutRunningItsCommand() {
        val testFile = "learning-test-${System.nanoTime()}"
        val stored = context.getSharedPreferences(testFile, Context.MODE_PRIVATE)
        val visible = mutableStateOf(true)
        val track = LearningCurriculum.tracks.first()
        val lesson = track.lessons.first()
        val choice = lesson.exercises.first().choices.first { lesson.exercises.first().check(it.id) }
        val outline = LearningCurriculum.tracks.map { "learning-track-${it.id}" }
        try {
            ui.setContent { MaterialTheme {
                if (visible.value) KlyroLearningPage(onBack = { visible.value = false }, preferenceFile = testFile)
            } }
            outline.forEach { ui.onNodeWithTag(it).assertExists() }
            ui.onNodeWithTag("learning-track-${track.id}").performClick()
            ui.onNodeWithTag("learning-lesson-${lesson.id}").performClick()
            ui.onNodeWithTag("learning-choice-${choice.id}").performScrollTo().performClick()
            ui.onNodeWithText(text(R.string.learn_verify)).performScrollTo().performClick()
            ui.onNodeWithText(text(R.string.learn_correct)).assertExists()
            ui.onNodeWithText(text(R.string.learn_continue)).performScrollTo().performClick()
            ui.runOnIdle {
                assertEquals(1, stored.getInt("step:${lesson.id}", -1))
                visible.value = false
            }
            ui.runOnIdle { visible.value = true }
            ui.onNodeWithTag("learning-track-${track.id}").performClick()
            ui.onNodeWithTag("learning-lesson-${lesson.id}").performClick()
            val answer = ui.onNodeWithTag("learning-answer")
            answer.performScrollTo().performTextInput("cd ..")
            answer.performImeAction()
            ui.onNodeWithText(text(R.string.learn_finish)).performScrollTo().performClick()
            ui.runOnIdle { assertTrue(lesson.id in stored.getStringSet("completed", emptySet()).orEmpty()) }
        } finally {
            context.deleteSharedPreferences(testFile)
        }
    }
}
