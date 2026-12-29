package com.unshoo.pixelmusic.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.unshoo.pixelmusic.data.youtube.YouTubeChannelShowcase
import com.unshoo.pixelmusic.data.youtube.YouTubeMusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * UI state for the featured creator YouTube channel section on Home.
 */
data class FeaturedChannelUiState(
    val displayName: String = FeaturedChannelConfig.DISPLAY_NAME,
    val handle: String = FeaturedChannelConfig.PRIMARY_HANDLE,
    val channelUrl: String = FeaturedChannelConfig.PRIMARY_URL,
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val showcase: YouTubeChannelShowcase? = null
)

object FeaturedChannelConfig {
    const val DISPLAY_NAME = "DISTRITO MUSIC 37"
    const val PRIMARY_HANDLE = "@CarlosArevalo-ll9ui"
    const val PRIMARY_URL = "https://www.youtube.com/@CarlosArevalo-ll9ui"

    // Fallback handles in case the rounded font renders `l` / `1` / `I` similarly.
    val CANDIDATE_HANDLES = listOf(
        "@CarlosArevalo-ll9ui",
        "@CarlosArevalo-l19ui",
        "@CarlosArevalo-Il9ui",
        "@CarlosArevalo-II9ui"
    )
}

@HiltViewModel
class FeaturedChannelViewModel @Inject constructor(
    private val youTubeMusicRepository: YouTubeMusicRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FeaturedChannelUiState())
    val uiState: StateFlow<FeaturedChannelUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadChannel(forceRefresh = false)
    }

    fun refresh() {
        loadChannel(forceRefresh = true)
    }

    private fun loadChannel(forceRefresh: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    isLoading = true,
                    hasError = false
                )
            }

            val result = youTubeMusicRepository.getChannelShowcase(
                primaryHandle = FeaturedChannelConfig.PRIMARY_HANDLE,
                candidateHandles = FeaturedChannelConfig.CANDIDATE_HANDLES,
                fallbackNameQuery = FeaturedChannelConfig.DISPLAY_NAME,
                maxSongs = 20,
                forceRefresh = forceRefresh
            )

            _uiState.update { current ->
                if (result != null) {
                    current.copy(
                        displayName = result.name.ifBlank { FeaturedChannelConfig.DISPLAY_NAME },
                        handle = result.handle.ifBlank { FeaturedChannelConfig.PRIMARY_HANDLE },
                        channelUrl = result.channelUrl.ifBlank { FeaturedChannelConfig.PRIMARY_URL },
                        isLoading = false,
                        hasError = false,
                        showcase = result
                    )
                } else {
                    current.copy(
                        isLoading = false,
                        hasError = true
                    )
                }
            }
        }
    }
}
