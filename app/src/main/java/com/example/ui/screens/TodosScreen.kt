package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.TodoCategory
import com.example.model.TodoTask
import com.example.ui.components.StudioColorPickerDialog
import com.example.ui.theme.InkColorSwatches
import com.example.viewmodel.UiState

private enum class TodoFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    COMPLETED("Completed ✔️")
}

private data class ResolvedCategory(
    val name: String,
    val colorHex: Long,
    val customId: String? = null
)

private val DefaultCategories = listOf(
    ResolvedCategory("Personal", 0xFF1E56D9L),
    ResolvedCategory("Work", 0xFF4338CAL),
    ResolvedCategory("Ideas", 0xFF1C7C54L),
    ResolvedCategory("Urgent", 0xFFD94E34L)
)

@Composable
fun TodosScreen(
    todosState: UiState<List<TodoTask>>,
    onAddTodo: (title: String, note: String?, category: String) -> Unit,
    onToggleTodo: (TodoTask) -> Unit,
    onDeleteTodo: (String) -> Unit,
    todoCategoriesState: UiState<List<TodoCategory>> = UiState.Success(emptyList()),
    onCreateCategory: (name: String, colorHex: Long) -> Unit = { _, _ -> },
    onDeleteCategory: (String) -> Unit = {},
    onChangeTodoCategory: (TodoTask, String) -> Unit = { _, _ -> }
) {
    var titleInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Personal") }
    var selectedFilter by remember { mutableStateOf(TodoFilter.ALL) }
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }
    var showCreateCategoryDialog by remember { mutableStateOf(false) }

    val customCategories = (todoCategoriesState as? UiState.Success)?.data.orEmpty()
    val allTodosForCats = (todosState as? UiState.Success)?.data.orEmpty()

    val resolvedCategories = remember(customCategories, allTodosForCats) {
        val byLowerName = LinkedHashMap<String, ResolvedCategory>()
        DefaultCategories.forEach { byLowerName[it.name.lowercase()] = it }
        customCategories.forEach { custom ->
            val key = custom.name.trim().lowercase()
            if (key.isNotEmpty()) {
                byLowerName[key] = ResolvedCategory(
                    name = custom.name.trim(),
                    colorHex = custom.colorHex,
                    customId = custom.id
                )
            }
        }
        allTodosForCats.forEach { todo ->
            val key = todo.category.trim().lowercase()
            if (key.isNotEmpty() && key !in byLowerName) {
                byLowerName[key] = ResolvedCategory(
                    name = todo.category.trim(),
                    colorHex = 0xFF0284C7L,
                    customId = null
                )
            }
        }
        byLowerName.values.toList()
    }

    val categoryColorMap = remember(resolvedCategories) {
        resolvedCategories.associate { it.name.lowercase() to Color(it.colorHex) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        // Quick Add Task Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it.take(300) },
                    label = { Text("New to-do task") },
                    placeholder = { Text("e.g., Send project diagram to team") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("todo_title_input")
                )

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it.take(500) },
                    label = { Text("Optional details") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("todo_note_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    resolvedCategories.forEach { cat ->
                        val catColor = Color(cat.colorHex)
                        FilterChip(
                            selected = selectedCategory.equals(cat.name, ignoreCase = true),
                            onClick = { selectedCategory = cat.name },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(catColor)
                                )
                            },
                            trailingIcon = if (cat.customId != null) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Delete custom category ${cat.name}",
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                if (selectedCategory.equals(cat.name, ignoreCase = true)) {
                                                    selectedCategory = "Personal"
                                                }
                                                if (selectedCategoryFilter.equals(cat.name, ignoreCase = true)) {
                                                    selectedCategoryFilter = null
                                                }
                                                onDeleteCategory(cat.customId)
                                            }
                                            .testTag("delete_category_${cat.customId}")
                                    )
                                }
                            } else {
                                null
                            },
                            label = { Text(cat.name) },
                            modifier = Modifier.testTag("select_category_${cat.name.lowercase().replace(' ', '_')}")
                        )
                    }

                    AssistChip(
                        onClick = { showCreateCategoryDialog = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("New Category") },
                        modifier = Modifier.testTag("add_custom_category_chip")
                    )
                }

                Button(
                    onClick = {
                        if (titleInput.isNotBlank()) {
                            onAddTodo(titleInput, noteInput.takeIf { it.isNotBlank() }, selectedCategory)
                            titleInput = ""
                            noteInput = ""
                        }
                    },
                    enabled = titleInput.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_todo_button")
                ) {
                    Icon(Icons.Default.AddTask, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add Task")
                }
            }
        }

        when (todosState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = todosState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            is UiState.Success -> {
                val allTodos = todosState.data
                val doneCount = allTodos.count { it.completed }
                val progress = if (allTodos.isEmpty()) 0f else doneCount.toFloat() / allTodos.size.toFloat()

                if (allTodos.isNotEmpty()) {
                    // Progress & Filters
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$doneCount of ${allTodos.size} crossed off (kept in list)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = MaterialTheme.colorScheme.tertiary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TodoFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    label = { Text(filter.label) }
                                )
                            }
                        }

                        // Category Filter Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedCategoryFilter == null,
                                onClick = { selectedCategoryFilter = null },
                                label = { Text("All Categories") },
                                modifier = Modifier.testTag("filter_category_all")
                            )
                            resolvedCategories.forEach { cat ->
                                val countForCat = allTodos.count { it.category.equals(cat.name, ignoreCase = true) }
                                if (countForCat > 0 || cat.customId != null) {
                                    FilterChip(
                                        selected = selectedCategoryFilter.equals(cat.name, ignoreCase = true),
                                        onClick = {
                                            selectedCategoryFilter = if (selectedCategoryFilter.equals(cat.name, ignoreCase = true)) {
                                                null
                                            } else {
                                                cat.name
                                            }
                                        },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(cat.colorHex))
                                            )
                                        },
                                        label = {
                                            Text(
                                                if (countForCat > 0) "${cat.name} ($countForCat)" else cat.name
                                            )
                                        },
                                        modifier = Modifier.testTag("filter_category_${cat.name.lowercase().replace(' ', '_')}")
                                    )
                                }
                            }
                        }
                    }
                }

                val filtered = remember(allTodos, selectedFilter, selectedCategoryFilter) {
                    val statusFiltered = when (selectedFilter) {
                        TodoFilter.ALL -> allTodos
                        TodoFilter.PENDING -> allTodos.filter { !it.completed }
                        TodoFilter.COMPLETED -> allTodos.filter { it.completed }
                    }
                    val catFilter = selectedCategoryFilter
                    if (catFilter == null) {
                        statusFiltered
                    } else {
                        statusFiltered.filter { it.category.equals(catFilter, ignoreCase = true) }
                    }
                }

                if (allTodos.isEmpty()) {
                    EmptyStudioState(
                        icon = Icons.Default.CheckBox,
                        title = stringResource(R.string.tasks_empty_title),
                        subtitle = stringResource(R.string.tasks_empty_subtitle),
                        actionLabel = "New Category",
                        onAction = { showCreateCategoryDialog = true }
                    )
                } else if (filtered.isEmpty()) {
                    EmptyStudioState(
                        icon = Icons.Default.CheckBox,
                        title = "No matching tasks",
                        subtitle = "Clear the status or category filter to view your other tasks.",
                        actionLabel = "Show All Tasks",
                        onAction = {
                            selectedFilter = TodoFilter.ALL
                            selectedCategoryFilter = null
                        }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { task ->
                            val badgeColor = categoryColorMap[task.category.lowercase()]
                                ?: MaterialTheme.colorScheme.primary
                            StrikethroughTodoCard(
                                task = task,
                                categoryColor = badgeColor,
                                allCategories = resolvedCategories,
                                onToggle = { onToggleTodo(task) },
                                onChangeCategory = { newCategory -> onChangeTodoCategory(task, newCategory) },
                                onCreateCategoryRequest = { showCreateCategoryDialog = true },
                                onDelete = { onDeleteTodo(task.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateCategoryDialog) {
        CreateCustomCategoryDialog(
            existingNames = resolvedCategories.map { it.name },
            onDismiss = { showCreateCategoryDialog = false },
            onCreate = { name, colorHex ->
                onCreateCategory(name, colorHex)
                selectedCategory = name
                showCreateCategoryDialog = false
            }
        )
    }
}

@Composable
private fun CreateCustomCategoryDialog(
    existingNames: List<String>,
    onDismiss: () -> Unit,
    onCreate: (name: String, colorHex: Long) -> Unit
) {
    var nameInput by remember { mutableStateOf("") }
    var chosenColorHex by remember { mutableLongStateOf(InkColorSwatches.first { it.name == "Teal" }.colorHex) }
    var showCustomColorPicker by remember { mutableStateOf(false) }

    val trimmed = nameInput.trim()
    val duplicate = trimmed.isNotEmpty() && existingNames.any { it.equals(trimmed, ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Custom Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(40) },
                    label = { Text("Category name") },
                    placeholder = { Text("e.g., Design Sprint, Groceries, Fitness") },
                    singleLine = true,
                    isError = duplicate,
                    supportingText = if (duplicate) {
                        { Text("A category with this name already exists.") }
                    } else null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_category_name_input")
                )

                Text(
                    text = "Category Color",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InkColorSwatches.take(10).forEach { swatch ->
                        val selected = chosenColorHex == swatch.colorHex
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatch.color)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { chosenColorHex = swatch.colorHex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = swatch.name,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    AssistChip(
                        onClick = { showCustomColorPicker = true },
                        leadingIcon = {
                            Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Custom") },
                        modifier = Modifier.testTag("custom_category_color_picker_button")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(trimmed, chosenColorHex) },
                enabled = trimmed.isNotEmpty() && !duplicate,
                modifier = Modifier.testTag("save_custom_category_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (showCustomColorPicker) {
        StudioColorPickerDialog(
            title = "Category Color",
            initialColorHex = chosenColorHex,
            isHighlightMode = false,
            onDismiss = { showCustomColorPicker = false },
            onColorSelected = { hex ->
                chosenColorHex = hex
                showCustomColorPicker = false
            }
        )
    }
}

@Composable
private fun StrikethroughTodoCard(
    task: TodoTask,
    categoryColor: Color,
    allCategories: List<ResolvedCategory>,
    onToggle: () -> Unit,
    onChangeCategory: (String) -> Unit,
    onCreateCategoryRequest: () -> Unit,
    onDelete: () -> Unit
) {
    val boxFill by animateColorAsState(
        targetValue = if (task.completed) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface,
        animationSpec = spring(),
        label = "todo_box_fill"
    )
    val boxBorder by animateColorAsState(
        targetValue = if (task.completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
        animationSpec = spring(),
        label = "todo_box_border"
    )

    var showCategoryMenu by remember { mutableStateOf(false) }

    val strikeDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
    val rowAlpha = if (task.completed) 0.62f else 1f

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (task.completed) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .testTag("todo_row_${task.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Empty box on tap converts to ✔️ (minimum 48dp touch target)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clickable(role = Role.Checkbox, onClick = onToggle)
                    .semantics {
                        contentDescription = if (task.completed) {
                            "Completed task ${task.title}, tap to uncheck"
                        } else {
                            "Pending task ${task.title}, tap empty box to mark complete"
                        }
                    }
                    .testTag("todo_checkbox_${task.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(boxFill)
                        .border(2.dp, boxBorder, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (task.completed) {
                        Text(
                            text = "✔️",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            // Whole line gets cancelled (LineThrough) when completed, NOT deleted
            Column(
                modifier = Modifier
                    .weight(1f)
                    .alpha(rowAlpha),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = strikeDecoration
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (!task.note.isNullOrBlank()) {
                    Text(
                        text = task.note,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDecoration = strikeDecoration
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    Surface(
                        color = categoryColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, categoryColor.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showCategoryMenu = true }
                            .semantics {
                                contentDescription = "Category ${task.category}, tap to reassign category"
                            }
                            .testTag("todo_category_badge_${task.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(categoryColor)
                            )
                            Text(
                                text = task.category,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    textDecoration = strikeDecoration,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = categoryColor
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = categoryColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showCategoryMenu,
                        onDismissRequest = { showCategoryMenu = false }
                    ) {
                        allCategories.forEach { cat ->
                            val isCurrent = task.category.equals(cat.name, ignoreCase = true)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = cat.name,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(cat.colorHex))
                                    )
                                },
                                trailingIcon = if (isCurrent) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Assigned",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    showCategoryMenu = false
                                    onChangeCategory(cat.name)
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("New Category…") },
                            leadingIcon = {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                showCategoryMenu = false
                                onCreateCategoryRequest()
                            }
                        )
                    }
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_todo_${task.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete task permanently",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
