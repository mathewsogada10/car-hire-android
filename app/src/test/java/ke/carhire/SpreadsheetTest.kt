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
            val table = recordSpreadsheet(selected)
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
