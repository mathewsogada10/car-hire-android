package ke.carhire.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun FilterSection(
    activeFilters: List<String>,
    onClear: () -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    clearLabel: String = "Clear",
    content: @Composable ColumnScope.() -> Unit,
) {
    val focus = LocalFocusManager.current
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            TextButton(
                onClick = {
                    focus.clearFocus()
                    onExpandedChange(!expanded)
                },
                modifier =
                    Modifier.weight(1f).testTag("filter-toggle").semantics {
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    },
            ) {
                Text("Filters (${activeFilters.size} active)")
                Spacer(Modifier.weight(1f))
                Text(if (expanded) "Hide" else "Show")
            }
            if (activeFilters.isNotEmpty())
                TextButton(
                    onClick = {
                        focus.clearFocus()
                        onClear()
                    }
                ) {
                    Text(clearLabel)
                }
        }
        Text(
            activeFilters.joinToString(" | ").ifEmpty { "All records" },
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("filter-summary"),
        )
        if (expanded)
            Column(
                Modifier.fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState()),
                content = content,
            )
    }
}
