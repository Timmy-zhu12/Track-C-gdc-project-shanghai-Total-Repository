package com.cardioconsult.data

data class PatientMeta(
    val patientId: String = "",
    val date: String = "",
    val source: String = "manual",
    val studyId: String = "",
    val notes: String = ""
)
