package com.example.salestracker.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.salestracker.data.Sale
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object XlsxExporter {
    fun write(out: OutputStream, sales: List<Sale>, total: Long) {
        val zip = ZipOutputStream(out)
        fun entry(name: String, content: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(content.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        entry("[Content_Types].xml", CONTENT_TYPES)
        entry("_rels/.rels", ROOT_RELS)
        entry("xl/workbook.xml", WORKBOOK)
        entry("xl/_rels/workbook.xml.rels", WORKBOOK_RELS)
        entry("xl/styles.xml", STYLES)
        entry("xl/worksheets/sheet1.xml", sheetXml(sales, total))
        zip.finish()
        zip.flush()
    }

    fun exportFile(dir: File, sales: List<Sale>, from: String, to: String, total: Long): File {
        require(sales.isNotEmpty()) { "no sales" }
        val file = File(dir, "sales_${from}_$to.xlsx")
        try {
            FileOutputStream(file).use { out ->
                write(out, sales, total)
            }
            validate(file, sales.size)
        } catch (e: Exception) {
            file.delete()
            throw e
        }
        return file
    }

    fun export(context: Context, sales: List<Sale>, from: String, to: String, total: Long): Uri {
        val file = exportFile(context.cacheDir, sales, from, to, total)
        return FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
    }

    private fun validate(file: File, saleCount: Int) {
        check(file.length() > 0) { "empty file" }
        var hasSheet = false
        ZipInputStream(file.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "xl/worksheets/sheet1.xml") {
                    hasSheet = true
                    break
                }
            }
        }
        check(hasSheet) { "missing sheet" }
        val table = file.inputStream().use { parseXlsx(it) }
        check(table.headers.isNotEmpty()) { "missing header" }
        check(table.rows.size >= saleCount + 1) { "missing rows" }
    }

    private fun sheetXml(sales: List<Sale>, total: Long): String {
        val rows = StringBuilder()
        rows.append("<row r=\"1\">")
        listOf("Date", "Item", "Quantity", "Amount", "Note").forEachIndexed { index, title ->
            rows.append(textCell("${column(index)}1", title, 1))
        }
        rows.append("</row>")
        sales.forEachIndexed { index, sale ->
            val row = index + 2
            val serial = LocalDate.parse(sale.date).toEpochDay() + 25569
            rows.append("<row r=\"$row\">")
            rows.append(numberCell("A$row", serial, 2))
            rows.append(textCell("B$row", sale.itemName, 0))
            rows.append(numberCell("C$row", sale.quantity.toLong(), 0))
            rows.append(numberCell("D$row", sale.amount, 3))
            rows.append(textCell("E$row", sale.note, 0))
            rows.append("</row>")
        }
        val totalRow = sales.size + 2
        rows.append("<row r=\"$totalRow\">")
        rows.append(textCell("A$totalRow", "Grand Total", 1))
        rows.append(numberCell("D$totalRow", total, 4))
        rows.append("</row>")
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
            "<cols><col min=\"1\" max=\"1\" width=\"12\" customWidth=\"1\"/>" +
            "<col min=\"2\" max=\"2\" width=\"28\" customWidth=\"1\"/>" +
            "<col min=\"3\" max=\"3\" width=\"10\" customWidth=\"1\"/>" +
            "<col min=\"4\" max=\"4\" width=\"16\" customWidth=\"1\"/>" +
            "<col min=\"5\" max=\"5\" width=\"24\" customWidth=\"1\"/></cols>" +
            "<sheetData>$rows</sheetData></worksheet>"
    }

    private fun column(index: Int): String = ('A' + index).toString()

    private fun textCell(ref: String, value: String, style: Int): String =
        "<c r=\"$ref\" t=\"inlineStr\" s=\"$style\"><is><t xml:space=\"preserve\">${escape(value)}</t></is></c>"

    private fun numberCell(ref: String, value: Long, style: Int): String =
        "<c r=\"$ref\" s=\"$style\"><v>$value</v></c>"

    private fun escape(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private const val CONTENT_TYPES = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
        "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
        "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
        "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
        "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
        "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
        "</Types>"

    private const val ROOT_RELS = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
        "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
        "</Relationships>"

    private const val WORKBOOK = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
        "<sheets><sheet name=\"Sales\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>"

    private const val WORKBOOK_RELS = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
        "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
        "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
        "</Relationships>"

    private const val STYLES = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
        "<numFmts count=\"2\"><numFmt numFmtId=\"164\" formatCode=\"yyyy-mm-dd\"/>" +
        "<numFmt numFmtId=\"165\" formatCode=\"&quot;Rp&quot; #,##0\"/></numFmts>" +
        "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
        "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>" +
        "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill>" +
        "<fill><patternFill patternType=\"gray125\"/></fill></fills>" +
        "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
        "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
        "<cellXfs count=\"5\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
        "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>" +
        "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
        "<xf numFmtId=\"165\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
        "<xf numFmtId=\"165\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyNumberFormat=\"1\"/>" +
        "</cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>"
}
