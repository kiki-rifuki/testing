package com.example.salestracker.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.salestracker.data.Sale
import org.dhatim.fastexcel.Workbook
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

object XlsxExporter {
    fun export(context: Context, sales: List<Sale>, from: String, to: String, total: Long): Uri {
        val file = File(context.cacheDir, "sales_${from}_$to.xlsx")
        FileOutputStream(file).use { out ->
            val workbook = Workbook(out, "Seller Track", "1.0")
            val sheet = workbook.newWorksheet("Sales")
            val headers = listOf("Date", "Item", "Quantity", "Unit Price", "Total", "Note", "Order ID")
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
                sheet.value(row, 3, sale.unitPrice)
                sheet.style(row, 3).format("#,##0").set()
                sheet.value(row, 4, sale.total)
                sheet.style(row, 4).format("#,##0").set()
                sheet.value(row, 5, sale.note)
                sheet.value(row, 6, sale.orderId.orEmpty())
            }
            val totalRow = sales.size + 1
            sheet.value(totalRow, 0, "Grand Total")
            sheet.style(totalRow, 0).bold().set()
            sheet.value(totalRow, 4, total)
            sheet.style(totalRow, 4).bold().format("#,##0").set()
            sheet.width(0, 12.0)
            sheet.width(1, 28.0)
            sheet.width(2, 10.0)
            sheet.width(3, 14.0)
            sheet.width(4, 16.0)
            sheet.width(5, 24.0)
            sheet.width(6, 18.0)
            workbook.finish()
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
    }
}
