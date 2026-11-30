package ke.carhire.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

internal const val PAGE_SIZE = 10

internal data class ListingPage(val total: Int, val index: Int, val onChange: (Int) -> Unit) {
    val start
        get() = index * PAGE_SIZE

    val end
        get() = minOf(start + PAGE_SIZE, total)

    val pages
        get() = maxOf(1, (total + PAGE_SIZE - 1) / PAGE_SIZE)

    fun <T> items(rows: List<T>): List<T> =
        rows.subList(start.coerceAtMost(rows.size), end.coerceAtMost(rows.size))
}

@Composable
internal fun rememberListingPage(total: Int, resetKey: Any? = null): ListingPage {
    var requested by rememberSaveable(resetKey) { mutableIntStateOf(0) }
    val last = maxOf(0, (total - 1) / PAGE_SIZE)
    val current = requested.coerceIn(0, last)
    LaunchedEffect(current) { requested = current }
    return ListingPage(total, current) { requested = it.coerceIn(0, last) }
}

@Composable
internal fun Pagination(page: ListingPage, label: String = "Records") {
    Column(Modifier.fillMaxWidth().padding(8.dp).testTag("pagination-$label")) {
        Text(
            "${if (page.total == 0) 0 else page.start + 1}-${page.end} of ${page.total} | Page ${page.index + 1} of ${page.pages}"
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (page.index > 0)
                TextButton(onClick = { page.onChange(page.index - 1) }) { Text("Previous") }
            if (page.end < page.total)
                TextButton(onClick = { page.onChange(page.index + 1) }) { Text("Next") }
        }
    }
}
