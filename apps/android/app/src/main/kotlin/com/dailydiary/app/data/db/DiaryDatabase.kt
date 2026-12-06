package com.dailydiary.app.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Entity(tableName = "diary_entries")
data class DiaryEntryEntity(
    @PrimaryKey val id: String,
    val pageNumber: Int,
    val dateLabel: String,
    val title: String,
    val body: String,
    val mood: String,
    val weather: String,
    val location: String,
    val pinned: Boolean = false,
    val peopleCsv: String = "",
    val photosCsv: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "persons")
data class PersonEntity(
    @PrimaryKey val id: String,
    val name: String,
    val relation: String,
    val notes: String,
    val colorHex: String = "#F6DFC1"
)

@Entity(tableName = "daily_todos")
data class TodoEntity(
    @PrimaryKey val id: String,
    val title: String,
    val priority: String,
    val dueLabel: String,
    val done: Boolean = false
)

@Entity(tableName = "weekly_habits")
data class WeeklyHabitEntity(
    @PrimaryKey val id: String,
    val name: String,
    val marksPipe: String // e.g. "✓|✓|✗|✓|✓|◐|·"
)

@Entity(tableName = "events_and_birthdays")
data class EventOrBirthdayEntity(
    @PrimaryKey val id: String,
    val isBirthday: Boolean,
    val titleOrName: String,
    val dateLabel: String,
    val timeOrPhone: String,
    val locationOrWish: String,
    val remindAt9Am: Boolean = true
)

@Dao
interface JournalDao {
    @Query("SELECT * FROM diary_entries ORDER BY pageNumber DESC")
    fun observeEntries(): Flow<List<DiaryEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: DiaryEntryEntity)

    @Query("SELECT * FROM persons ORDER BY name ASC")
    fun observePersons(): Flow<List<PersonEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPerson(person: PersonEntity)

    @Query("SELECT * FROM daily_todos")
    fun observeTodos(): Flow<List<TodoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTodo(todo: TodoEntity)

    @Query("SELECT * FROM weekly_habits")
    fun observeWeeklyHabits(): Flow<List<WeeklyHabitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeeklyHabit(habit: WeeklyHabitEntity)

    @Query("SELECT * FROM events_and_birthdays")
    fun observeEvents(): Flow<List<EventOrBirthdayEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(item: EventOrBirthdayEntity)
}

@Database(
    entities = [
        DiaryEntryEntity::class,
        PersonEntity::class,
        TodoEntity::class,
        WeeklyHabitEntity::class,
        EventOrBirthdayEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DiaryDatabase : RoomDatabase() {
    abstract fun journalDao(): JournalDao

    companion object {
        fun openEncrypted(context: Context, passphraseBytes: ByteArray): DiaryDatabase {
            System.loadLibrary("sqlcipher")
            val factory = SupportOpenHelperFactory(passphraseBytes)
            return Room.databaseBuilder(context.applicationContext, DiaryDatabase::class.java, "daily_diary_encrypted.db")
                .openHelperFactory(factory)
                .build()
        }
    }
}
