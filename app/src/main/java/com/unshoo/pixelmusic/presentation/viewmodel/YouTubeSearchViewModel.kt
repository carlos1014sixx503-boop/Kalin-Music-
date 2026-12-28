package com.unshoo.pixelmusic.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.data.youtube.YouTubeMusicRepository
import com.unshoo.pixelmusic.data.youtube.YouTubeSearchMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import javax.inject.Inject

enum class SearchSourceTab {
    LOCAL,
    YOUTUBE
}

data class YouTubeSearchUiState(
    val activeSource: SearchSourceTab = SearchSourceTab.YOUTUBE,
    val mode: YouTubeSearchMode = YouTubeSearchMode.SONGS,
    val results: ImmutableList<Song> = persistentListOf(),
    val suggestions: ImmutableList<String> = persistentListOf(),
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val lastQuery: String = "",
    val errorMessage: String? = null
)

@HiltViewModel
class YouTubeSearchViewModel @Inject constructor(
    private val youTubeRepository: YouTubeMusicRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(YouTubeSearchUiState())
    val uiState: StateFlow<YouTubeSearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var suggestionJob: Job? = null

    fun selectSource(source: SearchSourceTab) {
        _uiState.update { it.copy(activeSource = source) }
    }

    fun onQueryChanged(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            searchJob?.cancel()
            suggestionJob?.cancel()
            _uiState.update {
                it.copy(
                    results = persistentListOf(),
                    suggestions = persistentListOf(),
                    isLoading = false,
                    hasSearched = false,
                    lastQuery = "",
                    errorMessage = null
                )
            }
            return
        }

        // Fetch live suggestions swiftly
        suggestionJob?.cancel()
        suggestionJob = viewModelScope.launch {
            delay(220L)
            val list = runCatching {
                withTimeout(5_000L) { youTubeRepository.getSuggestions(trimmed) }
            }.getOrDefault(emptyList())
            _uiState.update { it.copy(suggestions = list.toImmutableList()) }
        }

        // Debounced live search when in YouTube tab
        if (_uiState.value.activeSource == SearchSourceTab.YOUTUBE && trimmed.length >= 2) {
            searchJob?.cancel()
            searchJob = viewModelScope.launch {
                delay(500L)
                executeSearch(trimmed, YouTubeSearchMode.SONGS)
            }
        }
    }

    fun searchNow(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        searchJob?.cancel()
        suggestionJob?.cancel()
        _uiState.update { it.copy(suggestions = persistentListOf()) }
        searchJob = viewModelScope.launch {
            executeSearch(trimmed, YouTubeSearchMode.SONGS)
        }
    }

    private suspend fun executeSearch(query: String, mode: YouTubeSearchMode) {
        _uiState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
                lastQuery = query
            )
        }
        var songs: List<Song> = emptyList()
        var lastError: Exception? = null
        for (attempt in 0..1) {
            try {
                songs = withTimeout(14_000L) {
                    youTubeRepository.search(query, mode)
                }
                lastError = null
                if (songs.isNotEmpty() || attempt == 1) break
                delay(700L)
            } catch (e: TimeoutCancellationException) {
                lastError = e
                break
            } catch (e: Exception) {
                lastError = e
                if (attempt == 0) {
                    delay(900L)
                }
            }
        }

        if (lastError is TimeoutCancellationException) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    hasSearched = true,
                    errorMessage = "YouTube tardó demasiado en responder. Revisa tu señal o toca Reintentar."
                )
            }
        } else if (lastError != null) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    hasSearched = true,
                    errorMessage = "No se pudo conectar con YouTube Music en este momento. Revisa tu conexión e inténtalo de nuevo."
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    results = songs.toImmutableList(),
                    isLoading = false,
                    hasSearched = true,
                    errorMessage = if (songs.isEmpty()) "No se encontraron resultados para \"$query\"." else null
                )
            }
        }
    }
}
