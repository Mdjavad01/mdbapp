package com.mrdastbaaf.mdbapp.features.player.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mrdastbaaf.mdbapp.core.error.Failure
import com.mrdastbaaf.mdbapp.features.catalogue.domain.model.CourseDetail
import com.mrdastbaaf.mdbapp.features.catalogue.domain.repository.CatalogueRepository
import com.mrdastbaaf.mdbapp.features.player.domain.model.PlaybackSession
import com.mrdastbaaf.mdbapp.features.player.domain.repository.PlayerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface PlayerUiState {

    data object Loading : PlayerUiState

    data class Ready(
        val session: PlaybackSession,
        val startPositionMillis: Long,
    ) : PlayerUiState

    data class Error(val failure: Failure) : PlayerUiState
}

/**
 * Opens a lesson and keeps the server's idea of the playback position current.
 *
 * The access decision is not made here — [PlayerRepository.openLesson] asks the
 * server, and a refusal arrives as a 403 whose Persian message is displayed
 * verbatim. If the ticket is rejected the screen shows that text, which is more
 * accurate than anything the client could invent.
 *
 * v1.7.9 — the player also carries the course's syllabus. The web player has
 * always had the lesson list beside the video; the app only had a back button,
 * so moving to the next lesson meant leaving the player and finding the course
 * again. [course] is loaded once from the same `GET /courses/by-id/{id}` the
 * detail screen uses, and [selectLesson] switches the stream in place.
 */
@HiltViewModel
class PlayerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PlayerRepository,
    private val catalogue: CatalogueRepository,
) : ViewModel() {

    private val initialLessonId: String = savedStateHandle.get<String>(ARG_LESSON_ID).orEmpty()
    private val productId: Int = savedStateHandle.get<Int>(ARG_PRODUCT_ID) ?: 0

    private val _state = MutableStateFlow<PlayerUiState>(PlayerUiState.Loading)
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    /** The course the lesson belongs to; `null` until loaded (or when no id was passed). */
    private val _course = MutableStateFlow<CourseDetail?>(null)
    val course: StateFlow<CourseDetail?> = _course.asStateFlow()

    /** The lesson the screen is showing or asking the server for — highlights its row. */
    private val _activeLessonId = MutableStateFlow(initialLessonId)
    val activeLessonId: StateFlow<String> = _activeLessonId.asStateFlow()

    /** The lesson the player currently holds. Progress is written against this. */
    private var loadedLessonId: String = initialLessonId

    /** The last requested lesson, so a retry re-opens the right one. */
    private var requestedLessonId: String = initialLessonId

    /** Throttle: the position is written at most once per [SAVE_INTERVAL_SECONDS]. */
    private var lastSavedSeconds = -1

    init {
        loadCourse()
        openLesson(initialLessonId)
    }

    private fun loadCourse() {
        if (productId <= 0) return
        viewModelScope.launch {
            catalogue.getCourse(productId).onSuccess { _course.value = it }
        }
    }

    /** Retry for the lesson that failed. */
    fun open() {
        openLesson(requestedLessonId)
    }

    /**
     * Switches to another lesson of the same course without leaving the player.
     *
     * The position of the lesson being left is saved by the surface's dispose
     * hook (it still reports against [loadedLessonId], which only changes once
     * the new stream is ready).
     */
    fun selectLesson(lessonId: String) {
        if (lessonId.isBlank() || lessonId == requestedLessonId) return
        requestedLessonId = lessonId
        _activeLessonId.value = lessonId
        openLesson(lessonId)
    }

    private fun openLesson(lessonId: String) {
        if (lessonId.isBlank()) {
            _state.value = PlayerUiState.Error(Failure.NotFound())
            return
        }

        viewModelScope.launch {
            _state.value = PlayerUiState.Loading

            val session = repository.openLesson(lessonId).getOrElse { throwable ->
                // A slow answer for a lesson the user already moved past must
                // not replace what they are watching now.
                if (requestedLessonId == lessonId) {
                    _state.value = PlayerUiState.Error(
                        throwable as? Failure ?: Failure.Unknown(cause = throwable),
                    )
                }
                return@launch
            }
            if (requestedLessonId != lessonId) return@launch

            // A missing progress endpoint (404) is not an error: it just means
            // this server predates the patch, so playback starts at zero.
            val resumeSeconds = repository.progress(lessonId).getOrNull()?.resumePositionSeconds ?: 0
            if (requestedLessonId != lessonId) return@launch

            loadedLessonId = lessonId
            lastSavedSeconds = -1
            _state.value = PlayerUiState.Ready(
                session = session,
                startPositionMillis = resumeSeconds * 1_000L,
            )
        }
    }

    /** Called by the player every few seconds while it is actually playing. */
    fun onPositionChanged(positionMillis: Long, durationMillis: Long) {
        if (durationMillis <= 0L) return

        val seconds = (positionMillis / 1_000L).toInt()
        if (seconds <= 0) return
        if (lastSavedSeconds >= 0 && seconds - lastSavedSeconds < SAVE_INTERVAL_SECONDS) return

        lastSavedSeconds = seconds
        persist(seconds, (durationMillis / 1_000L).toInt())
    }

    /** Called when the screen goes away, so the last few seconds are not lost. */
    fun onStopped(positionMillis: Long, durationMillis: Long) {
        if (durationMillis <= 0L) return

        val seconds = (positionMillis / 1_000L).toInt()
        if (seconds <= 0) return

        lastSavedSeconds = seconds
        persist(seconds, (durationMillis / 1_000L).toInt())
    }

    private fun persist(positionSeconds: Int, durationSeconds: Int) {
        val lessonId = loadedLessonId
        if (lessonId.isBlank()) return
        viewModelScope.launch {
            // Fire and forget: losing a progress write must never surface to
            // the user or interrupt what they are watching.
            repository.saveProgress(lessonId, positionSeconds, durationSeconds)
        }
    }

    companion object {
        /** Must match the `{lessonId}` placeholder in `Routes.PLAYER`. */
        const val ARG_LESSON_ID = "lessonId"

        /** Must match the `{productId}` query parameter in `Routes.PLAYER`. */
        const val ARG_PRODUCT_ID = "productId"

        private const val SAVE_INTERVAL_SECONDS = 10
    }
}
