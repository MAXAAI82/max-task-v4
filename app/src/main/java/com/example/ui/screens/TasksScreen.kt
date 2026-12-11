package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppSettings
import com.example.data.model.TaskItem
import com.example.data.model.TaskSubmission
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassStatusPill
import com.example.ui.components.GlassTextField
import com.example.ui.components.TelegramSearchBar
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.MaxTaskTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TelegramBlue

@Composable
fun TasksScreen(
    tasks: List<TaskItem>,
    submissions: List<TaskSubmission>,
    settings: AppSettings,
    actionBusy: Boolean,
    onSubmitTask: (TaskItem, String, String?) -> Unit
) {
    val colors = MaxTaskTheme.colors
    val context = LocalContext.current
    val categories = remember { listOf("ALL", "DAILY", "SOCIAL", "SPECIAL", "FEATURED") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var activeTaskForProof by remember { mutableStateOf<TaskItem?>(null) }

    val filteredTasks = remember(tasks, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        tasks.filter { task ->
            val matchesCategory = selectedCategory == "ALL" || task.category == selectedCategory
            val matchesQuery = q.isEmpty() ||
                task.title.lowercase().contains(q) ||
                task.description.lowercase().contains(q) ||
                task.instructions.lowercase().contains(q) ||
                task.category.lowercase().contains(q)
            matchesCategory && matchesQuery
        }
    }

    val submissionMap = remember(submissions) {
        submissions.associateBy { it.taskId }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tasks_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header", contentType = "header") {
            Column {
                Text(
                    text = "Task Missions",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = "Complete verified missions and submit proof to earn coins.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }

        // Telegram-Style Pill Search Bar
        item(key = "search_bar", contentType = "search") {
            TelegramSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search missions, tasks, or categories...",
                testTagName = "tasks_search_bar"
            )
        }

        if (!settings.tasksEnabled) {
            item(key = "tasks_disabled", contentType = "alert") {
                GlassCard(accentGlow = colors.statusNegativeFg) {
                    Text(
                        text = "Task submissions are temporarily paused by administrators.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.statusNegativeFg
                    )
                }
            }
        }

        // Category Filter Pills
        item(key = "category_chips", contentType = "chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories, key = { it }, contentType = { "chip" }) { cat ->
                    val selected = cat == selectedCategory
                    val label = when (cat) {
                        "ALL" -> "All (${tasks.size})"
                        "DAILY" -> "Daily"
                        "SOCIAL" -> "Social"
                        "SPECIAL" -> "Special"
                        "FEATURED" -> "Featured"
                        else -> cat
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) TelegramBlue else colors.cardSurface)
                            .border(
                                1.dp,
                                if (selected) TelegramBlue else colors.border,
                                RoundedCornerShape(50)
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                            .testTag("task_category_$cat")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) PureWhite else colors.textSecondary
                        )
                    }
                }
            }
        }

        if (filteredTasks.isEmpty()) {
            item(key = "empty_tasks", contentType = "empty") {
                GlassEmptyState(
                    icon = Icons.Rounded.TaskAlt,
                    title = if (searchQuery.isNotBlank()) "No Matching Missions" else "No Tasks in This Category",
                    message = if (searchQuery.isNotBlank()) {
                        "Try clearing your search filter to see all available missions."
                    } else {
                        "Switch categories or check back soon for new admin-published missions."
                    }
                )
            }
        } else {
            items(filteredTasks, key = { it.id }, contentType = { "task_card" }) { task ->
                val submission = submissionMap[task.id]
                val slotsFull = task.currentCompletions >= task.maxCompletions
                val taskIcon = when (task.category.uppercase()) {
                    "SOCIAL" -> Icons.Rounded.Public
                    "FEATURED" -> Icons.Rounded.Star
                    "SPECIAL" -> Icons.Rounded.Bolt
                    else -> Icons.Rounded.TaskAlt
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = if (task.category == "FEATURED" || task.category == "DAILY") TelegramBlue else BorderGrey
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentTint)
                                        .border(1.dp, colors.accentBorder, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = taskIcon,
                                        contentDescription = task.category,
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                GlassStatusPill(label = task.category, statusType = task.category)
                                if (submission != null) {
                                    GlassStatusPill(label = submission.status, statusType = submission.status)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.accentTint)
                                    .border(1.dp, colors.accentBorder, RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "+${task.rewardCoins} Coins",
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = colors.accent
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )

                        Spacer(Modifier.height(10.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.subtleSurface)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = "INSTRUCTIONS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.accent
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = task.instructions,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = "Completions: ${task.currentCompletions} / ${task.maxCompletions}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )

                        if (submission != null) {
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.inputSurface)
                                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                    .padding(10.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "Submitted Proof: ${submission.proofText}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                    if (!submission.adminNote.isNullOrBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Admin Note: ${submission.adminNote}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.accent
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val actionUrl = task.actionUrl
                            if (!actionUrl.isNullOrBlank() &&
                                (actionUrl.startsWith("https://") || actionUrl.startsWith("http://"))
                            ) {
                                GlassSecondaryButton(
                                    text = "Open Link",
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    accentColor = colors.textPrimary,
                                    testTagName = "open_task_link_${task.id}",
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(actionUrl)))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            GlassPrimaryButton(
                                text = when {
                                    submission != null -> "Submitted (${submission.status})"
                                    slotsFull -> "Limit Reached"
                                    else -> "Complete & Submit Proof"
                                },
                                icon = if (submission != null) Icons.Rounded.CheckCircle else Icons.Rounded.Send,
                                enabled = submission == null && !slotsFull && settings.tasksEnabled && !actionBusy,
                                pillShape = true,
                                testTagName = "complete_task_${task.id}",
                                onClick = { activeTaskForProof = task },
                                modifier = Modifier.weight(1.4f)
                            )
                        }
                    }
                }
            }
        }
    }

    activeTaskForProof?.let { task ->
        SubmitTaskProofDialog(
            task = task,
            busy = actionBusy,
            onDismiss = { activeTaskForProof = null },
            onSubmit = { proofText, proofUrl ->
                onSubmitTask(task, proofText, proofUrl)
                activeTaskForProof = null
            }
        )
    }
}

