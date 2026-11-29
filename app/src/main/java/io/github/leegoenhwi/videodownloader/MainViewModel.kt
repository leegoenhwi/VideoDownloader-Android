package io.github.leegoenhwi.videodownloader

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.leegoenhwi.videodownloader.data.DownloadItem
import io.github.leegoenhwi.videodownloader.data.DownloadRepository
import io.github.leegoenhwi.videodownloader.data.FailureReason
import io.github.leegoenhwi.videodownloader.data.HttpUrlConnectionProbe
import io.github.leegoenhwi.videodownloader.data.ResolveResult
import io.github.leegoenhwi.videodownloader.data.VideoCandidate
import io.github.leegoenhwi.videodownloader.data.VideoResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tab { HOME, DOWNLOADS }

data class HomeState(
    val url: String = "",
    val analyzing: Boolean = false,
    val candidates: List<VideoCandidate> = emptyList(),
    val error: FailureReason? = null,
)

sealed interface UiEvent {
    data class DownloadStarted(val fileName: String) : UiEvent
    data object DownloadFailedToStart : UiEvent
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val repository = DownloadRepository(application)
    private val userAgent =
        "Mozilla/5.0 (Linux; Android ${Build.VERSION.RELEASE}) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Mobile Safari/537.36 VideoDownloader/${BuildConfig.VERSION_NAME}"
    private val resolver = VideoResolver(HttpUrlConnectionProbe(userAgent))

    private val _home = MutableStateFlow(HomeState())
    val home: StateFlow<HomeState> = _home.asStateFlow()

    private val _tab = MutableStateFlow(Tab.HOME)
    val tab: StateFlow<Tab> = _tab.asStateFlow()

    private val _disclaimerAccepted = MutableStateFlow(prefs.getBoolean(KEY_DISCLAIMER, false))
    val disclaimerAccepted: StateFlow<Boolean> = _disclaimerAccepted.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    /** Polled once a second, only while the downloads list is on screen. */
    val downloads: StateFlow<List<DownloadItem>> = flow {
        while (true) {
            emit(runCatching { repository.query() }.getOrDefault(emptyList()))
            delay(1_000)
        }
    }.flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var analyzeJob: Job? = null

    fun selectTab(tab: Tab) {
        _tab.value = tab
    }

    fun onUrlChange(text: String) {
        analyzeJob?.cancel()
        _home.value = HomeState(url = text)
    }

    /** Link pasted from the clipboard or shared from another app: look it up right away. */
    fun onLinkReceived(text: String) {
        onUrlChange(text.trim())
        _tab.value = Tab.HOME
        if (_disclaimerAccepted.value) analyze()
    }

    fun acceptDisclaimer() {
        prefs.edit { putBoolean(KEY_DISCLAIMER, true) }
        _disclaimerAccepted.value = true
        if (_home.value.url.isNotBlank() && _home.value.candidates.isEmpty()) analyze()
    }

    fun analyze() {
        val url = _home.value.url
        if (url.isBlank()) return
        analyzeJob?.cancel()
        _home.update { it.copy(analyzing = true, candidates = emptyList(), error = null) }
        analyzeJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { resolver.resolve(url) }
            _home.update {
                when (result) {
                    is ResolveResult.Found -> it.copy(analyzing = false, candidates = result.candidates)
                    is ResolveResult.Failed -> it.copy(analyzing = false, error = result.reason)
                }
            }
        }
    }

    fun download(candidate: VideoCandidate) {
        viewModelScope.launch {
            val started = withContext(Dispatchers.IO) {
                runCatching { repository.enqueue(candidate, userAgent) }.isSuccess
            }
            _events.send(
                if (started) UiEvent.DownloadStarted(candidate.fileName) else UiEvent.DownloadFailedToStart,
            )
        }
    }

    fun remove(item: DownloadItem) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { repository.remove(item.id) } }
    }

    fun contentUri(item: DownloadItem): Uri? = runCatching { repository.contentUri(item.id) }.getOrNull()

    private companion object {
        const val KEY_DISCLAIMER = "disclaimer_accepted_v1"
    }
}
