package ru.university.lab7

import androidx.compose.ui.window.ComposeUIViewController
import androidx.room.Room
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSUserDefaults

private class AppleSettings : SettingsStore {
    private val preferences = NSUserDefaults.standardUserDefaults

    override fun read() = UserSettings(
        name = preferences.stringForKey("lab7.name").orEmpty(),
        darkTheme = preferences.boolForKey("lab7.darkTheme")
    )

    override fun write(settings: UserSettings) {
        preferences.setObject(settings.name, forKey = "lab7.name")
        preferences.setBool(settings.darkTheme, forKey = "lab7.darkTheme")
    }
}

@Serializable
private data class PostResponse(val id: Int, val title: String, val body: String)

private val repository by lazy {
    val database = openDatabase(
        Room.databaseBuilder<LabDatabase>(name = NSHomeDirectory() + "/Documents/lab7.db")
    )
    val client = HttpClient(Darwin) {
        expectSuccess = true
        install(HttpTimeout) { requestTimeoutMillis = 15_000 }
    }
    val json = Json { ignoreUnknownKeys = true }
    LocalFirstRepository(
        database,
        PostsRemote {
            json.decodeFromString<List<PostResponse>>(client.get(POSTS_BASE_URL + "posts").bodyAsText())
                .map { Post(it.id, it.title, it.body) }
        },
        AppleSettings()
    )
}

fun MainViewController() = ComposeUIViewController {
    Lab7App { repository }
}
