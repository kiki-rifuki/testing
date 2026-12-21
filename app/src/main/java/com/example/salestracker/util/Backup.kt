package com.example.salestracker.util

import com.example.salestracker.data.Sale
import com.example.salestracker.data.SavedName
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

object Backup {
    fun encode(sales: List<Sale>, names: List<SavedName>): String {
        val salesArray = JSONArray()
        sales.forEach { sale ->
            salesArray.put(
                JSONObject()
                    .put("id", sale.id)
                    .put("date", sale.date)
                    .put("itemName", sale.itemName)
                    .put("quantity", sale.quantity)
                    .put("unitPrice", sale.unitPrice)
                    .put("total", sale.total)
                    .put("note", sale.note)
                    .put("source", sale.source)
                    .put("orderId", sale.orderId ?: JSONObject.NULL)
            )
        }
        val namesArray = JSONArray()
        names.forEach { name ->
            namesArray.put(
                JSONObject()
                    .put("id", name.id)
                    .put("name", name.name)
                    .put("lastUsedPrice", name.lastUsedPrice ?: JSONObject.NULL)
                    .put("useCount", name.useCount)
                    .put("lastUsedAt", name.lastUsedAt)
            )
        }
        return JSONObject()
            .put("version", 1)
            .put("sales", salesArray)
            .put("savedNames", namesArray)
            .toString(2)
    }

    fun decode(text: String): Pair<List<Sale>, List<SavedName>> {
        val root = JSONObject(text)
        require(root.optInt("version") == 1) { "version" }
        val salesArray = root.getJSONArray("sales")
        val sales = (0 until salesArray.length()).map { index ->
            val obj = salesArray.getJSONObject(index)
            val date = obj.getString("date")
            LocalDate.parse(date)
            val name = obj.getString("itemName").trim()
            val quantity = obj.getInt("quantity")
            val unitPrice = obj.getLong("unitPrice")
            val total = obj.getLong("total")
            require(name.isNotEmpty() && quantity > 0 && unitPrice >= 0 && total >= 0) { "sale" }
            val source = obj.optString("source", "manual").takeIf { it == "imported" } ?: "manual"
            Sale(
                id = obj.optLong("id", 0),
                date = date,
                itemName = name,
                quantity = quantity,
                unitPrice = unitPrice,
                total = total,
                note = obj.optString("note", ""),
                source = source,
                orderId = if (obj.isNull("orderId")) null else obj.optString("orderId").takeIf { it.isNotEmpty() }
            )
        }
        val namesArray = root.optJSONArray("savedNames") ?: JSONArray()
        val names = (0 until namesArray.length()).map { index ->
            val obj = namesArray.getJSONObject(index)
            val name = obj.getString("name").trim()
            require(name.isNotEmpty()) { "name" }
            SavedName(
                id = obj.optLong("id", 0),
                name = name,
                lastUsedPrice = if (obj.isNull("lastUsedPrice")) null else obj.getLong("lastUsedPrice"),
                useCount = obj.optInt("useCount", 0),
                lastUsedAt = obj.optLong("lastUsedAt", 0)
            )
        }
        return sales to names
    }
}
