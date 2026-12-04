package ru.university.lab7

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

private val lightColors = lightColorScheme(
    primary = Color(0xFF315C51),
    background = Color(0xFFF7FAF6),
    surface = Color(0xFFF7FAF6)
)

private val darkColors = darkColorScheme(
    primary = Color(0xFFA6D4C1),
    background = Color(0xFF111A17),
    surface = Color(0xFF111A17)
)

private enum class Section(val title: String, val icon: String) {
    Tasks("Задачи", "✓"),
    Posts("Публикации", "≡"),
    Settings("Настройки", "⚙")
}

@Composable
internal fun Lab7App(repository: () -> Repository) {
    val model = viewModel { LabViewModel(repository()) }
    val state by model.state.collectAsState()
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val section = Section.entries[selected]

    MaterialTheme(colorScheme = if (state.settings.darkTheme) darkColors else lightColors) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                NavigationBar {
                    Section.entries.forEach { item ->
                        NavigationBarItem(
                            selected = item == section,
                            onClick = { selected = item.ordinal },
                            icon = { Text(item.icon) },
                            label = { Text(item.title) }
                        )
                    }
                }
            }
        ) { insets ->
            Column(Modifier.fillMaxSize().padding(insets).padding(horizontal = 20.dp)) {
                Text(
                    text = section.title,
                    modifier = Modifier.padding(vertical = 16.dp),
                    style = MaterialTheme.typography.headlineMedium
                )
                when (section) {
                    Section.Tasks -> TasksScreen(state, model)
                    Section.Posts -> PostsScreen(state, model::refreshPosts)
                    Section.Settings -> SettingsScreen(state, model::saveSettings)
                }
            }
        }
    }
}

@Composable
private fun TasksScreen(state: LabState, model: LabViewModel) {
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var draftTitle by rememberSaveable { mutableStateOf("") }
    var deleteId by rememberSaveable { mutableStateOf<Long?>(null) }

    Button(
        enabled = !state.loadingTasks,
        onClick = {
            editingId = 0L
            draftTitle = ""
        }
    ) {
        Text("Добавить задачу")
    }

    state.taskError?.let { ErrorText(it) }
    when {
        state.loadingTasks -> Loading("Загрузка задач…")
        state.tasks.isEmpty() && state.taskError == null -> EmptyMessage("Задач пока нет.")
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.tasks, key = { it.id }) { task ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(task.isDone, onCheckedChange = { model.toggleTask(task.id) })
                            Text(
                                text = task.title,
                                textDecoration = if (task.isDone) TextDecoration.LineThrough else null
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = {
                                editingId = task.id
                                draftTitle = task.title
                            }) { Text("Изменить") }
                            TextButton(onClick = { deleteId = task.id }) { Text("Удалить") }
                        }
                    }
                }
            }
        }
    }

    editingId?.let { id ->
        AlertDialog(
            onDismissRequest = { editingId = null },
            title = { Text(if (id == 0L) "Новая задача" else "Изменить задачу") },
            text = {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    label = { Text("Название") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = draftTitle.isNotBlank(),
                    onClick = {
                        model.saveTask(id.takeUnless { it == 0L }, draftTitle)
                        editingId = null
                    }
                ) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { editingId = null }) { Text("Отмена") } }
        )
    }

    deleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("Удалить задачу?") },
            confirmButton = {
                TextButton(onClick = {
                    model.deleteTask(id)
                    deleteId = null
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun PostsScreen(state: LabState, onRefresh: () -> Unit) {
    state.cacheError?.let { ErrorText(it) }
    if (state.networkError != null) {
        ErrorText(state.networkError)
        if (state.posts.isNotEmpty()) Text("Показаны сохранённые публикации.")
        OutlinedButton(onClick = onRefresh) { Text("Повторить") }
    } else if (state.refreshingPosts && state.posts.isNotEmpty()) {
        LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
        Text("Обновление публикаций…")
    } else if (!state.refreshingPosts) {
        OutlinedButton(onClick = onRefresh) { Text("Обновить") }
    }

    when {
        state.posts.isNotEmpty() -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.posts, key = { it.id }) { post ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(post.title, style = MaterialTheme.typography.titleMedium)
                        Text(post.body, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        state.refreshingPosts -> Loading("Загрузка публикаций…")
        state.networkError != null -> EmptyMessage("Сохранённых публикаций пока нет.")
        state.cacheError == null -> EmptyMessage("Публикаций пока нет.")
    }
}

@Composable
private fun SettingsScreen(state: LabState, onSave: (String, Boolean) -> Unit) {
    var name by rememberSaveable(state.settings.name) { mutableStateOf(state.settings.name) }
    var darkTheme by rememberSaveable(state.settings.darkTheme) { mutableStateOf(state.settings.darkTheme) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Имя") },
            enabled = !state.savingSettings,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Тёмная тема")
            Switch(
                checked = darkTheme,
                onCheckedChange = { darkTheme = it },
                enabled = !state.savingSettings
            )
        }
        Button(
            enabled = !state.savingSettings &&
                (name.trim() != state.settings.name || darkTheme != state.settings.darkTheme),
            onClick = { onSave(name, darkTheme) }
        ) {
            Text("Сохранить настройки")
        }
        if (state.savingSettings) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.settingsError?.let { ErrorText(it) }
    }
}

@Composable
private fun Loading(message: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator()
        Text(message)
    }
}

@Composable
private fun EmptyMessage(message: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ErrorText(message: String) {
    Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
}
