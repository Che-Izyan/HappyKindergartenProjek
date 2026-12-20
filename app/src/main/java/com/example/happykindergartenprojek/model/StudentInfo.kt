package com.example.happykindergartenprojek.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class StudentInfo(
    @SerialName("ChildID") val id: Int? = null,
    @SerialName("ChildFullName") val fullName: String,
    @SerialName("ChildNickname") val nickname: String,
    @SerialName("ChildGender") val gender: String,
    @SerialName("ChildDateOfBirth") val dob: String,
    @SerialName("ChildAddress") val address: String,
    @SerialName("ChildReligion") val religion: String,
    @SerialName("ChildNationality") val nationality: String,
    @SerialName("ChildAllergies") val allergies: String,
    @SerialName("ChildChronicIllness") val chronicIllnesses: String,
    @SerialName("ChildClass") val className: String,
    @SerialName("TeacherID") val teacherId: Int? = null
)
