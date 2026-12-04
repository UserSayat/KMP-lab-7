package ru.university.lab7

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

internal const val POSTS_BASE_URL = "https://jsonplaceholder.typicode.com/"

internal fun interface PostsRemote {
    suspend fun fetchPosts(): List<Post>
}

internal data class UserSettings(val name: String = "", val darkTheme: Boolean = false)

internal interface SettingsStore {
    fun read(): UserSettings
    fun write(settings: UserSettings)
}

internal interface Repository {
    val tasks: Flow<List<Task>>
    val posts: Flow<List<Post>>
    suspend fun addTask(title: String)
    suspend fun renameTask(id: Long, title: String)
    suspend fun toggleTask(id: Long)
    suspend fun deleteTask(id: Long)
    suspend fun refreshPosts()
    suspend fun loadSettings(): UserSettings
    suspend fun saveSettings(settings: UserSettings)
}

internal class LocalFirstRepository(
    private val database: LabDatabase,
    private val remote: PostsRemote,
    private val settings: SettingsStore
) : Repository {
    override val tasks = database.tasks().observeAll()
    override val posts = database.posts().observeAll()

    override suspend fun addTask(title: String) = database.tasks().insert(Task(title = title))
    override suspend fun renameTask(id: Long, title: String) = database.tasks().rename(id, title)
    override suspend fun toggleTask(id: Long) = database.tasks().toggle(id)
    override suspend fun deleteTask(id: Long) = database.tasks().delete(id)

    override suspend fun refreshPosts() = withContext(Dispatchers.IO) {
        val fresh = remote.fetchPosts()
        database.posts().replaceAll(fresh)
    }

    override suspend fun loadSettings() = withContext(Dispatchers.IO) { settings.read() }
    override suspend fun saveSettings(settings: UserSettings) = withContext(Dispatchers.IO) {
        this@LocalFirstRepository.settings.write(settings)
    }
}
