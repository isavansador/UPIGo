package com.upigo.app.domain.model

data class DemoStudentSpec(
    val id: String,
    val fullName: String,
    val shortName: String,
    val boleta: String,
    val curp: String,
    val modality: String,
    val career: String,
    val institution: String,
    val email: String,
    val semesterSummary: String,
    val gpaPreview: String,
    val avatarDrawableName: String
)

object UpigoDemoStudents {
    val all: List<DemoStudentSpec> = listOf(
        DemoStudentSpec(
            id = "demo_informatica",
            fullName = "RAMÍREZ TORRES ALEJANDRO",
            shortName = "Alejandro Ramírez",
            boleta = "2024601482",
            curp = "RATA040518HDFRML07",
            modality = "MODALIDAD ESCOLARIZADA",
            career = "INGENIERÍA EN INFORMÁTICA",
            institution = "IPN - UPIICSA",
            email = "alejandro.ramirez@demo.ipn.mx",
            semesterSummary = "5.° Semestre",
            gpaPreview = "9.14",
            avatarDrawableName = "demo_student_1"
        ),
        DemoStudentSpec(
            id = "demo_ciencias",
            fullName = "MORALES VEGA VALERIA SOFÍA",
            shortName = "Valeria Morales",
            boleta = "2023600945",
            curp = "MOVV030922MDFNRL04",
            modality = "MODALIDAD ESCOLARIZADA",
            career = "LICENCIATURA EN CIENCIAS DE LA INFORMÁTICA",
            institution = "IPN - UPIICSA",
            email = "valeria.morales@demo.ipn.mx",
            semesterSummary = "6.° Semestre",
            gpaPreview = "9.46",
            avatarDrawableName = "demo_student_2"
        ),
        DemoStudentSpec(
            id = "demo_industrial",
            fullName = "GARCÍA MENDOZA DIEGO EMILIANO",
            shortName = "Diego García",
            boleta = "2025602319",
            curp = "GAMD050211HDFGRD02",
            modality = "MODALIDAD ESCOLARIZADA",
            career = "INGENIERÍA INDUSTRIAL",
            institution = "IPN - UPIICSA",
            email = "diego.garcia@demo.ipn.mx",
            semesterSummary = "3.° Semestre",
            gpaPreview = "8.88",
            avatarDrawableName = "demo_student_3"
        )
    )

    fun findById(id: String): DemoStudentSpec? = all.firstOrNull { it.id == id }
}
