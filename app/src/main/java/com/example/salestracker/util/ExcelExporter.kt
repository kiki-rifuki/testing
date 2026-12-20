package com.example.salestracker.util

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import org.apache.poi.ss.usermodel.CellStyle
import org.apache.poi.ss.usermodel.Font
import org.apache.poi.ss.usermodel.HorizontalAlignment
import org.apache.poi.ss.usermodel.Workbook
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExcelExporter {
    private const val AUTHORITY_SUFFIX = ".fileprovider"

    fun exportSales(
        context: Context,
        sales: List<com.example.salestracker.data.Sale>,
        fromDate: String,
        toDate: String,
        total: Double
    ): Uri? {
        val workbook = XSSFWorkbook()
        val sheet = workbook.createSheet("Sales Report")

        // Header style
        val headerStyle = workbook.createCellStyle()
        val headerFont = workbook.createFont()
        headerFont.setBold(true)
        headerFont.fontHeightInPoints = 12
        headerStyle.setFont(headerFont)
        headerStyle.alignment = HorizontalAlignment.CENTER

        // Currency style — Indonesian Rupiah (whole numbers, no decimals)
        val currencyStyle = workbook.createCellStyle()
        val dataFormat = workbook.createDataFormat()
        currencyStyle.setDataFormat(dataFormat.getFormat("\"Rp\" #,##0"))

        // Title row
        val titleRow = sheet.createRow(0)
        val titleCell = titleRow.createCell(0)
        titleCell.setCellValue("Laporan Penjualan: $fromDate sampai $toDate")
        titleCell.cellStyle = headerStyle
        sheet.addMergedRegion(org.apache.poi.ss.util.CellRangeAddress(0, 0, 0, 4))

        // Date generated row
        val dateRow = sheet.createRow(1)
        val dateCell = dateRow.createCell(0)
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        dateCell.setCellValue("Dibuat: ${sdf.format(Date())}")
        sheet.addMergedRegion(org.apache.poi.ss.util.CellRangeAddress(1, 1, 0, 4))

        // Headers row
        val headerRow = sheet.createRow(3)
        val headers = arrayOf("Item", "Qty", "Harga", "Tanggal", "Total")
        headers.forEachIndexed { index, header ->
            val cell = headerRow.createCell(index)
            cell.setCellValue(header)
            cell.cellStyle = headerStyle
        }

        // Data rows
        sales.forEachIndexed { index, sale ->
            val row = sheet.createRow(4 + index)
            row.createCell(0).setCellValue(sale.itemName)
            row.createCell(1).setCellValue(sale.quantity.toDouble())
            val priceCell = row.createCell(2)
            priceCell.setCellValue(sale.price)
            priceCell.cellStyle = currencyStyle
            row.createCell(3).setCellValue(sale.date)
            val totalCell = row.createCell(4)
            totalCell.setCellValue(sale.total)
            totalCell.cellStyle = currencyStyle
        }

        // Total row
        val totalRow = sheet.createRow(4 + sales.size)
        val totalLabelCell = totalRow.createCell(0)
        totalLabelCell.setCellValue("TOTAL")
        totalLabelCell.cellStyle = headerStyle
        val totalValueCell = totalRow.createCell(4)
        totalValueCell.setCellValue(total)
        val totalStyle = workbook.createCellStyle().apply {
            cloneStyleFrom(currencyStyle)
            val font = workbook.createFont()
            font.setBold(true)
            setFont(font)
        }
        totalValueCell.cellStyle = totalStyle

        // Fixed column widths (autoSizeColumn needs java.awt, unavailable on Android)
        sheet.setColumnWidth(0, 3000)
        sheet.setColumnWidth(1, 800)
        sheet.setColumnWidth(2, 1500)
        sheet.setColumnWidth(3, 1200)
        sheet.setColumnWidth(4, 1500)

        // Save to app-specific external files dir — works on Android 12L without extra permissions
        val documentsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
        if (documentsDir == null) return null

        val salesTrackerDir = File(documentsDir, "SalesTracker")
        if (!salesTrackerDir.exists() && !salesTrackerDir.mkdirs()) return null

        val fileName = "sales_report_${fromDate}_to_${toDate}_${System.currentTimeMillis()}.xlsx"
        val file = File(salesTrackerDir, fileName)

        try {
            FileOutputStream(file).use { stream ->
                workbook.write(stream)
            }
        } catch (e: Exception) {
            return null
        }

        return FileProvider.getUriForFile(context, "${context.packageName}$AUTHORITY_SUFFIX", file)
    }
}
