package io.github.danielguillaumont.scout.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** How a message reached Scout. */
enum class CheckSource { SHARE, PASTE, TYPED, SCREENSHOT, QR, SAMPLE, WATCH }

/**
 * One check in the local history. The message text itself is only stored when the user turns
 * on "Keep message text" (off by default); otherwise just the verdict and red flags are kept.
 */
@Entity(tableName = "checks")
data class CheckEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long,
    val source: String,
    val verdict: String,
    val score: Double,
    /** Comma-separated red flag IDs, most important first. */
    val flagIds: String,
    /** Hosts of links found, comma-separated (shown in history even without the text). */
    val hosts: String,
    /** The message, only if the user chose to keep it. */
    val text: String?,
)

@Dao
interface CheckDao {
    @Insert
    suspend fun insert(check: CheckEntity): Long

    @Update
    suspend fun update(check: CheckEntity)

    @Query("SELECT * FROM checks ORDER BY createdAt DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<CheckEntity>>

    @Query("SELECT * FROM checks WHERE id = :id")
    suspend fun byId(id: Long): CheckEntity?

    @Query("SELECT * FROM checks")
    suspend fun all(): List<CheckEntity>

    /** Every check's red flags, for the Field Guide's "spotted in the wild" counts. */
    @Query("SELECT flagIds FROM checks")
    fun allFlagIds(): Flow<List<String>>

    @Query("DELETE FROM checks")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(checks: List<CheckEntity>)
}

@Database(entities = [CheckEntity::class], version = 1, exportSchema = true)
abstract class ScoutDatabase : RoomDatabase() {
    abstract fun checks(): CheckDao

    companion object {
        fun create(context: Context): ScoutDatabase =
            Room.databaseBuilder(context, ScoutDatabase::class.java, "scout.db").build()
    }
}
