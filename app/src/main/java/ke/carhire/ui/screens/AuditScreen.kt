package ke.carhire.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ke.carhire.Evidence
import ke.carhire.LocalRecord
import ke.carhire.data.repository.Repository
import ke.carhire.ui.components.*
import ke.carhire.ui.components.LocalDisplayTimeZone
import ke.carhire.util.BusinessDateTime

@Composable
fun AuditScreen(repository: Repository, all: List<LocalRecord>) {
    val zone = LocalDisplayTimeZone.current
    var evidence by remember { mutableStateOf<List<Evidence>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(all, zone) {
        try {
            evidence = repository.dao.evidence().filter { it.kind == "audit" }
        } catch (e: Exception) {
            error = e.message ?: "Unable to load audit trail"
        }
    }
    val page = rememberListingPage(evidence.size)
    val visible = page.items(evidence)
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        ErrorText(error)
        ExcelExportButton("audit", visible.size, evidence.size) {
            evidenceSpreadsheet(if (it) evidence else visible)
        }
        if (evidence.isEmpty()) Text("No activity yet")
        visible.forEach {
            Text(
                "${BusinessDateTime.display(it.createdAt, zone)}\n${BusinessDateTime.displayPayload(it.payload, zone)}",
                Modifier.padding(vertical = 8.dp),
            )
        }
        Pagination(page, "Audit trail")
    }
}
