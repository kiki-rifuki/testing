package com.example.salestracker.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.salestracker.data.Sale
import org.dhatim.fastexcel.Workbook
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream

object XlsxExporter {
    fun write(out: OutputStream, sales: List<Sale>, total: Long) {
        Workbook(out, "Seller Track", "1.0").use { workbook ->
            val sheet = workbook.newWorksheet("Sales")
            val headers = listOf("Date", "Item", "Quantity", "Amount", "Note")
            headers.forEachIndexed { column, title ->
                sheet.value(0, column, title)
                sheet.style(0, column).bold().set()
            }
            sales.forEachIndexed { index, sale ->
                val row = index + 1
                val serial = LocalDate.parse(sale.date).toEpochDay() + 25569
                sheet.value(row, 0, serial)
                sheet.style(row, 0).format("yyyy-mm-dd").set()
                sheet.value(row, 1, sale.itemName)
                sheet.value(row, 2, sale.quantity)
                sheet.value(row, 3, sale.amount)
                sheet.style(row, 3).format("\"Rp\" #,##0").set()
                sheet.value(row, 4, sale.note)
            }
            val totalRow = sales.size + 1
            sheet.value(totalRow, 0, "Grand Total")
            sheet.style(totalRow, 0).bold().set()
            sheet.value(totalRow, 3, total)
            sheet.style(totalRow, 3).bold().format("\"Rp\" #,##0").set()
            sheet.width(0, 12.0)
            sheet.width(1, 28.0)
            sheet.width(2, 10.0)
            sheet.width(3, 16.0)
            sheet.width(4, 24.0)
            workbook.finish()
        }
        out.flush()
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
}
