package ru.university.lab7

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class LabState(
    val tasks: List<Task> = emptyList(),
    val loadingTasks: Boolean = true,
    val taskError: String? = null,
    val posts: List<Post> = emptyList(),
    val refreshingPosts: Boolean = true,
    val networkError: String? = null,
    val cacheError: String? = null,
    val settings: UserSettings = UserSettings(),
    val savingSettings: Boolean = true,
    val settingsError: String? = null
)

internal class LabViewModel(private val repository: Repository) : ViewModel() {
    private val mutableState = MutableStateFlow(LabState())
    val state = mutableState.asStateFlow()
    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            try {
                delay(2_000)
                repository.tasks.collect { tasks ->
                    mutableState.update { it.copy(tasks = tasks, loadingTasks = false) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.update {
                    it.copy(loadingTasks = false, taskError = "Не удалось прочитать задачи.")
                }
            }
        }

        viewModelScope.launch {
            try {
                repository.posts.collect { posts ->
                    mutableState.update { it.copy(posts = posts) }
                    if (refreshJob == null) refreshPosts()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.update {
                    it.copy(
                        cacheError = "Не удалось открыть кэш публикаций.",
                        refreshingPosts = false
                    )
                }
            }
        }

        viewModelScope.launch {
            try {
                val settings = repository.loadSettings()
                mutableState.update { it.copy(settings = settings) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.update { it.copy(settingsError = "Не удалось прочитать настройки.") }
            } finally {
                mutableState.update { it.copy(savingSettings = false) }
            }
        }
    }

    fun refreshPosts() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            mutableState.update { it.copy(refreshingPosts = true, networkError = null) }
            while (true) {
                try {
                    repository.refreshPosts()
                    mutableState.update { it.copy(refreshingPosts = false, networkError = null) }
                    break
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    mutableState.update {
                        it.copy(refreshingPosts = false, networkError = "Не удалось обновить публикации.")
                    }
                    delay(15_000)
                }
            }
        }
    }

    fun saveTask(id: Long?, title: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        changeTask {
            if (id == null) repository.addTask(cleanTitle)
            else repository.renameTask(id, cleanTitle)
        }
    }

    fun toggleTask(id: Long) = changeTask { repository.toggleTask(id) }
    fun deleteTask(id: Long) = changeTask { repository.deleteTask(id) }

    fun saveSettings(name: String, darkTheme: Boolean) {
        if (state.value.savingSettings) return
        val settings = UserSettings(name.trim(), darkTheme)
        mutableState.update { it.copy(savingSettings = true, settingsError = null) }
        viewModelScope.launch {
            try {
                repository.saveSettings(settings)
                mutableState.update { it.copy(settings = settings) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.update { it.copy(settingsError = "Не удалось сохранить настройки.") }
            } finally {
                mutableState.update { it.copy(savingSettings = false) }
            }
        }
    }

    private fun changeTask(operation: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                operation()
                mutableState.update { it.copy(taskError = null) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.update { it.copy(taskError = "Не удалось изменить список задач.") }
            }
        }
    }
}
