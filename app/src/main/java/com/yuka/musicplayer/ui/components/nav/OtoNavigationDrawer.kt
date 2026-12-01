package com.yuka.musicplayer.ui.components.nav

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.m3OnSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.yuka.musicplayer.ui.components.glyphs.GlyphAlbum
import com.yuka.musicplayer.ui.components.glyphs.GlyphArtist
import com.yuka.musicplayer.ui.components.glyphs.GlyphEqualizer
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphInfo
import com.yuka.musicplayer.ui.components.glyphs.GlyphLibrary
import com.yuka.musicplayer.ui.components.glyphs.GlyphNotification
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlaylists
import com.yuka.musicplayer.ui.components.glyphs.GlyphRefresh
import com.yuka.musicplayer.ui.components.glyphs.GlyphSettings
import com.yuka.musicplayer.ui.components.glyphs.GlyphSignalPulse
import com.yuka.musicplayer.ui.components.glyphs.GlyphUpdate
import com.yuka.musicplayer.ui.components.glyphs.GlyphUsbDac
import com.yuka.musicplayer.ui.components.glyphs.GlyphVolume
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow

/**
 * Oto Music-inspired Navigation Drawer:
 * 312.dp left drawer with Now Playing Hero Header, 52.dp destinations, and 1:1 swipe-left close.
 */
@Composable
fun OtoNavigationDrawer(
    visible: Boolean,
    onDismiss: () -> Unit,
    currentTrack: TrackInfo?,
    isDacConnected: Boolean,
    isBitPerfectDirectPass: Boolean,
    isPeqActive: Boolean,
    isCompressorActive: Boolean,
    currentVolume: Float,
    musicFolderName: String,
    hasUpdateAvailable: Boolean,
    onOpenSignalPath: () -> Unit,
    onTriggerDacWarmup: () -> Unit = {},
    onOpenPeq: () -> Unit,
    onOpenVolume: () -> Unit,
    onOpenSystemLogs: () -> Unit,
    onOpenFolderPicker: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAbout: () -> Unit,
    artistCount: Int = 0,
    albumCount: Int = 0,
    songCount: Int = 0,
    folderCount: Int = 0,
    playlistCount: Int = 0,
    onOpenSongs: () -> Unit = {},
    onOpenFolders: () -> Unit = {},
    onOpenPlaylists: () -> Unit = {},
    onOpenArtists: () -> Unit = {},
    onOpenAlbums: () -> Unit = {},
    onOpenStatistics: () -> Unit = {}
) {
    val coroutineScope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val dispatchDrawerAction: (() -> Unit) -> Unit = { action ->
        currentOnDismiss()
        coroutineScope.launch {
            delay(110)
            action()
        }
    }

    OtoDrawerHost(
        visible = visible,
        onDismiss = onDismiss
    ) {
        val accent = LocalAccentColor.current
        DrawerHeroHeader(
            currentTrack = currentTrack,
            accent = accent
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp)
        ) {
            OtoSectionEyebrow(
                text = "Audio Engine",
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )

            val signalBadge = when {
                !isDacConnected -> "OFF"
                isBitPerfectDirectPass -> "BIT-PERFECT"
                else -> "UAC2"
            }
            DrawerMenuRow(
                title = "USB DAC & Signal Path",
                trailingBadge = signalBadge,
                highlighted = isDacConnected,
                icon = { GlyphUsbDac(color = if (isDacConnected) accent else m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenSignalPath) },
                onLongClick = { dispatchDrawerAction(onTriggerDacWarmup) }
            )

            val dspBadge = when {
                isPeqActive && isCompressorActive -> "PEQ + DYN"
                isPeqActive -> "PEQ ON"
                isCompressorActive -> "DYN ON"
                else -> "FLAT"
            }
            DrawerMenuRow(
                title = "Audio DSP Studio",
                trailingBadge = dspBadge,
                highlighted = isPeqActive || isCompressorActive,
                icon = { GlyphEqualizer(color = if (isPeqActive || isCompressorActive) accent else m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenPeq) }
            )

            DrawerMenuRow(
                title = "Precision Volume",
                trailingBadge = "${(currentVolume * 100f).toInt()}%",
                icon = { GlyphVolume(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenVolume) }
            )

            DrawerMenuRow(
                title = "System Logs & Diagnostics",
                icon = { GlyphSignalPulse(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenSystemLogs) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            OtoSectionEyebrow(
                text = "Browse",
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )

            DrawerMenuRow(
                title = "Songs",
                trailingBadge = songCount.toString(),
                icon = { GlyphLibrary(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenSongs) }
            )

            DrawerMenuRow(
                title = "Folders",
                trailingBadge = folderCount.toString(),
                icon = { GlyphFolder(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenFolders) }
            )

            DrawerMenuRow(
                title = "Playlists",
                trailingBadge = playlistCount.toString(),
                icon = { GlyphPlaylists(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenPlaylists) }
            )

            DrawerMenuRow(
                title = "Artists",
                trailingBadge = artistCount.toString(),
                icon = { GlyphArtist(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenArtists) }
            )

            DrawerMenuRow(
                title = "Albums",
                trailingBadge = albumCount.toString(),
                icon = { GlyphAlbum(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenAlbums) }
            )

            DrawerMenuRow(
                title = "Statistics",
                icon = { GlyphSignalPulse(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenStatistics) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            OtoSectionEyebrow(
                text = "Library & App",
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )

            DrawerMenuRow(
                title = "Music Folder",
                trailingBadge = musicFolderName,
                icon = { GlyphFolder(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenFolderPicker) }
            )

            DrawerMenuRow(
                title = "Rescan Library",
                icon = { GlyphRefresh(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onRefreshLibrary) }
            )

            DrawerMenuRow(
                title = "Settings",
                icon = { GlyphSettings(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenSettings) }
            )

            DrawerMenuRow(
                title = "Updates",
                trailingBadge = if (hasUpdateAvailable) "NEW" else null,
                highlighted = hasUpdateAvailable,
                icon = { GlyphUpdate(color = if (hasUpdateAvailable) Color(0xFF4ADE80) else m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenUpdates) }
            )

            DrawerMenuRow(
                title = "Permissions Setup",
                icon = { GlyphNotification(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenPermissions) }
            )

            DrawerMenuRow(
                title = "About & Support",
                icon = { GlyphInfo(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                onClick = { dispatchDrawerAction(onOpenAbout) }
            )
        }
    }
}
