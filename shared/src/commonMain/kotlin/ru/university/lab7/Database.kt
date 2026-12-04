package ru.university.lab7

import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.Transaction
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tasks")
internal data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val isDone: Boolean = false
)

@Entity(tableName = "posts")
internal data class Post(
    @PrimaryKey val id: Int,
    val title: String,
    val body: String
)

@Dao
internal interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY id DESC")
    fun observeAll(): Flow<List<Task>>

    @Insert
    suspend fun insert(task: Task)

    @Query("UPDATE tasks SET title = :title WHERE id = :id")
    suspend fun rename(id: Long, title: String)

    @Query("UPDATE tasks SET isDone = NOT isDone WHERE id = :id")
    suspend fun toggle(id: Long)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
internal abstract class PostDao {
    @Query("SELECT * FROM posts ORDER BY id")
    abstract fun observeAll(): Flow<List<Post>>

    @Query("DELETE FROM posts")
    protected abstract suspend fun clear()

    @Insert
    protected abstract suspend fun insertAll(posts: List<Post>)

    @Transaction
    open suspend fun replaceAll(posts: List<Post>) {
        clear()
        insertAll(posts)
    }
}

@Database(entities = [Task::class, Post::class], version = 1, exportSchema = false)
@ConstructedBy(LabDatabaseConstructor::class)
internal abstract class LabDatabase : RoomDatabase() {
    abstract fun tasks(): TaskDao
    abstract fun posts(): PostDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
internal expect object LabDatabaseConstructor : RoomDatabaseConstructor<LabDatabase> {
    override fun initialize(): LabDatabase
}

internal fun openDatabase(builder: RoomDatabase.Builder<LabDatabase>): LabDatabase =
    builder.setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
