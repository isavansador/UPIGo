package com.upigo.app.domain.usecase.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParseSaesScheduleUseCaseTest {

    private val useCase = ParseSaesScheduleUseCase()

    @Test
    fun `mapBuildingCode maps LE to Edificio de Pesados and CI to Edificio de Ingenieria`() {
        assertEquals("Edificio de Pesados (LE)", UpiicsaBuildingMapper.mapBuildingCode("LE"))
        assertEquals("Edificio de Pesados (LE)", UpiicsaBuildingMapper.mapBuildingCode("le"))
        assertEquals("Edificio de Ingeniería (CI)", UpiicsaBuildingMapper.mapBuildingCode("CI"))
        assertEquals("Edificio de Ingeniería (CI)", UpiicsaBuildingMapper.mapBuildingCode("ci"))
        assertEquals("Edificio de Ciencias Sociales (CS)", UpiicsaBuildingMapper.mapBuildingCode("CS"))
        assertEquals("Edificio de Pesados (LE)", UpiicsaBuildingMapper.mapBuildingCode("Edificio de Pesados (LE)"))
    }

    @Test
    fun `parses full DAE_Web_v05 comprobante with 7 subjects, 14 sessions, building codes, and student metadata`() {
        fun line(text: String, x: Float, y: Float, width: Float = 80f) = PositionedTextLine(
            text = text,
            minX = x,
            maxX = x + width,
            centerX = x + width / 2f,
            topY = y - 8f,
            bottomY = y + 2f,
            centerY = y - 3f
        )

        val page = listOf(
            // Metadata header
            line("Periodo escolar: 20271", 120f, 60f, 180f),
            line("Boleta: 2024602027", 120f, 75f, 150f),
            line("Nombre: SALAZAR RIVERA JONATHAN ISAAC", 120f, 90f, 260f),
            line("Programa Académico: Ingenieria en Informatica", 120f, 105f, 240f),
            line("Modalidad: Escolarizada", 120f, 125f, 160f),

            // Table Header
            line("Gpo.", 30f, 160f, 25f),
            line("Unidad de aprendizaje", 90f, 160f, 120f),
            line("Créditos", 230f, 160f, 40f),
            line("Profesor", 290f, 160f, 80f),
            line("Lunes", 410f, 160f, 50f),
            line("Martes", 490f, 160f, 50f),
            line("Miércoles", 570f, 160f, 60f),
            line("Jueves", 650f, 160f, 50f),
            line("Viernes", 730f, 160f, 50f),

            // Row 1: 4NV42 (Lunes 18-19 LE 001, Jueves 13-16 LE 001)
            line("4NV42", 30f, 200f, 30f),
            line("N402 - DISPOSITIVOS PROGRAMABLES", 80f, 195f, 140f),
            line("-- RECURSANDO --", 80f, 208f, 100f),
            line("5.00", 235f, 200f, 30f),
            line("MORALES CASTILLO VICTOR", 285f, 200f, 110f),
            line("18:00 - 19:00", 410f, 190f, 55f),
            line("Edificio: LE", 410f, 202f, 55f),
            line("Salón: 001", 410f, 214f, 55f),
            line("13:00 - 16:00", 650f, 190f, 55f),
            line("Edificio: LE", 650f, 202f, 55f),
            line("Salón: 001", 650f, 214f, 55f),

            // Row 2: 5NV56 (Miércoles 15-16 CI 000, Jueves 14-16 CI 000)
            line("5NV56", 30f, 250f, 30f),
            line("S501 - HACKEO ÉTICO (INFORMÁTICA)", 80f, 250f, 140f),
            line("5.00", 235f, 250f, 30f),
            line("ANDRADE CEDILLO MARCO FERNANDO", 285f, 250f, 110f),
            line("15:00 - 16:00", 570f, 240f, 55f),
            line("Edificio: CI", 570f, 252f, 55f),
            line("Salón: 000", 570f, 264f, 55f),
            line("14:00 - 16:00", 650f, 240f, 55f),
            line("Edificio: CI", 650f, 252f, 55f),
            line("Salón: 000", 650f, 264f, 55f),

            // Row 3: 6NM60 (Miércoles 07-09 CI 000, Viernes 07-09 CI 000)
            line("6NM60", 30f, 300f, 30f),
            line("N605 - FUNDAMENTOS DE INTELIGENCIA ARTIFICIAL", 80f, 300f, 140f),
            line("7.00", 235f, 300f, 30f),
            line("ANDRADE CEDILLO MARCO FERNANDO", 285f, 300f, 110f),
            line("07:00 - 09:00", 570f, 290f, 55f),
            line("Edificio: CI", 570f, 302f, 55f),
            line("Salón: 000", 570f, 314f, 55f),
            line("07:00 - 09:00", 730f, 290f, 55f),
            line("Edificio: CI", 730f, 302f, 55f),
            line("Salón: 000", 730f, 314f, 55f),

            // Row 4: 6NM61 Redes (Lunes 11-13 CI 000, Jueves 11-13 CI 000)
            line("6NM61", 30f, 350f, 30f),
            line("N604 - REDES Y CONECTIVIDAD", 80f, 350f, 140f),
            line("7.00", 235f, 350f, 30f),
            line("CUEVAS ESCOBAR SUSANA", 285f, 350f, 110f),
            line("11:00 - 13:00", 410f, 340f, 55f),
            line("Edificio: CI", 410f, 352f, 55f),
            line("Salón: 000", 410f, 364f, 55f),
            line("11:00 - 13:00", 650f, 340f, 55f),
            line("Edificio: CI", 650f, 352f, 55f),
            line("Salón: 000", 650f, 364f, 55f),

            // Row 5: 6NM61 Móvil (Martes 09-11 CI 000, Jueves 09-11 CI 000)
            line("6NM61", 30f, 400f, 30f),
            line("N607 - PROGRAMACIÓN MÓVIL", 80f, 400f, 140f),
            line("6.00", 235f, 400f, 30f),
            line("AGUILAR GARCÍA ÁNGEL", 285f, 400f, 110f),
            line("09:00 - 11:00", 490f, 390f, 55f),
            line("Edificio: CI", 490f, 402f, 55f),
            line("Salón: 000", 490f, 414f, 55f),
            line("09:00 - 11:00", 650f, 390f, 55f),
            line("Edificio: CI", 650f, 402f, 55f),
            line("Salón: 000", 650f, 414f, 55f),

            // Row 6: 6NM63 (Martes 13-15 CI 000, Miércoles 12-14 CI 000)
            line("6NM63", 30f, 450f, 30f),
            line("N606 - INGENIERÍA DE PRUEBAS", 80f, 450f, 140f),
            line("6.00", 235f, 450f, 30f),
            line("MARES ROMERO MA. EUGENIA", 285f, 450f, 110f),
            line("13:00 - 15:00", 490f, 440f, 55f),
            line("Edificio: CI", 490f, 452f, 55f),
            line("Salón: 000", 490f, 464f, 55f),
            line("12:00 - 14:00", 570f, 440f, 55f),
            line("Edificio: CI", 570f, 452f, 55f),
            line("Salón: 000", 570f, 464f, 55f),

            // Row 7: 6TV60 (Lunes 16-18 CI 000, Miércoles 16-18 CI 000)
            line("6TV60", 30f, 500f, 30f),
            line("T606 - ECONOMÍA DE LA INGENIERÍA", 80f, 500f, 140f),
            line("7.00", 235f, 500f, 30f),
            line("CISNEROS MOLINA FIDEL", 285f, 500f, 110f),
            line("16:00 - 18:00", 410f, 490f, 55f),
            line("Edificio: CI", 410f, 502f, 55f),
            line("Salón: 000", 410f, 514f, 55f),
            line("16:00 - 18:00", 570f, 490f, 55f),
            line("Edificio: CI", 570f, 502f, 55f),
            line("Salón: 000", 570f, 514f, 55f),

            // Footer
            line("NOTA: ESTE DOCUMENTO CARECE DE VALIDEZ SIN QR", 30f, 550f, 300f)
        )

        val result = useCase(listOf(page))

        assertEquals("2024602027", result.boleta)
        assertEquals("SALAZAR RIVERA JONATHAN ISAAC", result.studentName)
        assertEquals("INGENIERÍA EN INFORMÁTICA", result.career)
        assertEquals("MODALIDAD ESCOLARIZADA", result.modality)
        assertEquals("20271", result.period)

        assertEquals(14, result.sessions.size)

        val dispositivos = result.sessions.filter { it.subjectName == "DISPOSITIVOS PROGRAMABLES" }
        assertEquals(2, dispositivos.size)
        assertTrue(dispositivos.all { it.building == "Edificio de Pesados (LE)" && it.classroom == "001" })
        assertEquals(1, dispositivos.first().dayOfWeek)
        assertEquals(18 * 60, dispositivos.first().startMinutes)
        assertEquals(19 * 60, dispositivos.first().endMinutes)

        val movil = result.sessions.filter { it.subjectName == "PROGRAMACIÓN MÓVIL" }
        assertEquals(2, movil.size)
        assertTrue(movil.all { it.building == "Edificio de Ingeniería (CI)" && it.classroom == "000" })
        assertEquals(listOf(2, 4), movil.map { it.dayOfWeek }.sorted())
    }

    @Test
    fun `splits compact SAES rows with fused group-subject prefix without merging professors`() {
        fun line(text: String, x: Float, y: Float, width: Float = 80f) = PositionedTextLine(
            text = text,
            minX = x,
            maxX = x + width,
            centerX = x + width / 2f,
            topY = y - 6f,
            bottomY = y + 2f,
            centerY = y - 2f
        )

        // Centered headers + 22pt compact row pitch + fused "5NM56 S501 - HACKEO..." line
        val page = listOf(
            line("Gpo.", 25f, 100f, 25f),
            line("Unidad de aprendizaje", 95f, 100f, 100f),
            line("Créditos", 230f, 100f, 40f),
            line("Profesor", 300f, 100f, 70f),
            line("Lunes", 420f, 100f, 45f),
            line("Miércoles", 500f, 100f, 55f),

            // Row 1 at Y=120 (fused Gpo. + Subject, no standalone group anchor)
            line("5NM56 S501 - HACKEO ÉTICO (INFORMÁTICA)", 25f, 120f, 185f),
            line("5.00", 235f, 120f, 28f),
            line("ANDRADE CEDILLO MARCO FERNANDO", 280f, 120f, 120f),
            line("13:00 - 16:00", 420f, 118f, 48f),
            line("Edificio: CI Salón: 000", 420f, 125f, 65f),

            // Row 2 at Y=142 (22pt below Row 1 — previously merged under 28f threshold!)
            line("6TV60 T606 - ECONOMÍA DE LA INGENIERÍA", 25f, 142f, 185f),
            line("7.00", 235f, 142f, 28f),
            line("AGUILAR GARCÍA ÁNGEL", 280f, 142f, 120f),
            line("16:00 - 18:00", 500f, 140f, 48f),
            line("Edificio: LE Salón: 102", 500f, 147f, 65f)
        )

        val result = useCase(listOf(page))

        assertEquals(2, result.sessions.size)

        val hackeo = result.sessions.first { it.groupCode == "5NM56" }
        assertEquals("HACKEO ÉTICO (INFORMÁTICA)", hackeo.subjectName)
        assertEquals("ANDRADE CEDILLO MARCO FERNANDO", hackeo.professor)
        assertEquals(1, hackeo.dayOfWeek)
        assertEquals("Edificio de Ingeniería (CI)", hackeo.building)

        val economia = result.sessions.first { it.groupCode == "6TV60" }
        assertEquals("ECONOMÍA DE LA INGENIERÍA", economia.subjectName)
        assertEquals("AGUILAR GARCÍA ÁNGEL", economia.professor)
        assertEquals(3, economia.dayOfWeek)
        assertEquals("Edificio de Pesados (LE)", economia.building)
        assertEquals("102", economia.classroom)
    }

    @Test
    fun `parses exact 5-6pt real HorarioAlumno PDF geometry across 7 rows without merging`() {
        fun pdfLine(text: String, x: Float, y: Float, height: Float = 5.5f, width: Float) =
            PositionedTextLine(
                text = text,
                minX = x,
                maxX = x + width,
                centerX = x + width / 2f,
                topY = y - height,
                bottomY = y,
                centerY = y - height / 2f
            )

        // Exact coordinates from HorarioAlumno_2024602027.pdf (centered headers vs left-aligned data)
        val page = listOf(
            pdfLine("Créditos", 230.7f, 380.5f, 5f, 20f),
            pdfLine("Gpo.", 35.8f, 382.0f, 8f, 16f),
            pdfLine("Unidad de aprendizaje", 99.9f, 382.0f, 8f, 92f),
            pdfLine("Profesor", 291.9f, 382.0f, 8f, 36f),
            pdfLine("Lunes", 388.3f, 382.0f, 8f, 24f),
            pdfLine("Martes", 467.6f, 382.0f, 8f, 26f),
            pdfLine("Miércoles", 542.5f, 382.0f, 8f, 38f),
            pdfLine("Jueves", 627.8f, 382.0f, 8f, 28f),
            pdfLine("Viernes", 707.3f, 382.0f, 8f, 29f),

            // Row 1: 4NV42 (wrapped short subject / left-aligned professor starting at 258.8)
            pdfLine("4NV42", 35.8f, 407.0f, 6f, 20f),
            pdfLine("N402 - DISPOSITIVOS PROGRAMABLES  -- RECURSANDO --", 61.9f, 404.0f, 5f, 145f),
            pdfLine("5.00", 236.0f, 406.5f, 5f, 12f),
            pdfLine("MORALES CASTILLO VICTOR", 258.8f, 406.5f, 5f, 80f),
            pdfLine("18:00 - 19:00", 382.4f, 398.0f, 6f, 40f),
            pdfLine("Edificio: LE", 385.1f, 410.0f, 6f, 32f),
            pdfLine("Salón: 001", 385.8f, 416.0f, 6f, 30f),

            // Row 2: 5NV56
            pdfLine("5NV56", 35.8f, 441.0f, 6f, 20f),
            pdfLine("S501 - HACKEO ÉTICO (INFORMÁTICA)", 61.9f, 440.5f, 5f, 100f),
            pdfLine("5.00", 236.0f, 440.5f, 5f, 12f),
            pdfLine("ANDRADE CEDILLO MARCO FERNANDO", 258.8f, 440.5f, 5f, 98f),
            pdfLine("15:00 - 16:00", 543.3f, 432.0f, 6f, 40f),
            pdfLine("Edificio: CI", 546.6f, 444.0f, 6f, 30f),
            pdfLine("Salón: 000", 546.6f, 450.0f, 6f, 30f),

            // Row 3: 6NM60
            pdfLine("6NM60", 35.3f, 475.0f, 6f, 20f),
            pdfLine("N605 - FUNDAMENTOS DE IA", 61.9f, 474.5f, 5f, 75f),
            pdfLine("7.00", 236.0f, 474.5f, 5f, 12f),
            pdfLine("ANDRADE CEDILLO", 258.8f, 471.5f, 5f, 55f),
            pdfLine("MARCO FERNANDO", 258.8f, 477.5f, 5f, 52f),
            pdfLine("07:00 - 09:00", 704.1f, 466.0f, 6f, 40f),
            pdfLine("Edificio: CI", 707.5f, 478.0f, 6f, 30f),
            pdfLine("Salón: 000", 707.5f, 484.0f, 6f, 30f),

            // Row 4: 6NM61
            pdfLine("6NM61", 35.3f, 509.0f, 6f, 20f),
            pdfLine("N604 - REDES Y CONECTIVIDAD", 61.9f, 508.5f, 5f, 88f),
            pdfLine("7.00", 236.0f, 508.5f, 5f, 12f),
            pdfLine("CUEVAS ESCOBAR SUSANA", 258.8f, 508.5f, 5f, 72f),
            pdfLine("11:00 - 13:00", 382.4f, 500.0f, 6f, 40f),
            pdfLine("Edificio: CI", 385.8f, 512.0f, 6f, 30f),
            pdfLine("Salón: 000", 385.8f, 518.0f, 6f, 30f),

            // Row 5: 6NM61 Programación Móvil
            pdfLine("6NM61", 35.3f, 543.0f, 6f, 20f),
            pdfLine("N607 - PROGRAMACIÓN MÓVIL", 61.9f, 542.5f, 5f, 82f),
            pdfLine("6.00", 236.0f, 542.5f, 5f, 12f),
            pdfLine("AGUILAR GARCÍA ÁNGEL", 258.8f, 542.5f, 5f, 68f),
            pdfLine("09:00 - 11:00", 462.9f, 534.0f, 6f, 40f),
            pdfLine("Edificio: CI", 466.2f, 546.0f, 6f, 30f),
            pdfLine("Salón: 000", 466.2f, 552.0f, 6f, 30f),

            // Row 6: 6NM63
            pdfLine("6NM63", 35.3f, 577.0f, 6f, 20f),
            pdfLine("N606 - PRUEBAS", 61.9f, 576.5f, 5f, 46f),
            pdfLine("6.00", 236.0f, 576.5f, 5f, 12f),
            pdfLine("MARES ROMERO", 258.8f, 573.5f, 5f, 42f),
            pdfLine("MA. EUGENIA", 258.8f, 579.5f, 5f, 40f),
            pdfLine("13:00 - 15:00", 462.9f, 568.0f, 6f, 40f),
            pdfLine("Edificio: CI", 466.2f, 580.0f, 6f, 30f),
            pdfLine("Salón: 000", 466.2f, 586.0f, 6f, 30f),

            // Row 7: 6TV60
            pdfLine("6TV60", 36.1f, 611.0f, 6f, 20f),
            pdfLine("T606 - ECONOMÍA DE LA INGENIERÍA", 61.9f, 610.5f, 5f, 102f),
            pdfLine("7.00", 236.0f, 610.5f, 5f, 12f),
            pdfLine("CISNEROS MOLINA FIDEL", 258.8f, 610.5f, 5f, 70f),
            pdfLine("16:00 - 18:00", 382.4f, 602.0f, 6f, 40f),
            pdfLine("Edificio: CI", 385.8f, 614.0f, 6f, 30f),
            pdfLine("Salón: 000", 385.8f, 620.0f, 6f, 30f)
        )

        val result = useCase(listOf(page))

        assertEquals(7, result.sessions.size)
        val subjects = result.sessions.map { it.subjectName }.toSet()
        assertEquals(
            setOf(
                "DISPOSITIVOS PROGRAMABLES",
                "HACKEO ÉTICO (INFORMÁTICA)",
                "FUNDAMENTOS DE IA",
                "REDES Y CONECTIVIDAD",
                "PROGRAMACIÓN MÓVIL",
                "PRUEBAS",
                "ECONOMÍA DE LA INGENIERÍA"
            ),
            subjects
        )
        assertEquals("MARES ROMERO MA. EUGENIA", result.sessions.first { it.groupCode == "6NM63" }.professor)
        assertEquals("ANDRADE CEDILLO MARCO FERNANDO", result.sessions.first { it.groupCode == "6NM60" }.professor)
    }
}
