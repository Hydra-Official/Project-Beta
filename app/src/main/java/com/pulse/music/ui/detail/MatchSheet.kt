package com.pulse.music.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulse.music.data.repository.SearchResults
import com.pulse.music.domain.model.Track
import com.pulse.music.ui.components.ArtworkImage
import com.pulse.music.ui.theme.PulseGreen
import com.pulse.music.ui.theme.PulseSurface
import com.pulse.music.ui.theme.PulseTextPrimary
import com.pulse.music.ui.theme.PulseTextSecondary
import kotlinx.coroutines.delay

data class MatchState(val missing: Track? = null, val saving: Boolean = false, val error: Boolean = false)

@Composable
internal fun MatchRow(track: Track, candidate: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled,
            onClickLabel = if (candidate) "Use this recording" else "Find a match", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ArtworkImage(track.artworkUrl, null, Modifier.size(44.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, color = PulseTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val seconds = track.durationMs / 1000
            val duration = if (seconds > 0) " • ${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}" else ""
            Text(track.artistName + duration, style = MaterialTheme.typography.bodySmall,
                color = PulseTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (candidate && !track.albumTitle.isNullOrBlank()) {
                Text(track.albumTitle, style = MaterialTheme.typography.bodySmall, color = PulseTextSecondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(if (candidate) Icons.Rounded.Add else Icons.Rounded.Search, null, tint = PulseGreen)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MatchSheet(
    state: MatchState,
    tracks: List<Track>,
    open: (Track) -> Unit,
    search: suspend (String) -> SearchResults,
    choose: (Track) -> Unit,
    back: () -> Unit,
    close: () -> Unit,
) {
    val listScroll = rememberLazyListState()
    val saving by rememberUpdatedState(state.saving)
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { !saving || it != SheetValue.Hidden },
        ),
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = state.missing == null),
        containerColor = PulseSurface,
    ) {
        BackHandler(enabled = state.missing != null) { if (!saving) back() }
        AnimatedContent(
            targetState = state.missing,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(.85f).imePadding(),
            transitionSpec = {
                val direction = if (targetState == null) -1 else 1
                (slideInHorizontally(tween(220)) { direction * it / 5 } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(180)) { -direction * it / 5 } + fadeOut(tween(120)))
            },
            label = "Match navigation",
        ) { selected ->
            if (selected == null) {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Needs a match (${tracks.size})", style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f))
                        IconButton(onClick = close) { Icon(Icons.Rounded.Close, "Close") }
                    }
                    LazyColumn(state = listScroll) {
                        items(tracks, key = { it.id }) { track ->
                            MatchRow(track, candidate = false, enabled = state.missing == null) { open(track) }
                        }
                    }
                }
            } else {
                MatchSearch(selected, state, search, choose, back)
            }
        }
    }
}

@Composable
private fun MatchSearch(
    missing: Track,
    state: MatchState,
    search: suspend (String) -> SearchResults,
    choose: (Track) -> Unit,
    back: () -> Unit,
) {
    val initial = "${missing.title} ${missing.artistName}".trim().take(160)
    var query by rememberSaveable(missing.id) { mutableStateOf(initial) }
    var retry by remember { mutableIntStateOf(0) }
    val term = query.trim()
    var results by remember(term, retry) { mutableStateOf<SearchResults?>(null) }
    val scroll = rememberLazyListState()
    LaunchedEffect(term, retry) {
        if (term.isBlank()) return@LaunchedEffect
        if (term != initial) delay(300)
        results = search(term)
        scroll.scrollToItem(0)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back, enabled = !state.saving) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to unmatched songs")
            }
            Column(Modifier.weight(1f)) {
                Text("Find a match", style = MaterialTheme.typography.titleLarge)
                Text("${missing.title} • ${missing.artistName}", color = PulseTextSecondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        OutlinedTextField(value = query, onValueChange = { query = it.take(160) },
            modifier = Modifier.fillMaxWidth().padding(16.dp), enabled = !state.saving,
            singleLine = true, label = { Text("Song or artist") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) })
        val response = results
        val candidates = response?.let { (it.tracks + it.localTracks).filter(Track::isPlayable).distinctBy(Track::id) }.orEmpty()
        if (state.error) Text("Couldn’t save this match. Try again.", Modifier.padding(16.dp))
        when {
            term.length < 2 && candidates.isEmpty() -> Text("Enter at least two characters.", Modifier.padding(16.dp))
            response == null || state.saving -> LinearProgressIndicator(Modifier.fillMaxWidth())
            response.onlineError != null -> TextButton(onClick = { retry++ }) { Text("Search unavailable. Retry") }
            candidates.isEmpty() -> Text("No results. Try a different title or artist.", Modifier.padding(16.dp))
        }
        LazyColumn(state = scroll) {
            items(candidates, key = { it.id }) { track ->
                MatchRow(track, candidate = true, enabled = !state.saving && state.missing == missing) { choose(track) }
            }
        }
    }
}
