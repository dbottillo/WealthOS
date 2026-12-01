package com.wealthos.server

import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NotionMigrationServiceTest {

    private val service = NotionMigrationService("test_key", "test_db", SpendingPeriodRepository())

    @Test
    fun testFormulasAndSummaryColumnsAreIgnored() {
        val properties = buildJsonObject {
            // Period title
            putJsonObject("Name") {
                put("type", "title")
                putJsonArray("title") {
                    add(buildJsonObject { put("plain_text", "Sept '26") })
                }
            }
            // Period date
            putJsonObject("Period") {
                put("type", "date")
                putJsonObject("date") {
                    put("start", "2026-08-26")
                    put("end", "2026-09-24")
                }
            }
            putJsonObject("Created time") {
                put("type", "created_time")
                put("created_time", "2026-08-26T00:00:00.000Z")
            }

            // Real income & expense categories (number)
            putJsonObject("Salary") {
                put("type", "number")
                put("number", 5735.0)
            }
            putJsonObject("Mortgage") {
                put("type", "number")
                put("number", 1142.0)
            }
            putJsonObject("Groceries") {
                put("type", "number")
                put("number", 576.0)
            }
            putJsonObject("Family") {
                put("type", "number")
                put("number", 283.0)
            }
            putJsonObject("Eating out") {
                put("type", "number")
                put("number", 800.0)
            }
            putJsonObject("Savings") {
                put("type", "number")
                put("number", 370.0)
            }
            putJsonObject("Investment") {
                put("type", "number")
                put("number", 61.0)
            }
            putJsonObject("SIPP") {
                put("type", "number")
                put("number", 83.0)
            }

            // Notion summary & formula columns that MUST be ignored
            putJsonObject("Total savings") {
                put("type", "formula")
                putJsonObject("formula") {
                    put("type", "number")
                    put("number", 514.0)
                }
            }
            putJsonObject("Out") {
                put("type", "formula")
                putJsonObject("formula") {
                    put("type", "number")
                    put("number", 5000.0)
                }
            }
            putJsonObject("Money Out") {
                put("type", "formula")
                putJsonObject("formula") {
                    put("type", "number")
                    put("number", 5000.0)
                }
            }
            putJsonObject("Money In") {
                put("type", "formula")
                putJsonObject("formula") {
                    put("type", "number")
                    put("number", 5735.0)
                }
            }
            putJsonObject("Total Spending") {
                put("type", "formula")
                putJsonObject("formula") {
                    put("type", "number")
                    put("number", 4917.0)
                }
            }
            putJsonObject("Needs") {
                put("type", "formula")
                putJsonObject("formula") {
                    put("type", "number")
                    put("number", 2001.0)
                }
            }
            putJsonObject("Wants") {
                put("type", "formula")
                putJsonObject("formula") {
                    put("type", "number")
                    put("number", 800.0)
                }
            }
            putJsonObject("% Needs") {
                put("type", "formula")
                putJsonObject("formula") {
                    put("type", "number")
                    put("number", 0.48)
                }
            }
            putJsonObject("Balance") {
                put("type", "formula")
                putJsonObject("formula") {
                    put("type", "number")
                    put("number", 735.0)
                }
            }
        }

        val period = service.mapPageToSpendingPeriod("page_123", properties)

        assertEquals("Sept '26", period.name)
        assertEquals(LocalDate(2026, 8, 26), period.startDate)
        assertEquals(LocalDate(2026, 9, 24), period.endDate)

        // Only the 8 real categories should be present
        assertEquals(8, period.entries.size)

        val entryNames = period.entries.map { it.categoryName }.toSet()
        assertTrue("Salary" in entryNames)
        assertTrue("Mortgage" in entryNames)
        assertTrue("Groceries" in entryNames)
        assertTrue("Family" in entryNames)
        assertTrue("Eating out" in entryNames)
        assertTrue("Savings" in entryNames)
        assertTrue("Investment" in entryNames)
        assertTrue("SIPP" in entryNames)

        // Ensure formulas are not in entries
        assertTrue("Out" !in entryNames)
        assertTrue("Money Out" !in entryNames)
        assertTrue("Total Spending" !in entryNames)
        assertTrue("Total savings" !in entryNames)
        assertTrue("Needs" !in entryNames)
        assertTrue("Wants" !in entryNames)

        // Verify buckets & totals
        assertEquals(5735.0, period.totalIncome)
        assertEquals(2001.0, period.totalNeeds) // 1142 + 576 + 283
        assertEquals(800.0, period.totalWants)  // 800
        assertEquals(514.0, period.totalSavings) // 370 + 61 + 83
        assertEquals(3315.0, period.totalSpending) // 2001 + 800 + 514
    }

    @Test
    fun testNullEndDateFallsBackToStartDate() {
        val properties = buildJsonObject {
            putJsonObject("Name") {
                put("type", "title")
                putJsonArray("title") {
                    add(buildJsonObject { put("plain_text", "Dec '26") })
                }
            }
            putJsonObject("Period") {
                put("type", "date")
                putJsonObject("date") {
                    put("start", "2026-11-26")
                    put("end", JsonNull)
                }
            }
            putJsonObject("Created time") {
                put("type", "created_time")
                put("created_time", "2026-11-26T00:00:00.000Z")
            }
            putJsonObject("Salary") {
                put("type", "number")
                put("number", 5735.0)
            }
        }

        val period = service.mapPageToSpendingPeriod("page_open", properties)
        assertEquals(LocalDate(2026, 11, 26), period.startDate)
        assertEquals(LocalDate(2026, 11, 26), period.endDate)
        assertEquals(5735.0, period.totalIncome)
    }
}
