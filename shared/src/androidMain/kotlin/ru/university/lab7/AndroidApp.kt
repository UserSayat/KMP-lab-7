package ru.university.lab7

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.room.Room
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

private interface PostsService {
    @GET("posts")
    suspend fun posts(): List<PostResponse>
}

private data class PostResponse(val id: Int, val title: String, val body: String)

private class AndroidSettings(context: Context) : SettingsStore {
    private val preferences = context.getSharedPreferences("lab7-settings", Context.MODE_PRIVATE)

    override fun read() = UserSettings(
        name = preferences.getString("name", "").orEmpty(),
        darkTheme = preferences.getBoolean("darkTheme", false)
    )

    override fun write(settings: UserSettings) {
        check(
            preferences.edit()
                .putString("name", settings.name)
                .putBoolean("darkTheme", settings.darkTheme)
                .commit()
        )
    }
}

private var processRepository: Repository? = null

@Composable
fun Lab7AndroidApp(context: Context) {
    val application = context.applicationContext
    Lab7App {
        processRepository ?: createRepository(application).also { processRepository = it }
    }
}

private fun createRepository(context: Context): Repository {
    val database = openDatabase(Room.databaseBuilder<LabDatabase>(
        context = context,
        name = context.getDatabasePath("lab7.db").absolutePath
    ))
    val service = Retrofit.Builder()
        .baseUrl(POSTS_BASE_URL)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(PostsService::class.java)
    return LocalFirstRepository(
        database,
        PostsRemote { service.posts().map { Post(it.id, it.title, it.body) } },
        AndroidSettings(context)
    )
}
