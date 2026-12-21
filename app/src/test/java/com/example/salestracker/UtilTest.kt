package com.example.salestracker

import com.example.salestracker.data.Sale
import com.example.salestracker.data.SavedName
import com.example.salestracker.util.Backup
import com.example.salestracker.util.ImportMapping
import com.example.salestracker.util.buildSales
import com.example.salestracker.util.duplicateNameGroups
import com.example.salestracker.util.formatMoney
import com.example.salestracker.util.guessMapping
import com.example.salestracker.util.parseCsv
import com.example.salestracker.util.parseDate
import com.example.salestracker.util.parseMoney
import com.example.salestracker.util.summarize
import com.example.salestracker.util.withoutExistingOrders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UtilTest {
    @Test
    fun csvParsesQuotedFieldsAndSkipsExistingOrders() {
        val csv = "Tanggal,Nama Produk,Qty,Harga,Total,Order ID\n" +
            "2026-12-01,\"Indomie, Goreng\",2,\"Rp 3.500\",7000,A1\n" +
            "2026-12-01,Teh Botol,1,5000,5000,A1\n" +
            "bad,row,x,y,z,B2\n"
        val table = parseCsv(csv)
        val mapping = guessMapping(table.headers)
        assertEquals(ImportMapping(0, 1, 2, 4, 5, null), mapping)
        val (parsed, invalid) = buildSales(table, mapping)
        assertEquals(1, invalid)
        assertEquals(2, parsed.size)
        assertEquals("Indomie, Goreng", parsed[0].itemName)
        assertEquals(2, parsed[0].quantity)
        assertEquals(7000L, parsed[0].amount)
        val fresh = withoutExistingOrders(parsed, setOf("A1"))
        assertEquals(0, fresh.size)
    }

    @Test
    fun moneyAndDatesParse() {
        assertEquals("Rp 1.250.000", formatMoney(1_250_000L))
        assertEquals(1_250_000L, parseMoney("Rp 1.250.000"))
        assertEquals(3500L, parseMoney("3.500"))
        assertEquals(1250L, parseMoney("1,250"))
        assertEquals("2026-12-21", parseDate("21/12/2026"))
        assertEquals("2026-12-21", parseDate(java.time.LocalDate.parse("2026-12-21").toEpochDay().plus(25569).toString()))
        assertNull(parseDate("bukan tanggal"))
    }

    @Test
    fun summaryGroupsDaysAndRanksItems() {
        val sales = listOf(
            Sale(id = 1, date = "2026-12-01", itemName = "A", quantity = 2, amount = 2000),
            Sale(id = 2, date = "2026-12-01", itemName = "B", quantity = 1, amount = 9000),
            Sale(id = 3, date = "2026-12-02", itemName = "A", quantity = 5, amount = 5000)
        )
        val summary = summarize(sales, topCount = 1)
        assertEquals(2, summary.days.size)
        assertEquals("2026-12-02", summary.days[0].date)
        assertEquals(11000L, summary.days[1].total)
        assertEquals("A", summary.topByQuantity[0].name)
        assertEquals("B", summary.topByRevenue[0].name)
    }

    @Test
    fun duplicateNamesDetectCaseAndSpaces() {
        val names = listOf(
            SavedName(id = 1, name = "Indomie"),
            SavedName(id = 2, name = " indomie "),
            SavedName(id = 3, name = "Teh")
        )
        val groups = duplicateNameGroups(names)
        assertEquals(1, groups.size)
        assertEquals(2, groups[0].size)
    }

    @Test
    fun oldBackupConvertsUnitPriceToAmount() {
        val json = """
            {
              "version": 1,
              "sales": [
                {
                  "id": 4,
                  "date": "2026-12-01",
                  "itemName": "Indomie",
                  "quantity": 3,
                  "unitPrice": 1000,
                  "total": 3000,
                  "note": "",
                  "source": "manual",
                  "orderId": null
                }
              ],
              "savedNames": [
                {
                  "id": 2,
                  "name": "Indomie",
                  "lastUsedPrice": 1000,
                  "useCount": 2,
                  "lastUsedAt": 99
                }
              ]
            }
        """.trimIndent()
        val (sales, names) = Backup.decode(json)
        assertEquals(1, sales.size)
        assertEquals(3000L, sales[0].amount)
        assertEquals(3, sales[0].quantity)
        assertEquals(1, names.size)
        assertEquals(1000L, names[0].lastUsedAmount)
    }
}
