package com.example.happykindergartenprojek.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class StudentReport(
    @SerialName("ReportID") val id: Int? = null,
    @SerialName("ReportLiteracy") val literacy: String = "",
    @SerialName("ReportNumerracy") val numeracy: String = "",
    @SerialName("ReportSocialSkills") val socialSkills: String = "",
    @SerialName("ReportPhysicalEducation") val physicalEducation: String = "",
    @SerialName("ChildID") val childId: Int? = null,
    // Helper field not in table
    @kotlinx.serialization.Transient
    val childName: String = ""
)
