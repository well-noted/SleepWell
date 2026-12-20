package com.wellnoted.sleeptimer.sleep

import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Builds a real Excel workbook (.xlsx) from the sleep history, with no library: an .xlsx is a zip of
 * XML parts. Two sheets: "Nights" (one row per session, with native bar charts of time asleep and of
 * pickups/snoozes) and "Summary". Dates and times are real Excel dates so they sort and filter.
 */
object XlsxExport {
    private const val NIGHTS = "Nights"
    private const val SUMMARY = "Summary"

    // Style indexes into cellXfs below.
    private const val S_DEFAULT = 0
    private const val S_DATETIME = 1
    private const val S_NUMBER = 2
    private const val S_HEADER = 3
    private const val S_TIME = 4

    private val EXCEL_EPOCH = LocalDateTime.of(1899, 12, 30, 0, 0)

    fun build(sessions: List<SleepSession>, now: Long, zone: ZoneId): ByteArray {
        val done = sessions.filter { !it.isOpen }.sortedBy { it.startedAt }
        val hasCharts = done.isNotEmpty()
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun put(name: String, body: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(body.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            put("[Content_Types].xml", contentTypes(hasCharts))
            put("_rels/.rels", ROOT_RELS)
            put("xl/workbook.xml", workbook())
            put("xl/_rels/workbook.xml.rels", WORKBOOK_RELS)
            put("xl/styles.xml", STYLES)
            put("xl/worksheets/sheet1.xml", nightsSheet(done, now, zone, hasCharts))
            put("xl/worksheets/sheet2.xml", summarySheet(done, now, zone))
            if (hasCharts) {
                put("xl/worksheets/_rels/sheet1.xml.rels", rels("rId1" to ("drawing" to "/xl/drawings/drawing1.xml")))
                put("xl/drawings/drawing1.xml", drawing())
                put(
                    "xl/drawings/_rels/drawing1.xml.rels",
                    rels("rId1" to ("chart" to "/xl/charts/chart1.xml"), "rId2" to ("chart" to "/xl/charts/chart2.xml")),
                )
                val last = done.size + 1
                put(
                    "xl/charts/chart1.xml",
                    barChart(
                        title = "Time asleep",
                        valueAxisTitle = "Hours",
                        lastRow = last,
                        series = listOf(Series("D", "8F9BFF")),
                        legend = false,
                    ),
                )
                put(
                    "xl/charts/chart2.xml",
                    barChart(
                        title = "Phone pickups and snoozes",
                        valueAxisTitle = "Count",
                        lastRow = last,
                        series = listOf(Series("E", "6C63E8"), Series("F", "FFB74D")),
                        legend = true,
                        integerAxis = true,
                    ),
                )
            }
        }
        return out.toByteArray()
    }

    // ---- sheets

    private fun nightsSheet(done: List<SleepSession>, now: Long, zone: ZoneId, hasCharts: Boolean): String {
        val sb = StringBuilder(XML_HEADER)
        sb.append("""<worksheet xmlns="$NS_MAIN" xmlns:r="$NS_REL">""")
        sb.append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        sb.append("""<cols>""")
        listOf(12, 18, 18, 9, 9, 9, 13, 11).forEachIndexed { i, w ->
            sb.append("""<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>""")
        }
        sb.append("""</cols><sheetData>""")
        val headers = listOf("Night", "Fell asleep", "Woke up", "Hours", "Pickups", "Snoozes", "Woke by", "Timer (min)")
        sb.append("""<row r="1">""")
        headers.forEachIndexed { c, h -> sb.append(text(ref(c, 1), h, S_HEADER)) }
        sb.append("</row>")
        done.forEachIndexed { i, s ->
            val r = i + 2
            sb.append("""<row r="$r">""")
            sb.append(text(ref(0, r), SleepMath.dayOf(s, now, zone).toString(), S_DEFAULT))
            sb.append(number(ref(1, r), serial(s.startedAt, zone), S_DATETIME))
            sb.append(number(ref(2, r), serial(s.endedAt!!, zone), S_DATETIME))
            sb.append(number(ref(3, r), s.durationMs(now) / 3_600_000.0, S_NUMBER))
            sb.append(number(ref(4, r), s.pickups.size.toDouble(), S_DEFAULT))
            sb.append(number(ref(5, r), s.snoozes.toDouble(), S_DEFAULT))
            sb.append(text(ref(6, r), s.wakeSource?.name?.lowercase().orEmpty(), S_DEFAULT))
            s.timerMinutes?.let { sb.append(number(ref(7, r), it.toDouble(), S_DEFAULT)) }
            sb.append("</row>")
        }
        sb.append("</sheetData>")
        if (hasCharts) sb.append("""<drawing r:id="rId1"/>""")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun summarySheet(done: List<SleepSession>, now: Long, zone: ZoneId): String {
        val today = LocalDate.now(zone)
        val first = done.firstOrNull()?.let { SleepMath.dayOf(it, now, zone) } ?: today
        val days = (ChronoUnit.DAYS.between(first, today) + 1).toInt().coerceAtLeast(1)
        val sum = SleepMath.summarize(done, today, days, now, zone)
        fun clock(m: Int?) = m?.let { (it / 60).toString().padStart(2, '0') + ":" + (it % 60).toString().padStart(2, '0') }.orEmpty()
        val rows = listOf<Pair<String, Any>>(
            "Sessions counted" to sum.nights,
            "Average sleep (hours)" to round2(sum.averageMs / 3_600_000.0),
            "Longest (hours)" to round2(sum.longestMs / 3_600_000.0),
            "Shortest (hours)" to round2(sum.shortestMs / 3_600_000.0),
            "Usually asleep by" to clock(sum.averageStartMinuteOfDay),
            "Usually awake at" to clock(sum.averageEndMinuteOfDay),
            "Bedtime regularity (± minutes)" to (sum.startSpreadMinutes ?: ""),
            "Average phone pickups per night" to round2(sum.averagePickups),
            "Average snoozes per night" to round2(sum.averageSnoozes),
            "Note" to "Sleep starts when the sleep timer ends, so times are estimates.",
        )
        val sb = StringBuilder(XML_HEADER)
        sb.append("""<worksheet xmlns="$NS_MAIN"><cols><col min="1" max="1" width="36" customWidth="1"/><col min="2" max="2" width="22" customWidth="1"/></cols><sheetData>""")
        rows.forEachIndexed { i, (label, value) ->
            val r = i + 1
            sb.append("""<row r="$r">""").append(text(ref(0, r), label, S_HEADER))
            when (value) {
                is Number -> sb.append(number(ref(1, r), value.toDouble(), S_DEFAULT))
                else -> sb.append(text(ref(1, r), value.toString(), S_DEFAULT))
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    // ---- charts

    private class Series(val column: String, val color: String)

    private fun barChart(title: String, valueAxisTitle: String, lastRow: Int, series: List<Series>, legend: Boolean, integerAxis: Boolean = false): String {
        val sb = StringBuilder(XML_HEADER)
        sb.append("""<c:chartSpace xmlns:c="$NS_CHART" xmlns:a="$NS_DRAW"><c:roundedCorners val="0"/><c:chart>""")
        sb.append("<c:title>${richText(title)}<c:overlay val=\"0\"/></c:title><c:autoTitleDeleted val=\"0\"/><c:plotArea><c:layout/>")
        sb.append("""<c:barChart><c:barDir val="col"/><c:grouping val="clustered"/><c:varyColors val="0"/>""")
        series.forEachIndexed { i, s ->
            sb.append("""<c:ser><c:idx val="$i"/><c:order val="$i"/>""")
            sb.append("""<c:tx><c:strRef><c:f>'$NIGHTS'!${'$'}${s.column}${'$'}1</c:f></c:strRef></c:tx>""")
            sb.append("""<c:spPr><a:solidFill><a:srgbClr val="${s.color}"/></a:solidFill></c:spPr><c:invertIfNegative val="0"/>""")
            sb.append("""<c:cat><c:strRef><c:f>'$NIGHTS'!${'$'}A${'$'}2:${'$'}A${'$'}$lastRow</c:f></c:strRef></c:cat>""")
            sb.append("""<c:val><c:numRef><c:f>'$NIGHTS'!${'$'}${s.column}${'$'}2:${'$'}${s.column}${'$'}$lastRow</c:f></c:numRef></c:val></c:ser>""")
        }
        sb.append("""<c:gapWidth val="60"/><c:axId val="111"/><c:axId val="222"/></c:barChart>""")
        sb.append(
            """<c:catAx><c:axId val="111"/><c:scaling><c:orientation val="minMax"/></c:scaling><c:delete val="0"/><c:axPos val="b"/>""" +
                """<c:title>${richText("Night")}<c:overlay val="0"/></c:title><c:numFmt formatCode="General" sourceLinked="0"/>""" +
                """<c:majorTickMark val="none"/><c:minorTickMark val="none"/><c:tickLblPos val="nextTo"/><c:crossAx val="222"/><c:crosses val="autoZero"/>""" +
                """<c:auto val="1"/><c:lblAlgn val="ctr"/><c:lblOffset val="100"/><c:noMultiLvlLbl val="0"/></c:catAx>""",
        )
        val fmt = if (integerAxis) "0" else "0.0"
        sb.append(
            """<c:valAx><c:axId val="222"/><c:scaling><c:orientation val="minMax"/><c:min val="0"/></c:scaling><c:delete val="0"/><c:axPos val="l"/>""" +
                """<c:majorGridlines><c:spPr><a:ln w="6350"><a:solidFill><a:srgbClr val="D9D9D9"/></a:solidFill></a:ln></c:spPr></c:majorGridlines>""" +
                """<c:title>${richText(valueAxisTitle)}<c:overlay val="0"/></c:title><c:numFmt formatCode="$fmt" sourceLinked="0"/>""" +
                """<c:majorTickMark val="none"/><c:minorTickMark val="none"/><c:tickLblPos val="nextTo"/><c:crossAx val="111"/><c:crosses val="autoZero"/>""" +
                """<c:crossBetween val="between"/></c:valAx>""",
        )
        sb.append("</c:plotArea>")
        if (legend) sb.append("""<c:legend><c:legendPos val="b"/><c:overlay val="0"/></c:legend>""")
        sb.append("""<c:plotVisOnly val="1"/><c:dispBlanksAs val="gap"/></c:chart></c:chartSpace>""")
        return sb.toString()
    }

    private fun richText(text: String) =
        """<c:tx><c:rich><a:bodyPr/><a:p><a:pPr><a:defRPr/></a:pPr><a:r><a:t>${esc(text)}</a:t></a:r></a:p></c:rich></c:tx>"""

    private fun drawing(): String {
        fun anchor(id: Int, rId: String, col: Int, row: Int) =
            """<xdr:oneCellAnchor><xdr:from><xdr:col>$col</xdr:col><xdr:colOff>0</xdr:colOff><xdr:row>$row</xdr:row><xdr:rowOff>0</xdr:rowOff></xdr:from>""" +
                """<xdr:ext cx="6480000" cy="3240000"/><xdr:graphicFrame macro=""><xdr:nvGraphicFramePr><xdr:cNvPr id="$id" name="Chart $id"/><xdr:cNvGraphicFramePr/></xdr:nvGraphicFramePr>""" +
                """<xdr:xfrm><a:off x="0" y="0"/><a:ext cx="0" cy="0"/></xdr:xfrm><a:graphic><a:graphicData uri="$NS_CHART">""" +
                """<c:chart xmlns:c="$NS_CHART" xmlns:r="$NS_REL" r:id="$rId"/></a:graphicData></a:graphic></xdr:graphicFrame><xdr:clientData/></xdr:oneCellAnchor>"""
        return XML_HEADER + """<xdr:wsDr xmlns:xdr="$NS_XDR" xmlns:a="$NS_DRAW">""" + anchor(2, "rId1", 9, 1) + anchor(3, "rId2", 9, 19) + "</xdr:wsDr>"
    }

    // ---- package plumbing

    private fun contentTypes(hasCharts: Boolean): String {
        val sb = StringBuilder(XML_HEADER)
        sb.append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        sb.append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/>""")
        sb.append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        sb.append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        sb.append("""<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        sb.append("""<Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        if (hasCharts) {
            sb.append("""<Override PartName="/xl/drawings/drawing1.xml" ContentType="application/vnd.openxmlformats-officedocument.drawing+xml"/>""")
            sb.append("""<Override PartName="/xl/charts/chart1.xml" ContentType="application/vnd.openxmlformats-officedocument.drawingml.chart+xml"/>""")
            sb.append("""<Override PartName="/xl/charts/chart2.xml" ContentType="application/vnd.openxmlformats-officedocument.drawingml.chart+xml"/>""")
        }
        return sb.append("</Types>").toString()
    }

    private fun workbook() = XML_HEADER +
        """<workbook xmlns="$NS_MAIN" xmlns:r="$NS_REL"><sheets>""" +
        """<sheet name="$NIGHTS" sheetId="1" r:id="rId1"/><sheet name="$SUMMARY" sheetId="2" r:id="rId2"/></sheets></workbook>"""

    private fun rels(vararg items: Pair<String, Pair<String, String>>): String {
        val sb = StringBuilder(XML_HEADER).append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        items.forEach { (id, v) ->
            sb.append("""<Relationship Id="$id" Type="$NS_REL/${v.first}" Target="${v.second}"/>""")
        }
        return sb.append("</Relationships>").toString()
    }

    // ---- cells

    private fun ref(col: Int, row: Int): String {
        var c = col
        var letters = ""
        do {
            letters = ('A' + c % 26) + letters
            c = c / 26 - 1
        } while (c >= 0)
        return "$letters$row"
    }

    private fun text(ref: String, value: String, style: Int) =
        """<c r="$ref" s="$style" t="inlineStr"><is><t xml:space="preserve">${esc(value)}</t></is></c>"""

    private fun number(ref: String, value: Double, style: Int) = """<c r="$ref" s="$style"><v>$value</v></c>"""

    /** Excel date serial (days since 1899-12-30) of the local wall-clock time. */
    fun serial(epochMs: Long, zone: ZoneId): Double {
        val local = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDateTime()
        return ChronoUnit.SECONDS.between(EXCEL_EPOCH, local) / 86_400.0
    }

    private fun round2(v: Double) = Math.round(v * 100) / 100.0

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private const val XML_HEADER = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""
    private const val NS_MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val NS_REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val NS_CHART = "http://schemas.openxmlformats.org/drawingml/2006/chart"
    private const val NS_DRAW = "http://schemas.openxmlformats.org/drawingml/2006/main"
    private const val NS_XDR = "http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing"

    private const val ROOT_RELS = XML_HEADER +
        """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
        """<Relationship Id="rId1" Type="$NS_REL/officeDocument" Target="xl/workbook.xml"/></Relationships>"""

    private const val WORKBOOK_RELS = XML_HEADER +
        """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
        """<Relationship Id="rId1" Type="$NS_REL/worksheet" Target="/xl/worksheets/sheet1.xml"/>""" +
        """<Relationship Id="rId2" Type="$NS_REL/worksheet" Target="/xl/worksheets/sheet2.xml"/>""" +
        """<Relationship Id="rId3" Type="$NS_REL/styles" Target="styles.xml"/></Relationships>"""

    private const val STYLES = XML_HEADER +
        """<styleSheet xmlns="$NS_MAIN">""" +
        """<numFmts count="2"><numFmt numFmtId="164" formatCode="yyyy\-mm\-dd\ hh:mm"/><numFmt numFmtId="165" formatCode="hh:mm"/></numFmts>""" +
        """<fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts>""" +
        """<fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>""" +
        """<fill><patternFill patternType="solid"><fgColor rgb="FFE3E6FF"/><bgColor indexed="64"/></patternFill></fill></fills>""" +
        """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
        """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
        """<cellXfs count="5">""" +
        """<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""" +
        """<xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
        """<xf numFmtId="2" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
        """<xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>""" +
        """<xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
        """</cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>"""
}
