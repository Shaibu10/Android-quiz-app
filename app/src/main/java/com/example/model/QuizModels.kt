package com.example.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class User(
    val uid: String = "",
    val displayName: String = "",
    val role: String = "user", // "admin" or "user"
    val status: String = "active", // "active" or "deactivated"
    val createdAt: Long = System.currentTimeMillis(),
    val className: String = ""
)

@JsonClass(generateAdapter = true)
data class Category(
    val id: String = "",
    val name: String = "",
    val isDefault: Boolean = false
)

@JsonClass(generateAdapter = true)
data class Classroom(
    val id: String = "",
    val name: String = ""
)

@JsonClass(generateAdapter = true)
data class Question(
    val id: String = "",
    val text: String = "",
    val choices: List<String> = emptyList(),
    val correctAnswerIndex: Int = 0,
    val explanation: String = ""
)

@JsonClass(generateAdapter = true)
data class Quiz(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val timeLimit: Long = 600, // in seconds (e.g. 10 mins = 600s)
    val category: String = "General",
    val isActive: Boolean = true,
    val questions: List<Question> = emptyList(),
    val sponsorImageUrl: String = "",
    val sponsorDescription: String = "",
    val targetClass: String = ""
)

@JsonClass(generateAdapter = true)
data class Score(
    val id: String = "",
    val userId: String = "",
    val userDisplayName: String = "",
    val quizId: String = "",
    val quizTitle: String = "",
    val score: Int = 0,
    val totalQuestions: Int = 0,
    val timeTaken: Long = 0, // In seconds
    val createdAt: Long = System.currentTimeMillis(),
    val userClassName: String = ""
)
