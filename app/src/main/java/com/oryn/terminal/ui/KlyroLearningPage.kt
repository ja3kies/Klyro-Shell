package com.oryn.terminal.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import com.oryn.terminal.R
import com.oryn.terminal.learning.LearningCurriculum
import com.oryn.terminal.learning.LearningLesson
import com.oryn.terminal.learning.LearningText

@Composable
internal fun KlyroLearningPage(onBack: () -> Unit, preferenceFile: String = "klyro_learning") {
    val context = LocalContext.current
    val french = LocalConfiguration.current.locales[0].language == "fr"
    val ui = LocalKlyroColors.current
    val preferences = remember(context, preferenceFile) { context.getSharedPreferences(preferenceFile, Context.MODE_PRIVATE) }
    var finished by remember(preferences) {
        mutableStateOf(preferences.getStringSet("completed", emptySet()).orEmpty().toSet())
    }

    var trackId by rememberSaveable { mutableStateOf<String?>(null) }
    var lessonId by rememberSaveable { mutableStateOf<String?>(null) }
    val tracks = LearningCurriculum.tracks
    val track = tracks.firstOrNull { it.id == trackId }
    val lesson = track?.lessons?.firstOrNull { it.id == lessonId }
    val scroll = rememberScrollState()

    fun back() {
        when {
            lessonId != null -> lessonId = null
            trackId != null -> trackId = null
            else -> onBack()
        }
    }

    BackHandler { back() }
    LaunchedEffect(trackId, lessonId) { scroll.scrollTo(0) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = KlyroUiMetrics.sheetContentWidth).fillMaxSize()
                .padding(horizontal = KlyroUiMetrics.sheetGutter),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
            ) {
                IconButton(onClick = ::back, modifier = Modifier.size(KlyroUiMetrics.minTouch)) {
                    Icon(painterResource(R.drawable.hugeicons_arrow_left_01),
                        stringResource(R.string.learn_back), tint = ui.foreground)
                }
                KlyroSheetTitle(lesson?.title?.inFrench(french) ?: track?.title?.inFrench(french)
                    ?: stringResource(R.string.learn_title), modifier = Modifier.weight(1f).testTag("learning-title"))
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll).padding(bottom = KlyroUiMetrics.spaceLg),
                verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
            ) {
                when {
                    lesson != null && track != null -> {
                        val storedStep = preferences.getInt("step:${lesson.id}", 0)
                        LearningLessonContent(
                            lesson = lesson,
                            french = french,
                            initialStep = storedStep,
                            onStep = { step -> preferences.edit().putInt("step:${lesson.id}", step).apply() },
                            onFinish = {
                                finished = finished + lesson.id
                                preferences.edit().putStringSet("completed", finished.toSet())
                                    .remove("step:${lesson.id}").apply()
                            },
                            onNext = track.lessons.getOrNull(track.lessons.indexOf(lesson) + 1)?.let { next ->
                                { lessonId = next.id }
                            },
                            resetScroll = { scroll.scrollTo(0) }
                        )
                    }
                    track != null -> {
                        Text(track.description.inFrench(french), color = ui.muted, style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.learn_done_total,
                            track.lessons.count { it.id in finished }, track.lessons.size),
                            color = ui.foreground, style = MaterialTheme.typography.bodySmall)
                        track.lessons.forEach { item ->
                            val detail = listOfNotNull(
                                item.level.label.inFrench(french),
                                when {
                                    item.id in finished -> stringResource(R.string.learn_completed)
                                    preferences.getInt("step:${item.id}", 0) > 0 -> stringResource(R.string.learn_resume)
                                    else -> null
                                }
                            ).joinToString(" · ")
                            LearningActionCard(item.title.inFrench(french), detail,
                                modifier = Modifier.testTag("learning-lesson-${item.id}"), onClick = { lessonId = item.id })
                        }
                        track.attribution?.let {
                            Text(it.inFrench(french), color = ui.muted,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.testTag("learning-source"))
                        }
                    }
                    else -> {
                        Text(stringResource(R.string.learn_intro), color = ui.muted, style = MaterialTheme.typography.bodyMedium)
                        tracks.forEach { item ->
                            LearningActionCard(item.title.inFrench(french), item.description.inFrench(french),
                                modifier = Modifier.testTag("learning-track-${item.id}"), onClick = { trackId = item.id })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LearningActionCard(title: String, description: String, modifier: Modifier, onClick: () -> Unit) {
    val ui = LocalKlyroColors.current
    Surface(color = ui.tile, shape = RoundedCornerShape(KlyroUiMetrics.cardCorner),
        modifier = modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
            .clickable(role = Role.Button, onClick = onClick)) {
        Row(
            Modifier.padding(KlyroUiMetrics.cardPadding), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceMd)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = ui.foreground)
                Text(description, style = MaterialTheme.typography.bodySmall, color = ui.muted)
            }
            Icon(painterResource(R.drawable.hugeicons_chevron_right), null, tint = ui.muted,
                modifier = Modifier.size(KlyroUiMetrics.glyphSmall))
        }
    }
}

