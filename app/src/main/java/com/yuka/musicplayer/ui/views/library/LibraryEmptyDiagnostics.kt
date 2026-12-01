package com.yuka.musicplayer.ui.views.library

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.util.scanner.AudioDiscoveryEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Empty-state diagnostics for Library All Songs: scanning spinner, no-filter-matches placeholder,
 * or actionable empty-folder troubleshooting (.nomedia check runs off-thread on Dispatchers.IO).
 */
@Composable
internal fun LibraryEmptyDiagnostics(
    isScanning: Boolean,
    hasActiveQueryOrFilter: Boolean,
    musicRootDirectory: File,
    isAllFilesAccessGranted: Boolean,
    accent: Color,
    onRequestAllFilesAccess: () -> Unit,
    onRefresh: () -> Unit,
    onChangeDirectory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        if (isScanning) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                CircularProgressIndicator(
                    color = accent,
                    modifier = Modifier.size(36.dp),
                    strokeWidth = 3.dp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Scanning music library...",
                    color = m3OnSurface(),
                    fontSize = 14.sp,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = musicRootDirectory.name,
                    color = m3OnSurfaceVariant(),
                    fontSize = 12.sp,
                    fontFamily = ModernSansFont
                )
            }
        } else if (hasActiveQueryOrFilter) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GlyphMusicNote(color = m3OnSurfaceVariant().copy(alpha = 0.40f), modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "No matching tracks found",
                    color = m3OnSurfaceVariant(),
                    fontSize = 14.sp,
                    fontFamily = ModernSansFont
                )
            }
        } else {
            val isAndroid11Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
            val blockingNomedia by produceState(initialValue = emptyList<String>(), key1 = musicRootDirectory) {
                value = withContext(Dispatchers.IO) {
                    AudioDiscoveryEngine.findBlockingNomediaFiles(musicRootDirectory)
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                GlyphFolder(color = m3OnSurfaceVariant().copy(alpha = 0.40f), modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "No music files found",
                    color = m3OnSurface(),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ModernSansFont
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Active Folder: ${musicRootDirectory.absolutePath}",
                    color = m3OnSurfaceVariant(),
                    fontSize = 12.sp,
                    fontFamily = ModernSansFont,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (blockingNomedia.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OtoGroupedCard(
                        position = GroupedCardPosition.SINGLE,
                        containerColor = Color(0xFFFF9100).copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = ".nomedia detected in ancestor folder:\n${File(blockingNomedia.first()).parentFile?.name ?: "parent"}",
                            color = Color(0xFFFF9100),
                            fontSize = 11.5.sp,
                            fontFamily = ModernSansFont,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                if (isAndroid11Plus && !isAllFilesAccessGranted) {
                    Spacer(modifier = Modifier.height(14.dp))
                    OtoGroupedCard(
                        position = GroupedCardPosition.SINGLE,
                        containerColor = accent.copy(alpha = 0.14f),
                        onClick = onRequestAllFilesAccess
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = "Enable All Files Access",
                                color = accent,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = ModernSansFont
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Samsung One UI / Android 11 hides FLAC files under subfolders until All Files Access is granted.",
                                color = m3OnSurfaceVariant(),
                                fontSize = 11.sp,
                                fontFamily = ModernSansFont,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OtoTonalButton(
                        text = "Rescan",
                        onClick = onRefresh,
                        height = 42.dp,
                        modifier = Modifier.weight(1f)
                    )
                    OtoTonalButton(
                        text = "Change Folder",
                        onClick = onChangeDirectory,
                        filled = true,
                        height = 42.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
