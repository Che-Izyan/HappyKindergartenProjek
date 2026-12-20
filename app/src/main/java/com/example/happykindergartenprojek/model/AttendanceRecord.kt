package com.example.happykindergartenprojek.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AttendanceRecord(
    @SerialName("AttendanceID") val id: Int? = null,
    @SerialName("AttendanceDate") val date: String = "",
    @SerialName("AttendanceStatus") val status: String = "",
    @SerialName("AttendanceRemarks") val remarks: String = "-",
    @SerialName("ChildID") val childId: Int? = null,
    // Helper field not in table
    @kotlinx.serialization.Transient
    val childName: String = ""
)