@Composable
private fun LearningLessonContent(
    lesson: LearningLesson, french: Boolean, initialStep: Int,
    onStep: (Int) -> Unit, onFinish: () -> Unit, onNext: (() -> Unit)?, resetScroll: suspend () -> Unit
) {
    val ui = LocalKlyroColors.current
    val focus = LocalFocusManager.current
    val size = lesson.exercises.size
    var index by rememberSaveable(lesson.id) { mutableIntStateOf(initialStep.coerceIn(0, size - 1)) }
    var complete by rememberSaveable(lesson.id) { mutableStateOf(false) }
    var answer by rememberSaveable(lesson.id, index) { mutableStateOf("") }
    var checked by rememberSaveable(lesson.id, index) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(index, complete) { resetScroll() }

    if (complete) {
        Text(stringResource(R.string.learn_completed), style = MaterialTheme.typography.titleMedium, color = ui.readyInk,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Text(lesson.explanation.inFrench(french), style = MaterialTheme.typography.bodyMedium, color = ui.foreground)
        lesson.copyablePrompt?.let { LearningCopyablePrompt(it, french) }
        if (onNext != null) LearningPrimary(R.string.learn_next, onClick = onNext)
        KlyroSecondaryButton(onClick = {
            checked = null
            answer = ""
            index = 0
            onStep(0)
            complete = false
        }, accentAction = false, modifier = Modifier.heightIn(min = KlyroUiMetrics.minTouch)) {
            Text(stringResource(R.string.learn_replay))
        }
        return
    }

    val exercise = lesson.exercises[index]
    fun verify() {
        if (answer.isBlank() || checked == true) return
        focus.clearFocus()
        checked = exercise.check(answer)
    }

    Text(stringResource(R.string.learn_part, index + 1, size),
        color = ui.muted, style = MaterialTheme.typography.bodySmall)
    LinearProgressIndicator(progress = { (index + (if (checked == true) 1 else 0)).toFloat() / size },
        modifier = Modifier.fillMaxWidth(), color = ui.accent, trackColor = ui.tile)
    Text(lesson.explanation.inFrench(french), color = ui.foreground, style = MaterialTheme.typography.bodyMedium)
    Surface(color = ui.tile, shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)) {
        Column(Modifier.fillMaxWidth().padding(KlyroUiMetrics.cardPadding),
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
            Text(stringResource(R.string.learn_example), color = ui.muted, style = MaterialTheme.typography.labelLarge)
            SelectionContainer {
                Text(lesson.example.inFrench(french), color = ui.foreground, fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.horizontalScroll(rememberScrollState()))
            }
        }
    }
    lesson.copyablePrompt?.let { LearningCopyablePrompt(it, french) }
    Text(exercise.prompt.inFrench(french), color = ui.foreground, style = MaterialTheme.typography.titleMedium)
    if (exercise.choices.isNotEmpty()) {
        Column(Modifier.selectableGroup()) {
            exercise.choices.forEach { choice ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch)
                        .testTag("learning-choice-${choice.id}")
                        .selectable(selected = answer == choice.id, enabled = checked != true, role = Role.RadioButton) {
                            answer = choice.id
                            checked = null
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceSm)
                ) {
                    RadioButton(selected = answer == choice.id, onClick = null, enabled = checked != true)
                    Text(choice.label.inFrench(french), color = ui.foreground, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    } else {
        OutlinedTextField(
            shape = KlyroUiMetrics.inputFieldShape,
            value = answer, onValueChange = { answer = it.take(500); checked = null },
            modifier = Modifier.fillMaxWidth().testTag("learning-answer"), enabled = checked != true,
            singleLine = true, label = { Text(stringResource(R.string.learn_answer)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { verify() })
        )
        Text(stringResource(R.string.learn_offline), color = ui.muted, style = MaterialTheme.typography.bodySmall)
    }
    checked?.let { correct ->
        Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(KlyroUiMetrics.spaceXs)) {
            Text(stringResource(if (correct) R.string.learn_correct else R.string.learn_retry),
                color = if (correct) ui.readyInk else ui.danger, style = MaterialTheme.typography.titleSmall)
            Text(exercise.feedback.inFrench(french), color = ui.foreground, style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (checked == true) {
        LearningPrimary(if (index + 1 == size) R.string.learn_finish else R.string.learn_continue) {
            if (index + 1 == size) {
                complete = true
                onFinish()
            } else {
                index++
                onStep(index)
            }
        }
    } else LearningPrimary(R.string.learn_verify, enabled = answer.isNotBlank(), onClick = ::verify)
}

/** Explicit local clipboard handoff. No editor, terminal, browser or AI is launched. */
@Composable
private fun LearningCopyablePrompt(prompt: LearningText, french: Boolean) {
    val context = LocalContext.current
    val ui = LocalKlyroColors.current
    val label = stringResource(R.string.learn_parity_prompt)
    val literal = prompt.inFrench(french)
    var expanded by rememberSaveable { mutableStateOf(false) }
    var copied by remember { mutableStateOf<Boolean?>(null) }
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("learning-parity-prompt"),
        color = ui.tile, shape = RoundedCornerShape(KlyroUiMetrics.cardCorner)
    ) {
        Column(Modifier.fillMaxWidth().padding(KlyroUiMetrics.spaceSm)) {
            KlyroSettingsControl(
                title = label, summary = stringResource(R.string.learn_parity_prompt_hint),
                expanded = expanded
            ) { expanded = !expanded }
            if (expanded) SelectionContainer {
                Text(literal, Modifier.padding(KlyroUiMetrics.spaceSm).testTag("learning-parity-prompt-text"),
                    color = ui.foreground, style = MaterialTheme.typography.bodyMedium)
            }
            KlyroSecondaryButton(
                onClick = {
                    copied = runCatching {
                        val clipboard = checkNotNull(context.getSystemService(ClipboardManager::class.java))
                        clipboard.setPrimaryClip(ClipData.newPlainText(label, literal))
                    }.isSuccess
                },
                modifier = Modifier.testTag("learning-copy-parity-prompt"),
                accentAction = false
            ) { Text(stringResource(R.string.learn_parity_prompt_copy)) }
            copied?.let { result ->
                Text(stringResource(if (result) R.string.learn_parity_prompt_copied else R.string.learn_parity_prompt_copy_failed),
                    Modifier.padding(KlyroUiMetrics.spaceXs).semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (result) ui.readyInk else ui.danger, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun LearningPrimary(label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    val ui = LocalKlyroColors.current
    Button(onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = KlyroUiMetrics.minTouch),
        shape = RoundedCornerShape(KlyroUiMetrics.controlCorner),
        colors = ButtonDefaults.buttonColors(containerColor = ui.accent, contentColor = ui.onAccent)) {
        Text(stringResource(label))
    }
}
