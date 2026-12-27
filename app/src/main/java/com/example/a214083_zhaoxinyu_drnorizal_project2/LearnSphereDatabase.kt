package com.example.a214083_zhaoxinyu_drnorizal_project2

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

// ==========================================
// 1. Entity (对应数据库中的一张表，字段名与你原来的 StudyCardItem 完全一致)
// ==========================================
@Entity(tableName = "study_cards")
data class StudyCardEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0, // 自动生成主键
    val title: String,
    val subject: String,
    val hours: Int,
    val notes: String
)

// ==========================================
// 2. DAO Interface (定义数据库的增删查操作)
// ==========================================
@Dao
interface StudyCardDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(card: StudyCardEntity)

    // 返回 Flow<List<StudyCardEntity>>，数据库一有变动，UI 会自动实时刷新
    @Query("SELECT * FROM study_cards ORDER BY id DESC")
    fun getAllCards(): Flow<List<StudyCardEntity>>

    @Delete
    suspend fun delete(card: StudyCardEntity)
}

// ==========================================
// 3. Room Database (单例模式，防止同时打开多个数据库连接)
// ==========================================
@Database(entities = [StudyCardEntity::class], version = 1, exportSchema = false)
abstract class LearnSphereDatabase : RoomDatabase() {
    abstract fun studyCardDao(): StudyCardDao

    companion object {
        @Volatile
        private var Instance: LearnSphereDatabase? = null

        fun getDatabase(context: Context): LearnSphereDatabase {
            return Instance ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    LearnSphereDatabase::class.java,
                    "learnsphere_database"
                )
                    .build()
                    .also { Instance = it }
            }
        }
    }
}

// ==========================================
// 4. Repository (连接 ViewModel 和 DAO 的中间层)
// ==========================================
class StudyCardRepository(private val studyCardDao: StudyCardDao) {
    val allCards: Flow<List<StudyCardEntity>> = studyCardDao.getAllCards()

    suspend fun insert(card: StudyCardEntity) {
        studyCardDao.insert(card)
    }

    suspend fun delete(card: StudyCardEntity) {
        studyCardDao.delete(card)
    }
}