@Composable
private fun SubmitTaskProofDialog(
    task: TaskItem,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String?) -> Unit
) {
    val colors = MaxTaskTheme.colors
    var proofText by remember { mutableStateOf("") }
    var proofUrl by remember { mutableStateOf("") }
    var selectedImageLabel by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker (Google Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedImageLabel = uri.lastPathSegment ?: "screenshot_attached"
            if (proofUrl.isBlank()) {
                proofUrl = "photo_picker:${selectedImageLabel}"
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Column {
                Text(
                    "Submit Task Proof",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    "${task.title} (+${task.rewardCoins} coins)",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accent
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassTextField(
                    value = proofText,
                    onValueChange = { proofText = it },
                    label = "Proof Details (username, handle, notes)",
                    placeholder = "Describe your completed action (min 3 chars)",
                    singleLine = false,
                    maxLines = 4,
                    testTagName = "proof_text_input"
                )
                GlassTextField(
                    value = proofUrl,
                    onValueChange = { proofUrl = it },
                    label = "Optional Proof Link (https://...)",
                    placeholder = "https://...",
                    testTagName = "proof_url_input"
                )
                GlassSecondaryButton(
                    text = if (selectedImageLabel != null) "Attached: $selectedImageLabel" else "Attach Proof Screenshot (Photo Picker)",
                    icon = Icons.Rounded.AddPhotoAlternate,
                    accentColor = TelegramBlue,
                    testTagName = "attach_proof_photo_button",
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Duplicate proofs are automatically fingerprinted and rejected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = proofText.trim().length >= 3 && !busy,
                onClick = {
                    onSubmit(proofText.trim(), proofUrl.trim().takeIf { it.isNotBlank() })
                },
                modifier = Modifier.testTag("confirm_submit_proof_button")
            ) {
                Text("Submit Proof", color = colors.accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}
