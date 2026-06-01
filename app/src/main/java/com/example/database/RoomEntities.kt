package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_quizzes")
data class QuizEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val timeLimit: Long,
    val category: String,
    val isActive: Boolean,
    val questionsJson: String, // Serialized JSON representation of questions list
    val sponsorImageUrl: String = "",
    val sponsorDescription: String = "",
    val targetClass: String = ""
)

@Entity(tableName = "local_categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isDefault: Boolean = false
)

@Entity(tableName = "local_classrooms")
data class ClassroomEntity(
    @PrimaryKey val id: String,
    val name: String
)

@Entity(tableName = "local_users")
data class UserEntity(
    @PrimaryKey val uid: String,
    val displayName: String,
    val role: String,
    val status: String,
    val createdAt: Long,
    val className: String = ""
)

@Entity(tableName = "local_scores")
data class ScoreEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val userDisplayName: String,
    val quizId: String,
    val quizTitle: String,
    val score: Int,
    val totalQuestions: Int,
    val timeTaken: Long,
    val createdAt: Long,
    val userClassName: String = ""
)
