package com.example.salestracker.util

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

data class ImportTable(val headers: List<String>, val rows: List<List<String>>) {
    fun cell(row: List<String>, column: Int?): String =
        column?.let { row.getOrNull(it) }.orEmpty().trim()
}

data class ImportMapping(
    val date: Int,
    val item: Int,
    val quantity: Int,
    val price: Int,
    val total: Int? = null,
    val orderId: Int? = null,
    val note: Int? = null
)

data class ParsedSale(
    val date: String,
    val itemName: String,
    val quantity: Int,
    val unitPrice: Long,
    val total: Long,
    val note: String,
    val orderId: String?
)

fun parseCsv(text: String): ImportTable {
    val clean = text.removePrefix("\uFEFF")
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val field = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < clean.length) {
        val c = clean[i]
        if (inQuotes) {
            if (c == '"') {
                if (i + 1 < clean.length && clean[i + 1] == '"') {
                    field.append('"')
                    i++
                } else {
                    inQuotes = false
                }
            } else {
                field.append(c)
            }
        } else {
            when (c) {
                '"' -> inQuotes = true
                ',' -> {
                    row.add(field.toString())
                    field.setLength(0)
                }
                '\n' -> {
                    row.add(field.toString())
                    field.setLength(0)
                    rows.add(row)
                    row = mutableListOf()
                }
                '\r' -> Unit
                else -> field.append(c)
            }
        }
        i++
    }
    if (field.isNotEmpty() || row.isNotEmpty()) {
        row.add(field.toString())
        rows.add(row)
    }
    val nonEmpty = rows.filter { r -> r.any { it.isNotBlank() } }
    val headers = nonEmpty.firstOrNull().orEmpty().map { it.trim() }
    return ImportTable(headers, nonEmpty.drop(1))
}

fun parseXlsx(input: InputStream): ImportTable {
    val entries = mutableMapOf<String, ByteArray>()
    ZipInputStream(input).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            if (!entry.isDirectory && entry.name.startsWith("xl/") && entry.name.endsWith(".xml")) {
                entries[entry.name] = zip.readBytes()
            }
        }
    }
    val shared = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
    val sheetBytes = entries["xl/worksheets/sheet1.xml"]
        ?: entries.entries.filter { it.key.startsWith("xl/worksheets/") }
            .minByOrNull { it.key }?.value
        ?: return ImportTable(emptyList(), emptyList())
    val allRows = parseSheet(sheetBytes, shared)
        .filter { r -> r.any { it.isNotBlank() } }
    val headers = allRows.firstOrNull().orEmpty()
    return ImportTable(headers, allRows.drop(1))
}

private fun newDocument(bytes: ByteArray) =
    try {
        DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    } catch (_: Exception) {
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

private fun parseSharedStrings(bytes: ByteArray): List<String> {
    val doc = newDocument(bytes)
    val nodes = doc.getElementsByTagName("si")
    val result = mutableListOf<String>()
    for (i in 0 until nodes.length) {
        result.add(nodes.item(i).textContent.orEmpty())
    }
    return result
}

private fun columnIndex(ref: String): Int {
    var result = 0
    for (ch in ref) {
        if (ch.isLetter()) {
            result = result * 26 + (ch.uppercaseChar() - 'A' + 1)
        } else {
            break
        }
    }
    return result - 1
}

private fun parseSheet(bytes: ByteArray, shared: List<String>): List<List<String>> {
    val doc = newDocument(bytes)
    val rows = mutableListOf<List<String>>()
    val rowNodes = doc.getElementsByTagName("row")
    for (r in 0 until rowNodes.length) {
        val rowNode = rowNodes.item(r)
        val cells = mutableListOf<String>()
        val children = rowNode.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeName != "c") continue
            val element = node as org.w3c.dom.Element
            val ref = element.getAttribute("r")
            val col = if (ref.isNotBlank()) columnIndex(ref) else cells.size
            while (cells.size <= col) cells.add("")
            val type = element.getAttribute("t")
            val value = when (type) {
                "inlineStr" -> element.textContent.orEmpty()
                "s" -> {
                    val index = element.getElementsByTagName("v").item(0)?.textContent?.toIntOrNull()
                    index?.let { shared.getOrNull(it) }.orEmpty()
                }
                else -> element.getElementsByTagName("v").item(0)?.textContent.orEmpty()
            }
            cells[col] = value
        }
        rows.add(cells)
    }
    return rows
}

private val datePatterns = listOf(
    "yyyy-MM-dd",
    "yyyy/MM/dd",
    "dd/MM/yyyy",
    "d/M/yyyy",
    "dd-MM-yyyy",
    "dd MMM yyyy",
    "dd MMMM yyyy",
    "yyyy-MM-dd HH:mm:ss",
    "yyyy-MM-dd'T'HH:mm:ss"
)

fun parseDate(raw: String): String? {
    val value = raw.trim()
    if (value.isEmpty()) return null
    for (pattern in datePatterns) {
        try {
            return LocalDate.parse(value, DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH)).toString()
        } catch (_: DateTimeParseException) {
        }
    }
    val serial = value.toDoubleOrNull()
    if (serial != null && serial >= 20000.0 && serial <= 80000.0) {
        return LocalDate.ofEpochDay(serial.toLong() - 25569L).toString()
    }
    return null
}

fun guessMapping(headers: List<String>): ImportMapping {
    fun find(vararg keys: String): Int =
        headers.indexOfFirst { header -> keys.any { key -> header.lowercase(Locale.ROOT).contains(key) } }

    val date = find("date", "tanggal", "waktu")
    val item = find("item", "product", "produk", "nama", "name")
    val quantity = find("qty", "quantity", "jumlah")
    val price = find("price", "harga", "unit")
    val total = find("total").takeIf { it != price } ?: -1
    val orderId = find("order", "pesanan", "invoice", "pesan")
    val note = find("note", "catatan", "keterangan")
    return ImportMapping(date, item, quantity, price, total.takeIf { it >= 0 }, orderId.takeIf { it >= 0 }, note.takeIf { it >= 0 })
}

fun buildSales(table: ImportTable, mapping: ImportMapping): Pair<List<ParsedSale>, Int> {
    val sales = mutableListOf<ParsedSale>()
    var failed = 0
    table.rows.forEach { row ->
        val date = parseDate(table.cell(row, mapping.date))
        val name = table.cell(row, mapping.item)
        val quantity = parseQuantity(table.cell(row, mapping.quantity))
        val price = parseMoney(table.cell(row, mapping.price))
        val rawTotal = table.cell(row, mapping.total)
        val total = if (rawTotal.isEmpty()) null else parseMoney(rawTotal)
        val orderId = table.cell(row, mapping.orderId).takeIf { it.isNotEmpty() }
        when {
            date == null || name.isEmpty() || quantity == null || price == null || price < 0 ||
                (rawTotal.isNotEmpty() && (total == null || total < 0)) -> failed++
            else -> sales.add(
                ParsedSale(
                    date = date,
                    itemName = name,
                    quantity = quantity,
                    unitPrice = price,
                    total = total ?: (price * quantity),
                    note = table.cell(row, mapping.note),
                    orderId = orderId
                )
            )
        }
    }
    return sales to failed
}

fun withoutExistingOrders(sales: List<ParsedSale>, existing: Set<String>): List<ParsedSale> {
    val seen = existing.toMutableSet()
    return sales.filter { sale ->
        val id = sale.orderId ?: return@filter true
        seen.add(id)
    }
}
