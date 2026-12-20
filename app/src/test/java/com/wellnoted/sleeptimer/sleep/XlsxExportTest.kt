package com.wellnoted.sleeptimer.sleep

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.zip.ZipInputStream

class XlsxExportTest {
    private val zone = ZoneId.of("America/New_York")
    private fun at(d: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2026, 3, d, h, m, 0, 0, zone).toInstant().toEpochMilli()
    private val now = at(20, 12)

    private fun entries(bytes: ByteArray): Map<String, String> {
        val out = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { z ->
            generateSequence { z.nextEntry }.forEach { e -> out[e.name] = z.readBytes().toString(Charsets.UTF_8) }
        }
        return out
    }

    private val sessions = listOf(
        SleepSession(at(1, 23), at(2, 7), WakeSource.ALARM, 30, listOf(at(2, 3)), snoozes = 1),
        SleepSession(at(2, 23, 30), at(3, 6, 45), WakeSource.MANUAL, null),
        SleepSession(now - 3_600_000), // still open: not exported
    )

    @Test
    fun containsEveryPartExcelNeeds() {
        val e = entries(XlsxExport.build(sessions, now, zone))
        listOf(
            "[Content_Types].xml", "_rels/.rels", "xl/workbook.xml", "xl/_rels/workbook.xml.rels", "xl/styles.xml",
            "xl/worksheets/sheet1.xml", "xl/worksheets/sheet2.xml", "xl/drawings/drawing1.xml", "xl/charts/chart1.xml", "xl/charts/chart2.xml",
        ).forEach { assertTrue("missing $it", it in e) }
    }

    @Test
    fun rowsHoldRealDatesDurationsAndCounts() {
        val sheet = entries(XlsxExport.build(sessions, now, zone))["xl/worksheets/sheet1.xml"]!!
        assertTrue(sheet.contains("<t xml:space=\"preserve\">2026-03-02</t>"))
        assertTrue(sheet.contains("<v>8.0</v>")) // 23:00 to 07:00
        assertTrue(sheet.contains("<v>7.25</v>")) // 23:30 to 06:45
        assertTrue(sheet.contains(">alarm<"))
        assertTrue(!sheet.contains("r=\"4\"")) // the open session isn't a row
    }

    @Test
    fun chartsPointAtTheDataRange() {
        val e = entries(XlsxExport.build(sessions, now, zone))
        val c1 = e["xl/charts/chart1.xml"]!!
        assertTrue(c1.contains("'Nights'!\$D\$2:\$D\$3"))
        assertTrue(c1.contains("'Nights'!\$A\$2:\$A\$3"))
        assertTrue(e["xl/charts/chart2.xml"]!!.contains("'Nights'!\$F\$2:\$F\$3"))
    }

    @Test
    fun emptyHistoryStillMakesAValidWorkbookWithoutCharts() {
        val e = entries(XlsxExport.build(emptyList(), now, zone))
        assertTrue("xl/charts/chart1.xml" !in e)
        assertTrue(!e["xl/worksheets/sheet1.xml"]!!.contains("<drawing"))
    }

    @Test
    fun excelSerialsAreLocalWallClockDays() {
        // 2026-03-02 00:00 is 46083 days after 1899-12-30.
        assertEquals(46083.0, XlsxExport.serial(at(2, 0), zone), 1e-9)
        assertEquals(46083.5, XlsxExport.serial(at(2, 12), zone), 1e-9)
    }

    @Test
    fun writesASampleForManualValidation() {
        // Open this in Excel or LibreOffice to eyeball the charts.
        val dir = File("build/xlsx-sample").apply { mkdirs() }
        val many = (1..14).map { d ->
            SleepSession(at(d, 22 + d % 2, 15 * (d % 4)), at(d + 1, 5 + d % 3, 30), WakeSource.ALARM, 30, List(d % 4) { at(d + 1, 2 + it) }, snoozes = d % 3)
        }
        File(dir, "sleepwell-sample.xlsx").writeBytes(XlsxExport.build(many, now, zone))
    }
}
