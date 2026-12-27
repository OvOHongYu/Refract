package com.refract.study.feature.search

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.refract.study.core.AppContainer
import com.refract.study.core.model.SearchField
import com.refract.study.core.model.SearchQuery
import com.refract.study.core.model.SearchResult
import com.refract.study.core.model.Tag
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

enum class TimePreset(val label: String) {
    TODAY("今天"),
    WEEK("本周"),
    MONTH("本月"),
    CUSTOM("自定义"),
}

data class SearchParams(
    val query: String = "",
    val field: SearchField = SearchField.ALL,
    val fromMillis: Long? = null,
    val toMillis: Long? = null,
    val tagId: Long? = null,
    val timePreset: TimePreset? = null,
)

data class SearchOutcome(
    val searched: Boolean = false,
    val searching: Boolean = false,
    val results: List<SearchResult> = emptyList(),
    val error: String? = null,
    val tookMs: Long = 0L,
)

data class SearchUiState(
    val params: SearchParams = SearchParams(),
    val outcome: SearchOutcome = SearchOutcome(),
    val recentSearches: List<String> = emptyList(),
    val tags: List<Tag> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class SearchViewModel(private val container: AppContainer) : ViewModel() {
    private val params = MutableStateFlow(SearchParams())

    private val outcome: StateFlow<SearchOutcome> = params
        .debounce(180)
        .flatMapLatest { p ->
            flow {
                if (!isActive(p)) {
                    emit(SearchOutcome())
                    return@flow
                }
                emit(SearchOutcome(searching = true))
                val started = SystemClock.elapsedRealtime()
                val result = runCatching {
                    container.searchRepository.search(
                        SearchQuery(
                            text = p.query,
                            field = p.field,
                            fromMillis = p.fromMillis,
                            toMillis = p.toMillis,
                            tagId = p.tagId,
                        ),
                    )
                }
                val took = SystemClock.elapsedRealtime() - started
                emit(
                    result.fold(
                        onSuccess = { SearchOutcome(searched = true, results = it, tookMs = took) },
                        onFailure = { SearchOutcome(searched = true, error = it.message ?: "搜索失败，请重试", tookMs = took) },
                    ),
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchOutcome())

    val uiState: StateFlow<SearchUiState> = combine(
        params,
        outcome,
        container.settings.preferences.map { it.recentSearches }.distinctUntilChanged(),
        container.taxonomyRepository.tags,
    ) { p, o, recent, tags ->
        SearchUiState(params = p, outcome = o, recentSearches = recent, tags = tags)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun setQuery(value: String) {
        params.update { it.copy(query = value.take(80)) }
    }

    fun clearQuery() {
        params.update { it.copy(query = "") }
    }

    fun setField(field: SearchField) {
        params.update {
            if (field == SearchField.TIME) {
                it.copy(field = field, query = "")
            } else {
                it.copy(field = field, fromMillis = null, toMillis = null, timePreset = null)
            }
        }
    }

    fun setTimePreset(preset: TimePreset?) {
        if (preset == null || preset == TimePreset.CUSTOM) {
            params.update { it.copy(timePreset = preset, fromMillis = null, toMillis = null) }
            return
        }
        val (from, to) = computeRange(preset, System.currentTimeMillis())
        params.update { it.copy(field = SearchField.TIME, timePreset = preset, fromMillis = from, toMillis = to) }
    }

    fun setCustomRange(fromMillis: Long?, toMillis: Long?) {
        val from = fromMillis?.let { startOfDay(it) }
        val to = toMillis?.let { endOfDay(it) }
        params.update {
            it.copy(
                field = SearchField.TIME,
                fromMillis = from,
                toMillis = to,
                timePreset = if (from == null && to == null) null else TimePreset.CUSTOM,
            )
        }
    }

    fun useRecent(query: String) {
        params.update { it.copy(query = query, field = SearchField.ALL, fromMillis = null, toMillis = null, timePreset = null) }
    }

    fun searchTag(tag: Tag) {
        params.update { it.copy(query = tag.name, field = SearchField.TAG, tagId = null, fromMillis = null, toMillis = null, timePreset = null) }
    }

    fun rememberQuery() {
        val q = params.value.query.trim()
        if (q.isNotEmpty()) {
            viewModelScope.launch { container.settings.addRecentSearch(q) }
        }
    }

    fun clearRecent() {
        viewModelScope.launch { container.settings.clearRecentSearches() }
    }

    fun resetFilters() {
        params.update { it.copy(field = SearchField.ALL, fromMillis = null, toMillis = null, timePreset = null) }
    }

    private fun isActive(p: SearchParams): Boolean =
        p.query.isNotBlank() || p.field == SearchField.TIME || p.fromMillis != null || p.toMillis != null || p.tagId != null

    private fun SearchParams.toQuery(): SearchQuery = SearchQuery(
        text = query,
        field = field,
        fromMillis = fromMillis,
        toMillis = toMillis,
        tagId = tagId,
    )

    companion object {
        fun computeRange(preset: TimePreset, now: Long): Pair<Long, Long> {
            val cal = Calendar.getInstance()
            cal.timeInMillis = now
            when (preset) {
                TimePreset.TODAY -> {
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                }
                TimePreset.WEEK -> {
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
                    val diff = if (dayOfWeek == Calendar.SUNDAY) 6 else dayOfWeek - Calendar.MONDAY
                    cal.add(Calendar.DAY_OF_YEAR, -diff)
                }
                TimePreset.MONTH -> {
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                }
                TimePreset.CUSTOM -> return now to now
            }
            return cal.timeInMillis to now
        }

        fun startOfDay(millis: Long): Long {
            val cal = Calendar.getInstance(Locale.getDefault())
            cal.timeInMillis = millis
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

        fun endOfDay(millis: Long): Long {
            val cal = Calendar.getInstance(Locale.getDefault())
            cal.timeInMillis = millis
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            return cal.timeInMillis
        }
    }
}
