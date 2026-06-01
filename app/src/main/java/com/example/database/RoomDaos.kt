package com.example.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface QuizDao {
    @Query("SELECT * FROM local_quizzes")
    fun getAllQuizzesFlow(): Flow<List<QuizEntity>>

    @Query("SELECT * FROM local_quizzes")
    suspend fun getAllQuizzes(): List<QuizEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuiz(quiz: QuizEntity)

    @Delete
    suspend fun deleteQuiz(quiz: QuizEntity)

    @Query("DELETE FROM local_quizzes WHERE id = :id")
    suspend fun deleteQuizById(id: String)

    @Query("DELETE FROM local_quizzes")
    suspend fun clearAllQuizzes()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM local_categories")
    fun getAllCategoriesFlow(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM local_categories")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Query("DELETE FROM local_categories WHERE id = :id")
    suspend fun deleteCategoryById(id: String)
}

@Dao
interface UserDao {
    @Query("SELECT * FROM local_users")
    fun getAllUsersFlow(): Flow<List<UserEntity>>

    @Query("SELECT * FROM local_users")
    suspend fun getAllUsers(): List<UserEntity>

    @Query("SELECT * FROM local_users WHERE uid = :uid LIMIT 1")
    suspend fun getUserById(uid: String): UserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Query("DELETE FROM local_users WHERE uid = :uid")
    suspend fun deleteUserById(uid: String)
}

@Dao
interface ScoreDao {
    @Query("SELECT * FROM local_scores")
    fun getAllScoresFlow(): Flow<List<ScoreEntity>>

    @Query("SELECT * FROM local_scores")
    suspend fun getAllScores(): List<ScoreEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScore(score: ScoreEntity)

    @Query("DELETE FROM local_scores")
    suspend fun clearAllScores()

    @Query("DELETE FROM local_scores WHERE id = :id")
    suspend fun deleteScoreById(id: String)

    @Query("DELETE FROM local_scores WHERE quizId = :quizId")
    suspend fun deleteScoresByQuizId(quizId: String)
}

@Dao
interface ClassroomDao {
    @Query("SELECT * FROM local_classrooms")
    fun getAllClassroomsFlow(): Flow<List<ClassroomEntity>>

    @Query("SELECT * FROM local_classrooms")
    suspend fun getAllClassrooms(): List<ClassroomEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClassroom(classroom: ClassroomEntity)

    @Query("DELETE FROM local_classrooms WHERE id = :id")
    suspend fun deleteClassroomById(id: String)
}
