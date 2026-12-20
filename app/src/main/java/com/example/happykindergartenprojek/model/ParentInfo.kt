package com.example.happykindergartenprojek.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ParentInfo(
    @SerialName("ParentID") val id: Int? = null,
    @SerialName("ParentName") val name: String,
    @SerialName("ParentPhoneNumber") val phoneNumber: String,
    @SerialName("ParentAddress") val address: String,
    @SerialName("ParentEmail") val email: String,
    @SerialName("ParentOccupation") val occupation: String = "",
    @SerialName("ParentOfficeNumber") val officeNumber: String = "",
    @SerialName("Relation") val relation: String,
    @SerialName("ChildID") val childId: Int? = null
)
