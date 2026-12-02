package ke.carhire.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import ke.carhire.LocalRecord
import ke.carhire.ui.components.DateField
import ke.carhire.ui.components.ErrorText
import ke.carhire.ui.components.ExcelExportButton
import ke.carhire.ui.components.FilterSection
import ke.carhire.ui.components.LocalDisplayTimeZone
import ke.carhire.ui.components.Pagination
import ke.carhire.ui.components.RecordCard
import ke.carhire.ui.components.RecordSummaries
import ke.carhire.ui.components.StatusFilter
import ke.carhire.ui.components.filterRecords
import ke.carhire.ui.components.filteredAmountTotal
import ke.carhire.ui.components.money
import ke.carhire.ui.components.recordSpreadsheet
import ke.carhire.ui.components.rememberListingPage
import ke.carhire.ui.editor.Forms

@Composable
fun ColumnScope.RecordListScreen(
    kind: String,
    all: List<LocalRecord>,
    query: String,
    onQuery: (String) -> Unit,
    status: String,
    onStatus: (String) -> Unit,
    from: String,
    onFrom: (String) -> Unit,
    to: String,
    onTo: (String) -> Unit,
    error: String,
    onAdd: () -> Unit,
    onEdit: (LocalRecord) -> Unit,
    onDelete: (LocalRecord) -> Unit,
) {
    val zone = LocalDisplayTimeZone.current
    var filtersExpanded by rememberSaveable(kind) { mutableStateOf(false) }
    val summaries = remember(all, zone) { RecordSummaries(all, zone) }
    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(Forms.titles[kind].orEmpty(), style = MaterialTheme.typography.titleLarge)
        Button(onClick = onAdd) { Text(if (kind == "settings") "Configure" else "+ Add") }
    }
    val statuses = Forms.fields.getValue(kind).firstOrNull { it.key == "status" }?.options.orEmpty()
    val dated =
        kind in listOf("hires", "payments", "expenses", "maintenance", "readings", "damages")
    val fields: @Composable ColumnScope.() -> Unit = {
        OutlinedTextField(
            query,
            onQuery,
            label = { Text("Search records") },
            modifier = Modifier.fillMaxWidth(),
        )
        if (statuses.isNotEmpty()) StatusFilter(status, statuses, onStatus, Modifier.fillMaxWidth())
        if (dated)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateField(from, onFrom, label = "From", modifier = Modifier.weight(1f))
                DateField(to, onTo, label = "Through", modifier = Modifier.weight(1f))
            }
    }
    if (dated)
        FilterSection(
            expanded = filtersExpanded,
            onExpandedChange = { filtersExpanded = it },
            activeFilters =
                listOfNotNull(
                    query.takeIf { it.isNotBlank() }?.let { "Search: $it" },
                    status.takeIf { it.isNotBlank() }?.let { "Status: $it" },
                    from.takeIf { it.isNotBlank() }?.let { "From: $it" },
                    to.takeIf { it.isNotBlank() }?.let { "Through: $it" },
                ),
            onClear = {
                onQuery("")
                onStatus("")
                onFrom("")
                onTo("")
            },
            modifier = Modifier.padding(horizontal = 16.dp),
            content = fields,
        )
    else Column(Modifier.padding(horizontal = 16.dp), content = fields)
    Text("Newest records first (creation time)", Modifier.padding(horizontal = 16.dp))
    ErrorText(error)
    val filtered =
        remember(all, kind, query, status, from, to, zone) {
            filterRecords(all, kind, query, status, from, to, zone)
        }
    val page = rememberListingPage(filtered.size, listOf(kind, query, status, from, to, zone.id))
    val visible = page.items(filtered)
    val listState = rememberLazyListState()
    LaunchedEffect(page.index, kind, query, status, from, to) { listState.scrollToItem(0) }
    ExcelExportButton(kind, visible.size, filtered.size) {
        recordSpreadsheet(if (it) filtered else visible, all, zone)
    }
    if (kind in listOf("hires", "payments", "expenses")) {
        val total = filteredAmountTotal(kind, filtered)
        Text(
            "Filtered total: ${money(total)} (${filtered.size} matching records)",
            Modifier.padding(horizontal = 16.dp).testTag("filtered-total"),
        )
        if (kind == "payments")
            Text(
                "Sum of entry amounts, not net cash or balance due.",
                Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodySmall,
            )
    }
    LazyColumn(
        Modifier.weight(1f).padding(16.dp).testTag("record-list"),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (filtered.isEmpty()) item { Text("No matching records. Add one or adjust filters.") }
        items(visible, key = { it.id }) { row -> RecordCard(row, summaries, onEdit, onDelete) }
    }
    Pagination(page)
}
