package ke.carhire.ui.editor

import java.time.ZoneId
import ke.carhire.LocalRecord
import ke.carhire.ui.components.RecordSummaries
import ke.carhire.ui.components.title

internal class ReferenceChoices(records: List<LocalRecord>, private val zone: ZoneId) {
    private val byId = records.associateBy { it.id }
    private val summaries = RecordSummaries(records, zone)
    private val labels = mutableMapOf<String, String>()
    private val active = records.filter { it.deletedAt == null }.groupBy { it.kind }

    fun label(kind: String, id: String): String? =
        byId[id]?.takeIf { it.kind == kind }?.let(::label)

    private fun label(row: LocalRecord): String =
        labels.getOrPut(row.id) {
            if (row.kind == "hires") summaries.hireChoice(row) else title(row, zone)
        }

    fun options(kind: String, search: String): List<Pair<String, String>> =
        active[kind]
            .orEmpty()
            .asSequence()
            .map { it.id to label(it) }
            .filter { search.isBlank() || it.second.contains(search.trim(), ignoreCase = true) }
            .take(100)
            .toList()
}
