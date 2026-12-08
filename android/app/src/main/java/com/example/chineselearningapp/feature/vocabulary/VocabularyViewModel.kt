package com.example.chineselearningapp.feature.vocabulary

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chineselearningapp.domain.vocabulary.LearnedWord
import com.example.chineselearningapp.domain.repository.LearnedWordsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

enum class VocabularyFilter {
    ALL,
    LEARNING,
    MASTERED
}

enum class VocabularySort(val label: String) {
    RECENT("Mới lưu gần đây"),
    MASTERY_ASC("Thông thạo: Thấp → Cao"),
    MASTERY_DESC("Thông thạo: Cao → Thấp")
}

data class VocabularyUiState(
    val query: String = "",
    val filter: VocabularyFilter = VocabularyFilter.ALL,
    val levelFilter: Int? = null,
    val sort: VocabularySort = VocabularySort.RECENT,
    val items: List<LearnedWord> = emptyList(),
    val totalCount: Int = 0,
    val loading: Boolean = true,
    val error: Boolean = false,
    val expired: Boolean = false
)

class VocabularyViewModel(
    private val repository: LearnedWordsRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {

    private val mutableState = MutableStateFlow(
        VocabularyUiState(
            query = savedState[KEY_QUERY] ?: "",
            filter = savedState.get<String>(KEY_FILTER)
                ?.let { name -> VocabularyFilter.entries.firstOrNull { it.name == name } }
                ?: VocabularyFilter.ALL,
            levelFilter = savedState.get<Int>(KEY_LEVEL_FILTER)?.takeIf { it in 0..5 },
            sort = savedState.get<String>(KEY_SORT)
                ?.let { name -> VocabularySort.entries.firstOrNull { it.name == name } }
                ?: VocabularySort.RECENT
        )
    )
    val state = mutableState.asStateFlow()

    private var allWords: List<LearnedWord> = emptyList()
    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            repository.observeAll().collect { words ->
                allWords = words
                recompute()
            }
        }
        refresh()
    }

    fun onQueryChange(query: String) {
        if (query == mutableState.value.query) return
        savedState[KEY_QUERY] = query
        mutableState.value = mutableState.value.copy(query = query)
        recompute()
    }

    fun onFilterChange(filter: VocabularyFilter) {
        if (filter == mutableState.value.filter) return
        savedState[KEY_FILTER] = filter.name
        mutableState.value = mutableState.value.copy(filter = filter)
        recompute()
    }

    fun onLevelFilterChange(level: Int?) {
        val normalized = level?.takeIf { it in 0..5 }
        val nextFilter = if (normalized != null) VocabularyFilter.ALL else mutableState.value.filter
        if (normalized == mutableState.value.levelFilter && nextFilter == mutableState.value.filter) return
        savedState[KEY_LEVEL_FILTER] = normalized
        savedState[KEY_FILTER] = nextFilter.name
        mutableState.value = mutableState.value.copy(levelFilter = normalized, filter = nextFilter)
        recompute()
    }

    fun onSortChange(sort: VocabularySort) {
        if (sort == mutableState.value.sort) return
        savedState[KEY_SORT] = sort.name
        mutableState.value = mutableState.value.copy(sort = sort)
        recompute()
    }

    fun clearFilters() {
        savedState[KEY_QUERY] = ""
        savedState[KEY_FILTER] = VocabularyFilter.ALL.name
        savedState[KEY_LEVEL_FILTER] = null
        mutableState.value = mutableState.value.copy(
            query = "",
            filter = VocabularyFilter.ALL,
            levelFilter = null
        )
        recompute()
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        mutableState.value = mutableState.value.copy(loading = true, error = false, expired = false)
        refreshJob = viewModelScope.launch {
            try {
                repository.refresh()
                mutableState.value = mutableState.value.copy(loading = false, error = false)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableState.value = mutableState.value.copy(
                    loading = false,
                    error = allWords.isEmpty(),
                    expired = error.sessionExpired()
                )
            }
        }
    }

    private fun recompute() {
        val current = mutableState.value
        val filtered = filterAndSortLearnedWords(
            words = allWords,
            query = current.query,
            filter = current.filter,
            levelFilter = current.levelFilter,
            sort = current.sort
        )
        mutableState.value = current.copy(
            items = filtered,
            totalCount = allWords.size
        )
    }

    private companion object {
        const val KEY_QUERY = "vocabulary_query"
        const val KEY_FILTER = "vocabulary_filter"
        const val KEY_LEVEL_FILTER = "vocabulary_level_filter"
        const val KEY_SORT = "vocabulary_sort"
    }
}

