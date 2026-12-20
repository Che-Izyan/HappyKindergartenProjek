package com.example.happykindergartenprojek.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Teacher(
    @SerialName("TeacherID") val id: Int? = null,
    @SerialName("TeacherName") val name: String,
    @SerialName("TeacherEmail") val email: String,
    @SerialName("TeacherPassword") val password: String
)
