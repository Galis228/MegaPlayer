package com.megaplayer.shared.ui.mobile

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.megaplayer.shared.db.MusicDatabase
import com.megaplayer.shared.db.entities.PlaylistEntity
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.playlist.PlaylistDestination
import com.megaplayer.shared.playlist.PlaylistSave
import com.megaplayer.shared.playlist.createStoredLocalPlaylist
import com.megaplayer.shared.playlist.createStoredPlaylist
import com.megaplayer.shared.playlist.removeSongFromStoredPlaylist
import com.megaplayer.shared.state.GlobalYouTubeRepository
import com.megaplayer.shared.ui.components.PlaylistDuplicatePrompt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal class MobilePlaylistWorkflow(
    private val database: MusicDatabase,
    private val scope: CoroutineScope,
    private val create: suspend (String, Boolean) -> Result<PlaylistEntity>,
    private val canCreateRemote: () -> Boolean,
) {
    var songs by mutableStateOf<List<SongItem>>(emptyList())
        private set
    val song: SongItem? get() = songs.firstOrNull()
    val prompt = PlaylistDuplicatePrompt()
    private lateinit var save: PlaylistSave

    /** Leads to the menu the chooser was opened from. */
    var onBack by mutableStateOf<(() -> Unit)?>(null)
        private set
    private var onClosed: (() -> Unit)? = null
    var creating by mutableStateOf(false)
        private set
    val name = TextFieldState()
    var createLocally by mutableStateOf(true)
    val remoteCreationAvailable: Boolean get() = canCreateRemote()
    var busy by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var selectedPlaylists by mutableStateOf<List<PlaylistEntity>>(emptyList())
        private set

    // Editable playlists that already contain a single chosen song. They show as checked, and unchecking one removes the song.
    private var removable by mutableStateOf<List<PlaylistEntity>>(emptyList())
    private var deselectedIds by mutableStateOf<Set<String>>(emptySet())

    // The latest membership, applied once the workflow is idle so updates that arrive while busy are not lost.
    private var containing: List<PlaylistEntity> = emptyList()
    val removableIds: Set<String> get() = removable.mapTo(mutableSetOf()) { it.id }
    val selectedIds: Set<String>
        get() = selectedPlaylists.mapTo(mutableSetOf()) { it.id } + (removableIds - deselectedIds)
    private val removals: List<PlaylistEntity> get() = removable.filter { it.id in deselectedIds }
    var failedIds by mutableStateOf<Set<String>>(emptySet())
        private set

    fun select(song: SongItem) = select(listOf(song))

    fun select(
        songs: List<SongItem>,
        onBack: (() -> Unit)? = null,
        onClosed: (() -> Unit)? = null,
    ) {
        // The chooser stays with the songs it is busy with, and the menu must not wait for it.
        if (busy) {
            onClosed?.invoke()
            return
        }
        this.onBack = onBack
        this.onClosed = onClosed
        this.songs = songs.toList()
        save = PlaylistSave(database)
        selectedPlaylists = emptyList()
        removable = emptyList()
        deselectedIds = emptySet()
        containing = emptyList()
        failedIds = emptySet()
        failed = false
    }

    fun dismissSong() {
        if (!busy) {
            failed = false
            close()
        }
    }

    fun goBack() {
        if (busy) return
        val back = onBack
        onClosed = null
        dismissSong()
        back?.invoke()
    }

    private fun close() {
        songs = emptyList()
        onClosed?.invoke()
        onClosed = null
    }

    fun showCreate() {
        if (busy) return
        creating = true
        createLocally = !canCreateRemote()
        failed = false
    }

    fun dismissCreate() {
        if (busy) return
        creating = false
        name.clearText()
        if (failedIds.isNotEmpty()) failed = true
    }

    fun showContainingPlaylists(playlists: List<PlaylistEntity>) {
        containing = playlists
        if (busy || songs.size != 1) return
        // Membership reloads start empty and fill in, so a known playlist leaves only when its removal succeeds.
        val known = removableIds
        // A YouTube Music playlist can only lose the song while the account can still edit it.
        val remoteEditable = canCreateRemote()
        removable =
            removable +
            playlists.filter { it.isEditable && (it.isLocal || it.browseId == null || remoteEditable) && it.id !in known }
        val ids = removableIds
        selectedPlaylists = selectedPlaylists.filterNot { it.id in ids }
    }

    // A playlist deleted or hidden while the sheet is open can no longer be a removal target.
    fun keepAvailablePlaylists(ids: Set<String>) {
        val discarded = removableIds - ids
        removable = removable.filter { it.id in ids }
        deselectedIds = deselectedIds intersect ids
        // Only a discarded failure is cleared; a playlist creation error stays until retry or dismissal.
        if (failedIds.any { it in discarded }) {
            failedIds = failedIds - discarded
            failed = failedIds.isNotEmpty()
        }
        containing = containing.filter { it.id in ids }
    }

    fun togglePlaylist(playlist: PlaylistEntity) {
        if (busy) return
        if (playlist.id in removableIds) {
            deselectedIds = if (playlist.id in deselectedIds) deselectedIds - playlist.id else deselectedIds + playlist.id
        } else {
            // A tap during a membership reload is the latest choice, so it overrides an earlier uncheck.
            deselectedIds = deselectedIds - playlist.id
            selectedPlaylists =
                if (selectedPlaylists.any { it.id == playlist.id }) {
                    selectedPlaylists.filterNot { it.id == playlist.id }
                } else {
                    selectedPlaylists + playlist
                }
        }
        failedIds = failedIds - playlist.id
        failed = failedIds.isNotEmpty()
    }

    fun addSelected() {
        if (busy || songs.isEmpty() || (selectedPlaylists.isEmpty() && removals.isEmpty())) return
        busy = true
        scope.launch {
            try {
                finishSelected(applyRemovals = true)
            } finally {
                busy = false
                showContainingPlaylists(containing)
            }
        }
    }

    fun createPlaylist() {
        if (busy || name.text.isBlank()) return
        val requestedName = name.text.toString().trim()
        val hasSongs = songs.isNotEmpty()
        val local = createLocally
        busy = true
        failed = false
        scope.launch {
            try {
                val playlist = create(requestedName, local).getOrNull()
                if (playlist == null) {
                    failed = true
                    return@launch
                }
                creating = false
                name.clearText()
                if (hasSongs) {
                    selectedPlaylists = selectedPlaylists + playlist
                    finishSelected(applyRemovals = false)
                }
            } finally {
                busy = false
                showContainingPlaylists(containing)
            }
        }
    }

    private suspend fun finishSelected(applyRemovals: Boolean) {
        if (applyRemovals) failedIds = emptySet()
        failed = failedIds.isNotEmpty()
        try {
            val destinations = selectedPlaylists.map { PlaylistDestination(it.id, it.name, it.isLocal || it.browseId == null) }
            val submit = save.prepare(destinations, songs, prompt::choose)
            if (applyRemovals) removeDeselected()
            if (!applyRemovals || failedIds.isEmpty()) {
                if (destinations.isNotEmpty()) submit()
                selectedPlaylists = emptyList()
                if (removals.isEmpty()) close()
            }
        } catch (error: CancellationException) {
            currentCoroutineContext().ensureActive()
            failed = true
        } catch (_: Exception) {
            failed = true
        }
    }

    private suspend fun removeDeselected() {
        val song = songs.singleOrNull() ?: return
        for (playlist in removals) {
            if (playlist.id in failedIds || playlist.id !in deselectedIds) continue
            currentCoroutineContext().ensureActive()
            if (removeSongFromStoredPlaylist(database, GlobalYouTubeRepository.instance, playlist.id, song).isSuccess) {
                // The deferred snapshot predates the removal.
                containing = containing.filterNot { it.id == playlist.id }
                removable = removable.filterNot { it.id == playlist.id }
                deselectedIds = deselectedIds - playlist.id
            } else if (playlist.id in deselectedIds) {
                // A target that left the chooser during its removal has no row to retry, so it keeps no error.
                failedIds = failedIds + playlist.id
                failed = true
            }
        }
    }
}

