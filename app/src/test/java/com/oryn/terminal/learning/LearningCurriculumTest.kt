package com.oryn.terminal.learning

import org.junit.Assert.*
import org.junit.Test

class LearningCurriculumTest {
    private val tracks = LearningCurriculum.tracks
    private val lessons = tracks.flatMap { it.lessons }
    private val exercises = lessons.flatMap { it.exercises }

    @Test fun shippedIdsAreStableAndUniqueAcrossTracksLessonsAndExercises() {
        assertEquals(listOf("manual", "assisted", "harness"), tracks.map { it.id })
        assertEquals(listOf(
            "manual-paths", "manual-values", "manual-conditions", "manual-functions", "manual-git", "manual-project",
            "assisted-roles", "assisted-prompts", "assisted-test-output", "assisted-diff", "assisted-data", "assisted-project",
            "harness-baseline", "harness-context", "harness-resume", "harness-scope", "harness-verification",
            "harness-observability", "harness-loop", "harness-graph"
        ), lessons.filterNot { "-parity-" in it.id }.map { it.id })
        assertEquals(listOf(
            "manual-paths-list", "manual-paths-parent", "manual-values-output", "manual-values-text",
            "manual-conditions-boundary", "manual-conditions-output", "manual-functions-return", "manual-functions-default",
            "manual-git-staged", "manual-git-untracked", "manual-project-ceiling", "manual-project-invalid",
            "assisted-roles-model", "assisted-roles-permission", "assisted-prompts-scope", "assisted-prompts-expected",
            "assisted-tests-verdict", "assisted-tests-count", "assisted-diff-command", "assisted-diff-scope",
            "assisted-data-minimal", "assisted-data-approval", "assisted-project-count", "assisted-project-next",
            "harness-baseline-control", "harness-baseline-proof", "harness-context-root", "harness-context-update",
            "harness-resume-start", "harness-resume-blocked", "harness-scope-id", "harness-scope-mark",
            "harness-verification-ui", "harness-verification-scope", "harness-observability-exit",
            "harness-observability-record", "harness-loop-budget", "harness-loop-stop",
            "harness-graph-parallel", "harness-graph-gate"
        ), exercises.filterNot { "-parity-" in it.id }.map { it.id })
        val all = tracks.map { it.id } + lessons.map { it.id } + exercises.map { it.id }
        assertEquals(all.size, all.toSet().size)
        assertTrue(all.all { it.matches(Regex("[a-z][a-z0-9-]+")) })
    }

    @Test fun allTracksProgressAndOfferExamplesAndBothExerciseTypesInEachLanguage() {
        for (track in tracks) {
            assertEquals(LearningLevel.BEGINNER, track.lessons.first().level)
            assertEquals(LearningLevel.INTERMEDIATE, track.lessons.last().level)
            assertTrue(track.lessons.zipWithNext().all { (first, next) -> first.level.ordinal <= next.level.ordinal })
            val trackExercises = track.lessons.flatMap { it.exercises }
            assertTrue(trackExercises.any { it.choices.isNotEmpty() })
            assertTrue(trackExercises.any { it.choices.isEmpty() })
            val text = listOf(track.title, track.description) + track.lessons.flatMap {
                listOf(it.title, it.explanation, it.example, it.level.label)
            } + trackExercises.flatMap { listOf(it.prompt, it.feedback) + it.choices.map(LearningChoice::label) }
            assertTrue(text.all { it.inFrench(true).isNotBlank() && it.inFrench(false).isNotBlank() })
            assertTrue(track.lessons.all { it.exercises.size >= 2 })
        }
    }

    @Test fun eachChoiceIsAnUnambiguousStableIdNotDisplayText() {
        for (exercise in exercises.filter { it.choices.isNotEmpty() }) {
            assertEquals(exercise.choices.size, exercise.choices.map { it.id }.toSet().size)
            assertEquals(exercise.id, 1, exercise.choices.count { exercise.check(it.id) })
            assertFalse(exercise.check("not-an-option"))
        }
        val modelQuestion = exercise("assisted-roles-model")
        assertTrue(modelQuestion.check("model"))
        assertFalse(modelQuestion.check("Le modèle de langage"))
        assertFalse(modelQuestion.check("mcp"))
    }

    @Test fun typedCommandsAllowSpacingAndKnownEquivalentFormsButRejectExtraCommands() {
        val parent = exercise("manual-paths-parent")
        assertTrue(parent.check("  cd\t.. "))
        assertTrue(parent.check("cd ../"))
        assertFalse(parent.check("cd ..; pwd"))
        assertFalse(parent.check("cd ..\npwd"))
        assertFalse(parent.check("cd \"..\""))
        assertFalse(parent.check("CD .."))
        val staged = exercise("manual-git-staged")
        assertTrue(staged.check("git diff --staged"))
        assertTrue(staged.check("git diff   --cached"))
        assertFalse(staged.check("git diff"))
    }

    @Test fun typedOutputsMatchActualExampleValuesWithoutGuessing() {
        val answers = mapOf(
            "manual-values-output" to "5", "manual-conditions-output" to "short",
            "manual-functions-default" to "4", "manual-project-ceiling" to "5",
            "assisted-prompts-expected" to "2", "assisted-tests-count" to "1", "assisted-project-count" to "3",
            "harness-context-root" to "AGENTS.md", "harness-scope-id" to "I-02",
            "harness-observability-exit" to "1", "harness-loop-budget" to "2"
        )
        for ((id, answer) in answers) {
            assertTrue(id, exercise(id).check(" \r\n$answer\r\n "))
            assertFalse(id, exercise(id).check("expected: $answer"))
            assertFalse(id, exercise(id).check("a".repeat(513)))
        }
        assertFalse(exercise("manual-conditions-output").check("Short"))
    }

    @Test fun harnessEvidenceNeverTreatsPartialVerificationAsDone() {
        val track = tracks.single { it.id == "harness" }
        assertTrue(track.attribution?.fr?.contains("WalkingLab") == true)
        assertTrue(track.attribution?.en?.contains("MIT") == true)
        assertTrue(exercise("harness-graph-gate").check("wait"))
        assertFalse(exercise("harness-graph-gate").check("yes"))
        assertTrue(exercise("harness-loop-stop").check("stop"))
        assertFalse(exercise("harness-loop-stop").check("again"))
    }

    private fun exercise(id: String): LearningExercise = exercises.single { it.id == id }
}
