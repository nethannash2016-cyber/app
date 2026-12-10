package com.example.data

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

@Entity(tableName = "saved_harnesses")
data class SavedHarnessEntity(
  @PrimaryKey val id: String,
  val name: String,
  val description: String,
  val bikeStyle: String,
  val componentsJson: String,
  val wiresJson: String,
  val updatedAt: Long = System.currentTimeMillis(),
)

@Dao
interface SavedHarnessDao {
  @Query("SELECT * FROM saved_harnesses ORDER BY updatedAt DESC")
  fun observeAllHarnesses(): Flow<List<SavedHarnessEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertHarness(entity: SavedHarnessEntity)

  @Query("DELETE FROM saved_harnesses WHERE id = :id")
  suspend fun deleteHarnessById(id: String)
}

@Database(entities = [SavedHarnessEntity::class], version = 1, exportSchema = false)
abstract class MotoWireDatabase : RoomDatabase() {
  abstract fun savedHarnessDao(): SavedHarnessDao

  companion object {
    @Volatile
    private var instance: MotoWireDatabase? = null

    fun getInstance(context: Context): MotoWireDatabase =
      instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          MotoWireDatabase::class.java,
          "motowire_harnesses.db"
        ).build().also { instance = it }
      }
  }
}