@Composable
internal fun rememberMobilePlaylistWorkflow(
    database: MusicDatabase,
    scope: CoroutineScope,
): MobilePlaylistWorkflow =
    remember(database, scope) {
        MobilePlaylistWorkflow(
            database = database,
            scope = scope,
            canCreateRemote = { GlobalYouTubeRepository.instance.canManagePlaylists() },
            create = { name, local ->
                val repository = GlobalYouTubeRepository.instance
                when {
                    local -> {
                        createStoredLocalPlaylist(database, name)
                    }

                    !repository.canManagePlaylists() -> {
                        Result.failure(IllegalStateException("Playlist authentication required"))
                    }

                    else -> {
                        createStoredPlaylist(database, repository, name)
                            .mapCatching { id ->
                                checkNotNull(database.dao().findPlaylistEntity(id))
                            }.onFailure { if (it is CancellationException) throw it }
                    }
                }
            },
        )
    }

/** Opens the chooser of playlists. A menu that opens it with a way back stays composed and hidden until [open] reports its end. */
class PlaylistAdder internal constructor(
    private val select: (List<SongItem>, (() -> Unit)?, (() -> Unit)?) -> Unit,
) : (List<SongItem>) -> Unit {
    override fun invoke(songs: List<SongItem>) = select(songs, null, null)

    /** One of the two is called: [onBack] by the arrow or the system Back, [onClosed] in any other case. */
    fun open(
        songs: List<SongItem>,
        onBack: () -> Unit,
        onClosed: () -> Unit,
    ) = select(songs, onBack, onClosed)
}

@Composable
fun rememberSongsPlaylistAdder(database: MusicDatabase): PlaylistAdder {
    val workflow = rememberMobilePlaylistWorkflow(database, rememberCoroutineScope())
    if (workflow.song != null || workflow.creating) {
        MobilePlaylistActions(workflow, database)
    }
    return remember(workflow) { PlaylistAdder(workflow::select) }
}
