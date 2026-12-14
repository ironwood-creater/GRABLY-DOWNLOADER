package com.grabbly.downloader.ui.quick

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.grabbly.downloader.data.DownloadOption
import com.grabbly.downloader.data.Platform
import com.grabbly.downloader.ui.components.GrablyMark
import com.grabbly.downloader.ui.components.PlatformBadge
import com.grabbly.downloader.ui.components.ProgressLine
import com.grabbly.downloader.ui.components.Thumbnail
import com.grabbly.downloader.ui.home.OptionRow
import com.grabbly.downloader.ui.icons.GrablyIcons
import com.grabbly.downloader.ui.theme.grably
import com.grabbly.downloader.util.Format
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long "Downloading…" stays before the popup gets out of the way */
private const val CLOSE_AFTER_START_MS = 2_500L

/**
 * A small card that slides up from the bottom over the app the link came from, with one Download
 * button. Tapping outside it, Back or the cross closes it.
 */
@Composable
fun QuickDownloadPopup(
    state: QuickState?,
    onDownload: () -> Unit,
    onDownloadOption: (DownloadOption) -> Unit,
    onOpenApp: (link: String?) -> Unit,
    onSeeDownloads: () -> Unit,
    /** Called once a download started, before the popup closes by itself; returns when it may close */
    onStarted: suspend () -> Unit,
    onClose: () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { shown = true }

    fun close() {
        if (!shown) return
        shown = false
        scope.launch {
            delay(220) // let it slide away first
            onClose()
        }
    }

    BackHandler { close() }

    LaunchedEffect(state is QuickState.Started) {
        if (state is QuickState.Started) {
            onStarted()
            delay(CLOSE_AFTER_START_MS)
            close()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = shown, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "Close",
                        onClick = ::close,
                    ),
            )
        }
        AnimatedVisibility(
            visible = shown,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .testTag("quick-download"),
            ) {
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 20.dp)
                        .animateContentSize(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GrablyMark(size = 24.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Grably",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = ::close) {
                            Icon(GrablyIcons.Close, contentDescription = "Close", tint = MaterialTheme.grably.muted)
                        }
                    }
                    Column(Modifier.padding(end = 8.dp)) {
                        Spacer(Modifier.height(4.dp))
                        when (state) {
                            null, QuickState.ReadingClipboard -> Working(null, "Reading the copied link…", null)
                            is QuickState.Finding -> Working(state.platform, "Finding your video…", state.url)
                            is QuickState.Ready -> Ready(state, onDownload, onDownloadOption, onOpenApp)
                            is QuickState.Started -> Started(state, onSeeDownloads)
                            is QuickState.Problem -> Problem(state, onOpenApp, ::close)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Working(platform: Platform?, title: String, detail: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (platform != null) {
            PlatformBadge(platform, size = 40.dp)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.grably.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    ProgressLine(null)
}

@Composable
private fun Ready(
    state: QuickState.Ready,
    onDownload: () -> Unit,
    onDownloadOption: (DownloadOption) -> Unit,
    onOpenApp: (String?) -> Unit,
) {
    val video = state.video
    val platform = Platform.fromKey(video.platform)
    var showQualities by rememberSaveable { mutableStateOf(false) }
    var tapped by remember { mutableStateOf(false) } // one tap only

    Row(verticalAlignment = Alignment.CenterVertically) {
        Thumbnail(
            url = video.thumbnail,
            duration = Format.duration(video.duration),
            modifier = Modifier.size(width = 64.dp, height = 84.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (platform != null) {
                    PlatformBadge(platform, size = 18.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    listOfNotNull(video.platformName, video.uploader).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.grably.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                video.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    Button(
        onClick = {
            if (!tapped) {
                tapped = true
                onDownload()
            }
        },
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
    ) {
        Icon(GrablyIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            if (state.isAlbum) "Download all ${state.picks.size}" else "Download",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        if (!state.isAlbum) {
            Spacer(Modifier.width(8.dp))
            Text(
                state.picks.first().second.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
            )
        }
    }
    when {
        state.isAlbum -> TextButton(onClick = { onOpenApp(video.url) }, modifier = Modifier.fillMaxWidth()) {
            Text("Choose which ones in Grably")
        }
        video.options.size > 1 -> {
            TextButton(onClick = { showQualities = !showQualities }, modifier = Modifier.fillMaxWidth()) {
                Text(if (showQualities) "Hide other qualities" else "Other qualities")
            }
            if (showQualities) {
                Column(
                    Modifier
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    video.options.forEach { option ->
                        OptionRow(option = option, recommended = false, onClick = {
                            if (!tapped) {
                                tapped = true
                                onDownloadOption(option)
                            }
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun Started(state: QuickState.Started, onSeeDownloads: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(40.dp)
                .background(MaterialTheme.grably.accentSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(GrablyIcons.Check, contentDescription = null, tint = MaterialTheme.grably.onAccentSoft, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (state.count > 1) "Downloading ${state.count} files" else "Downloading",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                state.title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.grably.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "Keep watching. Grably lets you know when it's saved to your gallery.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.grably.muted,
    )
    TextButton(onClick = onSeeDownloads, modifier = Modifier.fillMaxWidth()) { Text("See downloads") }
}

@Composable
private fun Problem(state: QuickState.Problem, onOpenApp: (String?) -> Unit, onClose: () -> Unit) {
    Text(state.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = { onOpenApp(state.link) }, modifier = Modifier.weight(1f)) { Text("Open Grably") }
        Button(
            onClick = onClose,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.weight(1f),
        ) { Text("OK") }
    }
}
