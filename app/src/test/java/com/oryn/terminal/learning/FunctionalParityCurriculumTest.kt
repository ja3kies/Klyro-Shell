package com.oryn.terminal.learning

import org.junit.Assert.*
import org.junit.Test

class FunctionalParityCurriculumTest {
    private val tracks = LearningCurriculum.tracks.associateBy { it.id }

    @Test fun bothCodingPathsTeachTheSameMethodWithIndependentProgressKeys() {
        val manual = tracks.getValue("manual").lessons.filter { "-parity-" in it.id }
        val assisted = tracks.getValue("assisted").lessons.filter { "-parity-" in it.id }
        assertEquals(4, manual.size)
        assertEquals(4, assisted.size)
        assertTrue(tracks.getValue("harness").lessons.none { "-parity-" in it.id })
        assertEquals(manual.map { it.id.removePrefix("manual-") }, assisted.map { it.id.removePrefix("assisted-") })
        assertEquals(8, (manual + assisted).map { it.id }.toSet().size)
        manual.zip(assisted).forEach { (left, right) ->
            assertEquals(left.title, right.title)
            assertEquals(left.explanation, right.explanation)
            assertEquals(left.example, right.example)
            assertEquals(left.exercises.map { it.prompt }, right.exercises.map { it.prompt })
        }
        assertTrue(manual.none { it.copyablePrompt != null })
        assertTrue(assisted.dropLast(1).none { it.copyablePrompt != null })
        val prompt = checkNotNull(assisted.last().copyablePrompt)
        assertTrue(prompt.fr.contains("[MON APP]"))
        assertTrue(prompt.en.contains("[MY APP]"))
        assertTrue(prompt.fr.contains("non vérifié sur appareil"))
        assertTrue(prompt.en.contains("Do not modify code"))
    }

    @Test fun competingEvidenceDoesNotTreatAnEmulatorCandidateAsShipped() {
        for (path in listOf("manual", "assisted")) {
            val evidence = tracks.getValue(path).lessons.single { it.id == "$path-parity-evidence" }
            val judgment = evidence.exercises.single { it.id == "$path-parity-evidence-conflict" }
            val installed = evidence.exercises.single { it.id == "$path-parity-evidence-status" }
            assertTrue(judgment.check("different"))
            assertFalse(judgment.check("shipped"))
            assertFalse(judgment.check("pixel"))
            assertTrue(installed.check("Absent"))
            assertTrue(installed.check("Missing"))
            assertFalse(installed.check("Livré"))
        }
    }
}
