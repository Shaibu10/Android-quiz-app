package com.example.util

import com.example.model.Question
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object JsonUtils {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val questionsType = Types.newParameterizedType(List::class.java, Question::class.java)
    private val questionsAdapter = moshi.adapter<List<Question>>(questionsType)

    fun questionsToJson(questions: List<Question>): String {
        return try {
            questionsAdapter.toJson(questions) ?: "[]"
        } catch (e: Exception) {
            "[]"
        }
    }

    fun jsonToQuestions(json: String): List<Question> {
        return try {
            if (json.isBlank()) emptyList() else questionsAdapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}
