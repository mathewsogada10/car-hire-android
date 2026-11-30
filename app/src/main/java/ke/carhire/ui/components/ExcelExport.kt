package ke.carhire.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.math.BigDecimal
import java.time.ZoneId
import ke.carhire.Evidence
import ke.carhire.LocalRecord
import ke.carhire.export.Spreadsheet
import ke.carhire.ui.editor.Forms
import ke.carhire.ui.editor.ReferenceChoices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

internal data class ExcelTable(val headers: List<String>, val rows: Iterable<List<Any?>>)

internal fun evidenceSpreadsheet(rows: List<Evidence>) =
    ExcelTable(
        listOf("ID", "Created at (UTC)", "Kind", "Details"),
        rows.map { listOf(it.id, it.createdAt, it.kind, it.payload) },
    )

internal fun recordSpreadsheet(
    rows: List<LocalRecord>,
    records: List<LocalRecord>,
    zone: ZoneId,
): ExcelTable {
    val fields = rows.flatMap { it.data().keys }.toSortedSet().toList()
    val references = ReferenceChoices(records, zone)
    val referenceFields =
        Forms.fields.values.flatten().filter { it.reference.isNotEmpty() }.associateBy { it.key }
    val headers =
        listOf("Record ID", "Created at (UTC)", "Updated at (UTC)", "Revision") +
            fields.map {
                referenceFields[it]?.label
                    ?: (if (it.endsWith("Minor")) it.removeSuffix("Minor") + " (KES)" else it)
                        .replace(Regex("([a-z])([A-Z])"), "$1 $2")
            }
    return ExcelTable(
        headers,
        rows
            .asSequence()
            .map { row ->
                val data = row.data()
                listOf(row.id, row.createdAt, row.updatedAt, row.revision) +
                    fields.map { key ->
                        val value = data[key]
                        val reference = referenceFields[key]
                        when {
                            value == null || value is JsonNull -> null
                            reference != null -> {
                                val id = value.jsonPrimitive.contentOrNull.orEmpty()
                                if (id.isBlank()) null
                                else
                                    references.label(reference.reference, id)
                                        ?: "${reference.label} unavailable ($id)"
                            }
                            value !is JsonPrimitive -> value.toString()
                            value.isString -> value.content
                            value.booleanOrNull != null -> value.booleanOrNull
                            value.longOrNull != null ->
                                if (key.endsWith("Minor")) BigDecimal.valueOf(value.long, 2)
                                else value.long
                            else -> BigDecimal(value.content)
                        }
                    }
            }
            .asIterable(),
    )
}

@Composable
internal fun ExcelExportButton(
    name: String,
    pageCount: Int,
    total: Int,
    table: (Boolean) -> ExcelTable,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<(() -> ExcelTable)?>(null) }
    val save =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(Spreadsheet.MIME)
        ) { uri ->
            val build = pending
            pending = null
            if (uri == null) busy = false
            else
                scope.launch {
                    try {
                        requireNotNull(build) { "Export was interrupted. Please try again." }
                        withContext(Dispatchers.IO) {
                            val data = build()
                            requireNotNull(context.contentResolver.openOutputStream(uri)) {
                                    "Unable to open export destination"
                                }
                                .use { Spreadsheet.write(it, data.headers, data.rows) }
                        }
                        status = "Excel export saved."
                    } catch (e: Exception) {
                        error = e.message ?: "Excel export failed"
                    } finally {
                        busy = false
                    }
                }
        }
    Column {
        OutlinedButton(enabled = !busy && total > 0, onClick = { menu = true }) {
            Text(if (busy) "Exporting..." else "Export Excel")
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            listOf(false to "This page ($pageCount)", true to "All matching records ($total)")
                .forEach { (all, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            menu = false
                            error = ""
                            status = ""
                            val captured = table
                            pending = { captured(all) }
                            busy = true
                            save.launch("car-hire-$name-${java.time.LocalDate.now()}.xlsx")
                        },
                    )
                }
        }
        ErrorText(error)
        if (status.isNotEmpty()) Text(status)
    }
}
