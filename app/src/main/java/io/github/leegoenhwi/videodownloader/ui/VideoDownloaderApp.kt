package io.github.leegoenhwi.videodownloader.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.leegoenhwi.videodownloader.MainViewModel
import io.github.leegoenhwi.videodownloader.R
import io.github.leegoenhwi.videodownloader.Tab
import io.github.leegoenhwi.videodownloader.UiEvent
import io.github.leegoenhwi.videodownloader.data.VideoCandidate
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoDownloaderApp(viewModel: MainViewModel) {
    val home by viewModel.home.collectAsStateWithLifecycle()
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val disclaimerAccepted by viewModel.disclaimerAccepted.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val resources = LocalResources.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAbout by rememberSaveable { mutableStateOf(false) }

    // Android 8–9 only: DownloadManager needs storage permission to write to the shared Movies folder.
    var awaitingPermission by remember { mutableStateOf<VideoCandidate?>(null) }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val candidate = awaitingPermission
        awaitingPermission = null
        if (granted) {
            candidate?.let(viewModel::download)
        } else {
            scope.launch { snackbarHostState.showSnackbar(resources.getString(R.string.storage_permission_needed)) }
        }
    }
    val startDownload: (VideoCandidate) -> Unit = { candidate ->
        val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            awaitingPermission = candidate
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            viewModel.download(candidate)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.DownloadStarted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.download_started, event.fileName),
                        actionLabel = resources.getString(R.string.view_downloads),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.selectTab(Tab.DOWNLOADS)
                }
                UiEvent.DownloadFailedToStart ->
                    snackbarHostState.showSnackbar(resources.getString(R.string.error_enqueue))
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = { showAbout = true }) {
                        Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.about))
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == Tab.HOME,
                    onClick = { viewModel.selectTab(Tab.HOME) },
                    icon = { Icon(Icons.Filled.Download, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_download)) },
                )
                NavigationBarItem(
                    selected = tab == Tab.DOWNLOADS,
                    onClick = { viewModel.selectTab(Tab.DOWNLOADS) },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_files)) },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when (tab) {
            Tab.HOME -> HomeScreen(
                state = home,
                onUrlChange = viewModel::onUrlChange,
                onPaste = viewModel::onLinkReceived,
                onAnalyze = viewModel::analyze,
                onDownload = startDownload,
                modifier = Modifier.padding(padding),
            )
            Tab.DOWNLOADS -> {
                val downloads by viewModel.downloads.collectAsStateWithLifecycle()
                DownloadsScreen(
                    items = downloads,
                    onOpen = { item -> viewModel.contentUri(item)?.let { openFile(context, it, item.mimeType) } },
                    onShare = { item -> viewModel.contentUri(item)?.let { shareFile(context, it, item.mimeType) } },
                    onDelete = viewModel::remove,
                    modifier = Modifier.padding(padding),
                )
            }
        }
    }

    if (!disclaimerAccepted) {
        DisclaimerDialog(onAccept = viewModel::acceptDisclaimer, onDecline = { activity?.finish() })
    }
    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}
