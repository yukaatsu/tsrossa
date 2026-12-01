package com.yuka.musicplayer.ui.dialogs.folder

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.yuka.musicplayer.data.library.DetectedAudioFolder
import com.yuka.musicplayer.data.library.DirectoryListing
import com.yuka.musicplayer.data.library.FolderPickerRepository
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.OtoM3ESheetChrome
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.util.StorageVolumeRoot
import com.yuka.musicplayer.util.isAllFilesAccessGranted
import com.yuka.musicplayer.util.openAllFilesAccessSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import com.yuka.musicplayer.util.isAllFilesAccessGranted

@Composable
fun FolderPickerDialog(
    visible: Boolean,
    currentPath: File,
    onDismissRequest: () -> Unit,
    onSelectDirectory: (File) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val fallbackDir = remember { FolderPickerRepository.fallbackStoragePath() }
    var availableRoots by remember {
        mutableStateOf(listOf(StorageVolumeRoot("Internal Storage", fallbackDir, false)))
    }
    var browsingDir by remember(visible, currentPath) { mutableStateOf(currentPath) }
    var isManualInputVisible by remember { mutableStateOf(false) }
    var manualPathInput by remember(browsingDir) { mutableStateOf(browsingDir.absolutePath) }
    var detectedAudioFolders by remember { mutableStateOf<List<DetectedAudioFolder>>(emptyList()) }

    LaunchedEffect(visible, currentPath) {
        if (!visible) return@LaunchedEffect
        val (_, resolvedInitial) = FolderPickerRepository.resolveInitialDirectory(currentPath)
        browsingDir = resolvedInitial
        manualPathInput = resolvedInitial.absolutePath

        val roots = FolderPickerRepository.loadStorageRoots(context)
        if (roots.isNotEmpty()) {
            availableRoots = roots
        }
    }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        delay(180L)
        detectedAudioFolders = FolderPickerRepository.loadDetectedAudioFolders(context)
    }

    val openDocumentTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val pickedDir = FolderPickerRepository.persistDocumentTreeSelection(context, uri)
                if (pickedDir != null) {
                    onSelectDirectory(pickedDir)
                }
            }
        }
    }

    var allFilesGranted by remember { mutableStateOf(isAllFilesAccessGranted(context)) }
    var resumeRefreshNonce by remember { mutableIntStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                allFilesGranted = isAllFilesAccessGranted(context)
                resumeRefreshNonce++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val directoryListing by produceState(
        initialValue = DirectoryListing(
            directory = browsingDir,
            subdirectories = emptyList(),
            canNavigateParent = false,
            breadcrumbs = emptyList()
        ),
        visible,
        browsingDir,
        availableRoots,
        resumeRefreshNonce
    ) {
        if (!visible) return@produceState
        value = FolderPickerRepository.browseDirectory(browsingDir, availableRoots)
    }

    CyberBottomSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        maxHeightFraction = 0.88f
    ) {
        OtoM3ESheetChrome(
            eyebrow = "LIBRARY SOURCE",
            title = "Select Music Directory",
            description = "Choose a folder to load and scan your music collection.",
            modifier = Modifier.fillMaxWidth()
        ) {
            StorageVolumesAndDetectedFolders(
                availableRoots = availableRoots,
                detectedAudioFolders = detectedAudioFolders,
                browsingDir = browsingDir,
                allFilesGranted = allFilesGranted,
                onSelectDir = { dir ->
                    browsingDir = dir
                    manualPathInput = dir.absolutePath
                },
                onLaunchSystemPicker = { openDocumentTreeLauncher.launch(null) },
                onOpenAllFilesAccess = { openAllFilesAccessSettings(context) }
            )

            Spacer(modifier = Modifier.height(12.dp))

            FolderBreadcrumbAndSubdirs(
                browsingDir = browsingDir,
                isManualInputVisible = isManualInputVisible,
                manualPathInput = manualPathInput,
                breadcrumbSegments = directoryListing.breadcrumbs,
                canNavigateParent = directoryListing.canNavigateParent,
                subdirectories = directoryListing.subdirectories,
                onToggleManualInput = { isManualInputVisible = !isManualInputVisible },
                onManualPathChange = { input ->
                    manualPathInput = input
                    coroutineScope.launch {
                        val valid = FolderPickerRepository.tryResolveReadableDirectory(input)
                        if (valid != null) {
                            browsingDir = valid
                        }
                    }
                },
                onNavigateToDir = { dir ->
                    browsingDir = dir
                    manualPathInput = dir.absolutePath
                },
                onSelectSubdirectory = onSelectDirectory
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OtoTonalButton(
                    text = "Cancel",
                    onClick = onDismissRequest,
                    height = 46.dp,
                    modifier = Modifier.weight(1f)
                )

                OtoTonalButton(
                    text = "Use Current Folder",
                    onClick = {
                        coroutineScope.launch {
                            val chosen = if (isManualInputVisible) {
                                FolderPickerRepository.tryResolveReadableDirectory(manualPathInput)
                                    ?: FolderPickerRepository.tryResolveReadableDirectory(browsingDir.absolutePath)
                            } else {
                                FolderPickerRepository.tryResolveReadableDirectory(browsingDir.absolutePath)
                            }
                            if (chosen != null) {
                                onSelectDirectory(chosen)
                            }
                        }
                    },
                    filled = true,
                    height = 46.dp,
                    modifier = Modifier.weight(1.5f)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
