package com.mrdastbaaf.mdbapp.features.catalogue.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mrdastbaaf.mdbapp.core.error.Failure
import com.mrdastbaaf.mdbapp.core.network.ConnectivityObserver
import com.mrdastbaaf.mdbapp.core.session.SessionManager
import com.mrdastbaaf.mdbapp.core.ui.state.UiState
import com.mrdastbaaf.mdbapp.features.catalogue.domain.model.Course
import com.mrdastbaaf.mdbapp.features.catalogue.domain.repository.CatalogueRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Which list the catalogue tab is showing. */
enum class CatalogueMode { ALL, MINE }

data class CatalogueUiState(
    val mode: CatalogueMode = CatalogueMode.ALL,
    /** v1.7.7 — the search box, matching the web catalogue's. */
    val query: String = "",
    /** v1.7.7 — the level chip; `null` = every level (the web's `all`). */
    val level: String? = null,
    val courses: UiState<List<Course>> = UiState.Loading,
)

/**
 * Backs the catalogue tab.
 *
 * The two lists come from different endpoints with different semantics:
 * `/courses` is public and reports `owned` per item, `/my/courses` is
 * authenticated and returns only what the user paid for. They are kept as one
 * screen with a toggle because that is how the question is actually asked —
 * "show me everything" or "show me what I have" — and switching re-loads rather
 * than filtering client-side, so `owned` can never drift from the server's view.
 *
 * v1.7.7 — search and level are filtered client-side, exactly as the web does
 * (`courseService.getCourses` filters `level` and `searchTerm` on the list it
 * already has, because the API contract has no level parameter). The list is
 * capped at 50 courses by the bridge, so filtering in memory is cheap and the
 * screen never shows a spinner while the user types.
 */
@HiltViewModel
class CatalogueViewModel @Inject constructor(
    private val repository: CatalogueRepository,
    private val sessionManager: SessionManager,
    connectivityObserver: ConnectivityObserver,
) : ViewModel() {

    private val _state = MutableStateFlow(CatalogueUiState())
    val state: StateFlow<CatalogueUiState> = _state.asStateFlow()

    /** The unfiltered list from the last successful load. */
    private var allCourses: List<Course> = emptyList()
    private var loaded = false

    val isOffline: StateFlow<Boolean> = connectivityObserver.isOnline
        .map { online -> !online }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = !connectivityObserver.currentlyOnline(),
        )

    init {
        load(CatalogueMode.ALL)
    }

    fun selectMode(mode: CatalogueMode) {
        if (mode == _state.value.mode) return
        _state.update { it.copy(mode = mode) }
        load(mode)
    }

    fun setQuery(query: String) {
        if (query == _state.value.query) return
        _state.update { it.copy(query = query) }
        applyFilters()
    }

    fun setLevel(level: String?) {
        if (level == _state.value.level) return
        _state.update { it.copy(level = level) }
        applyFilters()
    }

    fun clearFilters() {
        _state.update { it.copy(query = "", level = null) }
        applyFilters()
    }

    fun refresh() = load(_state.value.mode)

    private fun applyFilters() {
        if (!loaded) return
        val current = _state.value
        _state.update {
            it.copy(courses = UiState.Success(filterCourses(allCourses, current.query, current.level)))
        }
    }

    private fun load(mode: CatalogueMode) {
        viewModelScope.launch {
            // "My courses" needs a session. Asking the server without one would
            // earn a 401, which the auth interceptor turns into a forced logout —
            // a hostile way to answer "you have no courses".
            if (mode == CatalogueMode.MINE && !sessionManager.isSignedIn()) {
                loaded = false
                allCourses = emptyList()
                _state.update { it.copy(courses = UiState.Empty()) }
                return@launch
            }

            loaded = false
            _state.update { it.copy(courses = UiState.Loading) }

            val result = when (mode) {
                CatalogueMode.ALL -> repository.getCourses()
                CatalogueMode.MINE -> repository.getMyCourses()
            }

            _state.update { current ->
                result.fold(
                    onSuccess = { courses ->
                        allCourses = courses
                        loaded = true
                        // Always Success — the screen decides the empty copy from
                        // the mode and whether a filter is active.
                        current.copy(
                            courses = UiState.Success(
                                filterCourses(courses, current.query, current.level),
                            ),
                        )
                    },
                    onFailure = { throwable ->
                        current.copy(
                            courses = UiState.Error(
                                throwable as? Failure ?: Failure.Unknown(cause = throwable),
                            ),
                        )
                    },
                )
            }
        }
    }

    private fun filterCourses(
        courses: List<Course>,
        query: String,
        level: String?,
    ): List<Course> {
        val q = query.trim()
        return courses.filter { course ->
            val matchesLevel = level == null || course.level == level
            val matchesQuery = q.isEmpty() ||
                course.title.contains(q, ignoreCase = true) ||
                course.description.contains(q, ignoreCase = true) ||
                course.category?.contains(q, ignoreCase = true) == true ||
                course.level?.contains(q, ignoreCase = true) == true
            matchesLevel && matchesQuery
        }
    }
}
