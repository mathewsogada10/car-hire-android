package ke.carhire

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import ke.carhire.export.Spreadsheet
import ke.carhire.ui.components.recordSpreadsheet
import org.junit.Assert.*
import org.junit.Test

class SpreadsheetTest {
    private val zone = java.time.ZoneId.of("Africa/Nairobi")

    @Test
    fun relationshipExportsUseFullReferenceContextForBothScopes() {
        val vehicles =
            (0..124).map {
                LocalRecord("vehicle-$it", "vehicles", payload = """{"registration":"KAA $it"}""")
            }
        val customer =
            LocalRecord("customer", "customers", payload = """{"name":"Alex Customer"}""")
        val category =
            LocalRecord("category", "categories", payload = """{"name":"Repairs & parts"}""")
        val provider =
            LocalRecord(
                "provider",
                "providers",
                payload = """{"name":"East Garage"}""",
                deletedAt = "2026-12-01T00:00:00Z",
            )
        val hire =
            LocalRecord(
                "hire",
                "hires",
                payload =
                    """{"vehicleId":"vehicle-124","customerId":"customer","plannedStart":"2026-12-01T07:00:00Z","plannedEnd":"2026-12-02T07:00:00Z","chargeMinor":250099}""",
            )
        val expense = LocalRecord("expense", "expenses", payload = """{"name":"Oil service"}""")
        val original =
            LocalRecord("original-payment", "payments", payload = """{"date":"2026-12-01"}""")
        val context = vehicles + listOf(customer, category, provider, hire, expense, original)
        val expenses =
            (1..12).map {
                LocalRecord(
                    "expense-$it",
                    "expenses",
                    payload =
                        """{"vehicleId":"vehicle-124","categoryId":"category","providerId":"provider","amountMinor":250099}""",
                )
            }
        for (selected in listOf(expenses.take(10), expenses)) {
            val table = recordSpreadsheet(selected, context + expenses, zone)
            val values = table.rows.toList()
            assertEquals(selected.size, values.size)
            for (row in values) {
                assertEquals("KAA 124", row[table.headers.indexOf("Vehicle")])
                assertEquals("Repairs & parts", row[table.headers.indexOf("Category")])
                assertEquals("East Garage", row[table.headers.indexOf("Provider")])
                assertEquals(BigDecimal("2500.99"), row[table.headers.indexOf("amount (KES)")])
            }
        }
        val expectedHire = "2026-12-01 10:00 - 2026-12-02 10:00 | KAA 124 | KES 2,500.99"
        val linked =
            listOf(
                hire to mapOf("Vehicle" to "KAA 124", "Customer" to "Alex Customer"),
                LocalRecord(
                    "payment",
                    "payments",
                    payload = """{"hireId":"hire","originalPaymentId":"original-payment"}""",
                ) to
                    mapOf(
                        "Hire" to expectedHire,
                        "Original payment (refunds)" to "2026-12-01 original",
                    ),
                LocalRecord(
                    "maintenance",
                    "maintenance",
                    payload = """{"expenseId":"expense"}""",
                ) to mapOf("Linked expense" to "Oil service"),
                LocalRecord("condition", "conditions", payload = """{"hireId":"hire"}""") to
                    mapOf("Hire" to expectedHire),
                LocalRecord(
                    "damage",
                    "damages",
                    payload = """{"hireId":"hire","vehicleId":"vehicle-124"}""",
                ) to mapOf("Hire" to expectedHire, "Vehicle" to "KAA 124"),
            )
        for ((record, expected) in linked) {
            val table = recordSpreadsheet(listOf(record), context, zone)
            for ((header, value) in expected) assertEquals(
                value,
                table.rows.single()[table.headers.indexOf(header)],
            )
        }
    }

    @Test
    fun optionalReferencesStayBlankAndUnavailableReferencesAreExplicit() {
        val customer =
            LocalRecord("customer", "customers", payload = """{"name":"Not a category"}""")
        val rows =
            listOf(
                LocalRecord(
                    "one",
                    "expenses",
                    payload =
                        """{"vehicleId":"missing","categoryId":"customer","providerId":null}""",
                ),
                LocalRecord("two", "expenses", payload = """{"providerId":""}"""),
            )
        val table = recordSpreadsheet(rows, listOf(customer), zone)
        val values = table.rows.toList()
        assertEquals("Vehicle unavailable (missing)", values[0][table.headers.indexOf("Vehicle")])
        assertEquals(
            "Category unavailable (customer)",
            values[0][table.headers.indexOf("Category")],
        )
        assertNull(values[0][table.headers.indexOf("Provider")])
        assertNull(values[1][table.headers.indexOf("Provider")])
    }

    @Test
    fun recordExportPreservesSelectedOrderAllFieldsAndExactShillings() {
        val rows =
            (21 downTo 1).map {
                LocalRecord(
                    "id-$it",
                    "hires",
                    payload =
                        """{"chargeMinor":250099,"notes":"=SUM(A1:A2) & <test>","code":"00123"}""",
                )
            }
        for (selected in listOf(rows.take(10), rows)) {
            val table = recordSpreadsheet(selected, rows, java.time.ZoneId.of("Africa/Nairobi"))
            val values = table.rows.toList()
            assertEquals(selected.size, values.size)
            assertEquals(selected.map { it.id }, values.map { it.first() })
            assertEquals(
                BigDecimal("2500.99"),
                values.first()[table.headers.indexOf("charge (KES)")],
            )
            val output = ByteArrayOutputStream()
            Spreadsheet.write(output, table.headers, table.rows)
            val zip = ZipInputStream(ByteArrayInputStream(output.toByteArray()))
            var worksheet: String? = null
            zip.use {
                while (true) {
                    val entry = it.nextEntry ?: break
                    if (entry.name == "xl/worksheets/sheet1.xml")
                        worksheet = it.readBytes().toString(Charsets.UTF_8)
                }
            }
            val xml =
                DocumentBuilderFactory.newInstance()
                    .newDocumentBuilder()
                    .parse(ByteArrayInputStream(requireNotNull(worksheet).toByteArray()))
            assertEquals(selected.size + 1, xml.getElementsByTagName("row").length)
            assertEquals(0, xml.getElementsByTagName("f").length)
            assertTrue(xml.documentElement.textContent.contains("=SUM(A1:A2) & <test>"))
            assertTrue(xml.documentElement.textContent.contains("00123"))
        }
    }
}
