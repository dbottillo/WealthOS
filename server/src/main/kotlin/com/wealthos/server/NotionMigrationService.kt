package com.wealthos.server

import com.wealthos.common.SpendingPeriod
import com.wealthos.common.SpendingEntry
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDate
import kotlinx.serialization.json.*

class NotionMigrationService(
    private val notionApiKey: String,
    private val databaseId: String,
    private val repository: SpendingPeriodRepository
) {
    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    suspend fun migrate() {
        println("Starting Notion migration for database: $databaseId")
        var hasMore = true
        var nextCursor: String? = null
        var totalProcessed = 0

        while (hasMore) {
            println("Fetching next page from Notion... (Cursor: ${nextCursor ?: "Initial"})")
            val response = client.post("https://api.notion.com/v1/databases/$databaseId/query") {
                header("Authorization", "Bearer $notionApiKey")
                header("Notion-Version", "2022-06-28")
                contentType(ContentType.Application.Json)
                setBody(buildJsonObject {
                    if (nextCursor != null) {
                        put("start_cursor", nextCursor)
                    }
                })
            }.body<JsonObject>()

            val results = response["results"]?.jsonArray ?: emptyList()
            println("Found ${results.size} items in this page.")
            
            results.forEach { page ->
                try {
                    val pageObj = page.jsonObject
                    val properties = pageObj["properties"]?.jsonObject ?: return@forEach
                    val id = pageObj["id"]?.jsonPrimitive?.content ?: ""
                    val spendingPeriod = mapPageToSpendingPeriod(id, properties)
                    repository.saveOrUpdate(spendingPeriod)
                    totalProcessed++
                } catch (e: Exception) {
                    println("Error processing page: ${e.message}")
                    e.printStackTrace()
                }
            }

            hasMore = response["has_more"]?.jsonPrimitive?.boolean ?: false
            nextCursor = response["next_cursor"]?.jsonPrimitive?.contentOrNull
        }
        println("Migration finished. Total items processed: $totalProcessed")
        val cleaned = repository.cleanupOrphanCategories()
        println("Cleaned up $cleaned orphan categories from database.")
    }

    internal fun mapPageToSpendingPeriod(id: String, properties: JsonObject): SpendingPeriod {
        fun getTitle(name: String): String = properties[name]?.jsonObject?.get("title")?.jsonArray?.firstOrNull()?.jsonObject?.get("plain_text")?.jsonPrimitive?.content ?: "Unknown"
        fun getDateStart(name: String): String = properties[name]?.jsonObject?.get("date")?.jsonObject?.get("start")?.jsonPrimitive?.content ?: "1970-01-01"
        fun getDateEnd(name: String): String = properties[name]?.jsonObject?.get("date")?.jsonObject?.get("end")?.jsonPrimitive?.content ?: "1970-01-01"
        fun getCreatedTime(name: String): String = properties[name]?.jsonObject?.get("created_time")?.jsonPrimitive?.content ?: "1970-01-01T00:00:00Z"

        val summaryColumns = setOf(
            "name", "period", "created time", "created_time",
            "money in", "money out", "in", "out",
            "balance", "spending", "total spending", "total outgoings", "total",
            "needs", "total needs", "wants", "total wants",
            "savings", "total savings", "save",
            "diff", "net"
        )

        val entries = mutableListOf<SpendingEntry>()
        
        properties.forEach { (name, value) ->
            val normalizedName = name.trim().lowercase()
            val isSummaryColumn = normalizedName in summaryColumns || normalizedName.startsWith("%")
            if (!isSummaryColumn) {
                val type = value.jsonObject["type"]?.jsonPrimitive?.content
                // Only import user-entered number properties as expense categories;
                // formulas, rollups, and other computed properties must be ignored.
                val amount = if (type == "number") {
                    value.jsonObject["number"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                } else {
                    0.0
                }
                if (amount != 0.0) {
                    val bucket = defaultBucketForCategory(name)
                    entries.add(SpendingEntry(categoryName = name, amount = amount, bucket = bucket))
                }
            }
        }

        return SpendingPeriod(
            id = id,
            name = getTitle("Name"),
            startDate = getDateStart("Period").toLocalDate(),
            endDate = getDateEnd("Period").toLocalDate(),
            createdAt = getCreatedTime("Created time").toInstant(),
            entries = entries
        )
    }

    private fun defaultBucketForCategory(name: String): String = when (name.trim().lowercase()) {
        "salary", "other income", "fabio contributions", "partner contributions" -> "INCOME"
        "mortgage", "bills", "groceries", "transport", "personal care", "dentist", "optician", "expenses", "family" -> "NEED"
        "savings", "investment", "sipp" -> "SAVING"
        else -> "WANT"
    }
}
