package com.example.salestracker

import com.example.salestracker.data.Sale
import com.example.salestracker.util.XlsxExporter
import com.example.salestracker.util.parseXlsx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class XlsxExporterTest {
    @Test
    fun exportsHeaderRowsAndTotal() {
        val dir = Files.createTempDirectory("xlsx").toFile()
        try {
            val sales = listOf(
                Sale(date = "2026-12-01", itemName = "Indomie", quantity = 2, amount = 10_000),
                Sale(date = "2026-12-02", itemName = "Teh Botol", quantity = 1, amount = 5_000)
            )
            val file = XlsxExporter.exportFile(dir, sales, "2026-12-01", "2026-12-02", 15_000)
            assertTrue(file.length() > 0)
            val table = file.inputStream().use { parseXlsx(it) }
            assertEquals(listOf("Date", "Item", "Quantity", "Amount", "Note"), table.headers)
            assertEquals(3, table.rows.size)
            assertEquals("Indomie", table.rows[0][1])
            assertEquals("2", table.rows[0][2])
            assertEquals("10000", table.rows[0][3])
            assertEquals("Teh Botol", table.rows[1][1])
            assertEquals("Grand Total", table.rows[2][0])
            assertEquals("15000", table.rows[2][3])
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun emptyListCreatesNoFile() {
        val dir = Files.createTempDirectory("xlsx").toFile()
        try {
            assertThrows(IllegalArgumentException::class.java) {
                XlsxExporter.exportFile(dir, emptyList(), "2026-12-01", "2026-12-02", 0)
            }
            assertEquals(0, dir.listFiles()?.size ?: 0)
        } finally {
            dir.deleteRecursively()
        }
    }
}