internal fun filterAndSortLearnedWords(
    words: List<LearnedWord>,
    query: String,
    filter: VocabularyFilter,
    sort: VocabularySort = VocabularySort.RECENT,
    levelFilter: Int? = null
): List<LearnedWord> {
    val byFilter = when (filter) {
        VocabularyFilter.ALL -> words
        VocabularyFilter.LEARNING -> words.filter { it.level in 0..4 }
        VocabularyFilter.MASTERED -> words.filter { it.level >= 5 }
    }
    val byLevel = if (levelFilter != null) {
        byFilter.filter { it.level == levelFilter }
    } else {
        byFilter
    }
    val trimmed = query.trim()
    val byQuery = if (trimmed.isEmpty()) {
        byLevel
    } else {
        byLevel.filter { matchesLearnedWord(it, trimmed) }
    }
    val comparator = when (sort) {
        VocabularySort.RECENT ->
            compareByDescending<LearnedWord> { it.learnedAt }.thenBy { it.wordId }
        VocabularySort.MASTERY_ASC ->
            compareBy<LearnedWord> { it.level }.thenByDescending { it.learnedAt }.thenBy { it.wordId }
        VocabularySort.MASTERY_DESC ->
            compareByDescending<LearnedWord> { it.level }.thenByDescending { it.learnedAt }.thenBy { it.wordId }
    }
    return byQuery.sortedWith(comparator)
}

internal fun matchesLearnedWord(word: LearnedWord, query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true

    if (word.simplified.contains(q, ignoreCase = true)) return true
    if (word.pinyin.contains(q, ignoreCase = true)) return true

    val normalizedQueryPinyin = normalizePinyinForSearch(q)
    if (normalizedQueryPinyin.isNotEmpty()) {
        val normalizedWordPinyin = normalizePinyinForSearch(word.pinyin)
        if (normalizedWordPinyin.contains(normalizedQueryPinyin)) return true
        val compactQuery = normalizedQueryPinyin.replace(" ", "")
        val compactWord = normalizedWordPinyin.replace(" ", "")
        if (compactQuery.isNotEmpty() && compactWord.contains(compactQuery)) return true
    }

    if (word.meaning.contains(q, ignoreCase = true)) return true
    val normalizedQueryMeaning = normalizeVietnameseForSearch(q)
    if (normalizedQueryMeaning.isNotEmpty()) {
        val normalizedWordMeaning = normalizeVietnameseForSearch(word.meaning)
        if (normalizedWordMeaning.contains(normalizedQueryMeaning)) return true
    }

    return false
}

internal fun normalizePinyinForSearch(input: String): String {
    val decomposed = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
    val sb = StringBuilder(decomposed.length)
    for (ch in decomposed) {
        val type = Character.getType(ch)
        if (type == Character.NON_SPACING_MARK.toInt()) continue
        when (ch) {
            'ü', 'v' -> sb.append('u')
            in '1'..'5' -> Unit // Ignore tone numbers in search
            else -> sb.append(ch)
        }
    }
    return sb.toString().trim().replace(Regex("\\s+"), " ")
}

internal fun normalizeVietnameseForSearch(input: String): String {
    val decomposed = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
    val sb = StringBuilder(decomposed.length)
    for (ch in decomposed) {
        val type = Character.getType(ch)
        if (type == Character.NON_SPACING_MARK.toInt()) continue
        when (ch) {
            'đ' -> sb.append('d')
            else -> sb.append(ch)
        }
    }
    return sb.toString().trim().replace(Regex("\\s+"), " ")
}
