package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.AdaptiveAgentUiState
import com.example.engine.AgentRunSnapshot
import com.example.engine.AgentStep
import com.example.engine.AgentStepStatus
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyInfo

@Composable
fun AdaptiveAgentStudioScreen(
    state: AdaptiveAgentUiState,
    onRunGoal: (String) -> Unit,
    onToggleAutoPilot: (Boolean) -> Unit,
    onConfirmPendingPlan: () -> Unit,
    onCancelPendingPlan: () -> Unit,
    onGiveFeedback: (runId: String, helpful: Boolean, note: String) -> Unit,
    onAddLesson: (String) -> Unit,
    onDeleteLesson: (String) -> Unit,
    onClearMemory: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var goalInput by remember { mutableStateOf("") }
    var showFeedbackDialog by remember { mutableStateOf<String?>(null) }
    var showAddLessonDialog by remember { mutableStateOf(false) }

    val presets = listOf(
        "Check phone health and summarize battery & storage",
        "Prepare my phone for a 30 min focus session",
        "Research latest AI breakthroughs and explain briefly",
        "Search my local data pack and summarize"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("adaptive_agent_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Adaptive AI Agent",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            StatusPill(label = "Self-Adapting", accentColor = SkyInfo)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "intro_card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SkyInfo.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Psychology, contentDescription = null, tint = SkyInfo, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Autonomous Decision-Making Agent",
                                style = MaterialTheme.typography.titleSmall,
                                color = PureWhite
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Plans multi-step actions, runs tools autonomously, learns from every run and your feedback, and adapts future decisions on-the-fly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Autonomous Auto-Pilot", style = MaterialTheme.typography.labelLarge, color = PureWhite)
                                Text(
                                    text = if (state.autoPilot) "Minimal oversight: executes safe steps automatically" else "Asks confirmation before hardware/app steps",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.autoPilot,
                                onCheckedChange = onToggleAutoPilot,
                                colors = SwitchDefaults.colors(checkedThumbColor = PureBlack, checkedTrackColor = SkyInfo),
                                modifier = Modifier.testTag("agent_autopilot_switch")
                            )
                        }
                    }
                }
            }

            item(key = "goal_input_card") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = goalInput,
                        onValueChange = { goalInput = it },
                        label = { Text("Give your autonomous agent a goal") },
                        placeholder = { Text("e.g., Check phone health and start a 25 min focus timer") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("adaptive_agent_goal_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = goalInput == preset,
                                onClick = { goalInput = preset },
                                label = { Text(preset.take(32) + if (preset.length > 32) "…" else "") }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (goalInput.isNotBlank()) onRunGoal(goalInput.trim())
                        },
                        enabled = goalInput.isNotBlank() && state.activeRun?.isRunning != true,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("run_adaptive_agent_button")
                    ) {
                        if (state.activeRun?.isRunning == true) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = PureBlack)
                            Spacer(Modifier.width(8.dp))
                            Text("Thinking & Executing…")
                        } else {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Launch Autonomous Agent")
                        }
                    }
                }
            }

            state.activeRun?.let { run ->
                item(key = "active_run_${run.id}") {
                    AgentRunCard(
                        run = run,
                        onConfirm = onConfirmPendingPlan,
                        onCancel = onCancelPendingPlan,
                        onHelpful = { onGiveFeedback(run.id, true, "") },
                        onAdjust = { showFeedbackDialog = run.id }
                    )
                }
            }

            // Adaptive Experience Memory
            item(key = "memory_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Adaptive Memory (${state.memoryLessons.size} learned)",
                        style = MaterialTheme.typography.titleSmall,
                        color = GoldAccent,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { showAddLessonDialog = true },
                        modifier = Modifier.testTag("agent_add_lesson_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = GoldAccent)
                        Spacer(Modifier.width(4.dp))
                        Text("Teach", color = GoldAccent)
                    }
                    if (state.memoryLessons.isNotEmpty()) {
                        IconButton(
                            onClick = onClearMemory,
                            modifier = Modifier.testTag("agent_clear_memory_button")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Memory", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (state.memoryLessons.isEmpty()) {
                item(key = "memory_empty") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No learned lessons yet. Run goals or give 👍 / 👎 feedback—the agent automatically stores experience here and adapts future plans.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(state.memoryLessons, key = { it.id }) { lesson ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lesson.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${lesson.source} • ${(lesson.confidence * 100).toInt()}% confidence • used ${lesson.usesCount}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldAccent
                                )
                            }
                            IconButton(
                                onClick = { onDeleteLesson(lesson.id) },
                                modifier = Modifier.testTag("delete_lesson_${lesson.id}")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove Lesson", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            if (state.toolScores.isNotEmpty()) {
                item(key = "tool_scores") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Learned Tool Reliability",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldReady
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.toolScores.sortedByDescending { it.reliability }.forEach { score ->
                                StatusPill(
                                    label = "${score.toolName.replace('_', ' ')} ${(score.reliability * 100).toInt()}%",
                                    accentColor = if (score.reliability >= 0.7f) EmeraldReady else GoldAccent
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    showFeedbackDialog?.let { runId ->
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFeedbackDialog = null },
            title = { Text("Teach the Agent") },
            text = {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("What should it do differently next time?") },
                    placeholder = { Text("e.g., Give shorter answers in Hinglish") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("agent_feedback_note_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onGiveFeedback(runId, false, note.trim())
                        showFeedbackDialog = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                    modifier = Modifier.testTag("agent_submit_feedback_button")
                ) {
                    Text("Save & Adapt")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFeedbackDialog = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAddLessonDialog) {
        var lessonText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddLessonDialog = false },
            title = { Text("Add Experience Lesson") },
            text = {
                OutlinedTextField(
                    value = lessonText,
                    onValueChange = { lessonText = it },
                    label = { Text("Preference or rule to remember") },
                    placeholder = { Text("e.g., Always check battery before starting long timers") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("agent_teach_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (lessonText.isNotBlank()) onAddLesson(lessonText.trim())
                        showAddLessonDialog = false
                    },
                    enabled = lessonText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                    modifier = Modifier.testTag("agent_save_lesson_button")
                ) {
                    Text("Save Lesson")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddLessonDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AgentRunCard(
    run: AgentRunSnapshot,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onHelpful: () -> Unit,
    onAdjust: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = PureBlack,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (run.isRunning) SkyInfo else EmeraldReady.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusPill(
                    label = if (run.usedCloudPlanner) "GEMINI PLANNER" else "ADAPTIVE LOCAL",
                    accentColor = if (run.usedCloudPlanner) SkyInfo else GoldAccent
                )
                Text(run.timestampLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = "Goal: ${run.goal}",
                style = MaterialTheme.typography.titleSmall,
                color = PureWhite
            )

            run.steps.forEachIndexed { idx, step ->
                AgentStepRow(index = idx + 1, step = step)
            }

            if (run.awaitingConfirmation) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("agent_confirm_plan_button")
                    ) {
                        Text("Approve & Run")
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).testTag("agent_cancel_plan_button")
                    ) {
                        Text("Skip")
                    }
                }
            }

            if (!run.error.isNullOrBlank()) {
                Text(run.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            if (run.finalAnswer.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Autonomous Synthesis", style = MaterialTheme.typography.labelSmall, color = EmeraldReady)
                        Spacer(Modifier.height(4.dp))
                        Text(run.finalAnswer, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                        if (run.learnedLesson.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Learned: ${run.learnedLesson}",
                                style = MaterialTheme.typography.bodySmall,
                                color = GoldAccent
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (run.feedbackGiven == 0) "Adapt from this run:" else if (run.feedbackGiven > 0) "Reinforced!" else "Feedback saved!",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onHelpful,
                        enabled = run.feedbackGiven == 0,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("agent_thumbs_up_button")
                    ) {
                        Icon(Icons.Default.ThumbUp, contentDescription = "Helpful", modifier = Modifier.size(16.dp), tint = EmeraldReady)
                        Spacer(Modifier.width(4.dp))
                        Text("Good")
                    }
                    OutlinedButton(
                        onClick = onAdjust,
                        enabled = run.feedbackGiven == 0,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("agent_thumbs_down_button")
                    ) {
                        Icon(Icons.Default.ThumbDown, contentDescription = "Adjust", modifier = Modifier.size(16.dp), tint = GoldAccent)
                        Spacer(Modifier.width(4.dp))
                        Text("Adapt")
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentStepRow(index: Int, step: AgentStep) {
    val tint = when (step.status) {
        AgentStepStatus.DONE -> EmeraldReady
        AgentStepStatus.RUNNING -> SkyInfo
        AgentStepStatus.FAILED -> MaterialTheme.colorScheme.error
        AgentStepStatus.SKIPPED -> MaterialTheme.colorScheme.onSurfaceVariant
        AgentStepStatus.PENDING -> GoldAccent
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            when (step.status) {
                AgentStepStatus.RUNNING -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = SkyInfo)
                AgentStepStatus.DONE -> Icon(Icons.Default.CheckCircle, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                AgentStepStatus.FAILED -> Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                else -> Text("$index.", style = MaterialTheme.typography.labelMedium, color = tint)
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = step.tool.label + if (step.parameter.isNotBlank()) " • ${step.parameter}" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = PureWhite
                )
                Text(
                    text = step.rationale,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (step.observation.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = step.observation,
                        style = MaterialTheme.typography.bodySmall,
                        color = tint
                    )
                }
            }
        }
    }
}
