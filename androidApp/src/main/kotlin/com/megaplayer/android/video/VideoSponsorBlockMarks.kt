package com.megaplayer.android.video

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.megaplayer.android.youtube.YouTubeSponsorBlock
import com.megaplayer.shared.playback.sponsorblock.SPONSOR_BLOCK_HIGHLIGHT
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockAnswer
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockContributor
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockDraft
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockDraftProblem
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockPart
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockReply
import com.megaplayer.shared.playback.sponsorblock.problem
import com.megaplayer.shared.playback.sponsorblock.sponsorBlockCategoryIds
import com.megaplayer.shared.playback.sponsorblock.sponsorBlockKindIds
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.components.GroupSheetContent
import com.megaplayer.shared.ui.components.SheetButtons
import com.megaplayer.shared.ui.components.SheetCard
import com.megaplayer.shared.ui.components.SheetChips
import com.megaplayer.shared.ui.components.SheetLabel
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.settings.sponsorBlockColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/** The mark the user is making and what has been sent. It outlives the sheet, which is closed to watch on. */
internal object SponsorBlockMarking {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var videoId by mutableStateOf<String?>(null)
    private var previewJob: Job? = null

    var start by mutableStateOf<Long?>(null)
    var end by mutableStateOf<Long?>(null)
    var category by mutableStateOf("sponsor")
    var sending by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    /** Marks voted on since the app was started. */
    val voted = mutableStateMapOf<String, Boolean>()

    /** Starts over when another video is opened. */
    fun open(id: String) {
        message = null
        if (videoId == id) return
        videoId = id
        clear()
    }

    fun hasDraft(id: String) = videoId == id && (start != null || end != null)

    fun clear() {
        start = null
        end = null
    }

    fun draft(): SponsorBlockDraft? {
        val from = start ?: return null
        return SponsorBlockDraft(from, if (category == SPONSOR_BLOCK_HIGHLIGHT) from else end ?: return null, category)
    }

    /** Plays from a moment before the mark and leaves it, as others will see it. */
    @OptIn(UnstableApi::class)
    fun preview(
        player: ExoPlayer,
        draft: SponsorBlockDraft,
    ) {
        previewJob?.cancel()
        val item = player.currentMediaItem ?: return
        previewJob =
            scope.launch {
                YouTubeSponsorBlock.paused = true
                try {
                    YouTubeSponsorBlock.seekExactly(player, (draft.startMs - 2_000).coerceAtLeast(0))
                    player.play()
                    if (draft.category == SPONSOR_BLOCK_HIGHLIGHT) return@launch
                    // A seek or a pause of the user ends it.
                    while (player.currentMediaItem == item && player.playWhenReady) {
                        val position = player.currentPosition
                        if (position >= draft.endMs || position < draft.startMs - 3_000) break
                        if (position >= draft.startMs) {
                            YouTubeSponsorBlock.seekExactly(player, draft.endMs)
                            // The marks of others would skip it again while the player is on its way.
                            delay(1_000)
                            break
                        }
                        delay(30)
                    }
                } finally {
                    YouTubeSponsorBlock.paused = false
                }
            }
    }

    fun send(
        id: String,
        durationMs: Long,
        draft: SponsorBlockDraft,
    ) = run("Отметка отправлена. Спасибо!", id, onDone = ::clear) { SponsorBlockContributor.shared.submit(id, durationMs, draft) }

    fun vote(
        id: String,
        part: SponsorBlockPart,
        up: Boolean,
    ) = run("Голос отправлен", id, onDone = { voted[part.uuid] = up }) { SponsorBlockContributor.shared.vote(part.uuid, up) }

    fun changeKind(
        id: String,
        part: SponsorBlockPart,
        category: String,
    ) = run("Предложен другой вид", id, onDone = {}) { SponsorBlockContributor.shared.voteCategory(part.uuid, category) }

    private fun run(
        success: String,
        id: String,
        onDone: () -> Unit,
        request: suspend () -> SponsorBlockReply,
    ) {
        if (sending) return
        sending = true
        message = null
        scope.launch {
            try {
                val reply = request()
                message = if (reply.answer == SponsorBlockAnswer.DONE) success else reply.text()
                if (reply.answer == SponsorBlockAnswer.DONE) {
                    onDone()
                    YouTubeSponsorBlock.reload(id)
                }
            } finally {
                sending = false
            }
        }
    }
}

internal fun SponsorBlockReply.text(): String =
    when (answer) {
        SponsorBlockAnswer.DONE -> "Готово"
        SponsorBlockAnswer.ALREADY_THERE -> "Такая отметка уже есть"
        SponsorBlockAnswer.TOO_OFTEN -> "Слишком часто. Попробуйте позже"
        SponsorBlockAnswer.NO_ANSWER -> "Сервер не ответил. Проверьте интернет и попробуйте ещё раз"
        SponsorBlockAnswer.REFUSED -> "Сервер не принял" + reason?.let { ": $it" }.orEmpty()
    }

private fun SponsorBlockDraftProblem.text(): String =
    when (this) {
        SponsorBlockDraftProblem.OUTSIDE -> "Отметка выходит за пределы ролика"
        SponsorBlockDraftProblem.TOO_SHORT -> "Конец должен быть хотя бы на секунду позже начала"
        SponsorBlockDraftProblem.TOO_LONG -> "Отметка занимает почти весь ролик. Такую сервер не примет"
    }

/** With tenths of a second: marks are set more exactly than the clock of the player shows. */
internal fun exactTime(ms: Long): String {
    val tenths = ms.coerceAtLeast(0) / 100
    return formatDuration(tenths * 100) + "," + String.format(Locale.ROOT, "%d", tenths % 10)
}

private val timeSteps = listOf(-1_000L to "−1 с", -100L to "−0,1 с", 100L to "+0,1 с", 1_000L to "+1 с")

/** Own marks in a video and votes for the marks of others. */
@UnstableApi
@Composable
internal fun SponsorBlockMarksPage(
    videoId: String,
    player: ExoPlayer,
    onBack: (() -> Unit)?,
    onClose: () -> Unit,
) {
    val settings = Settings.shared
    val marking = SponsorBlockMarking
    LaunchedEffect(videoId) { marking.open(videoId) }
    GroupSheetContent(
        title = "Отметки",
        icon = MegaPlayerIcons.Outlined.FastForward,
        supportingText = "SponsorBlock",
        onBack = onBack,
    ) {
        if (!settings.sponsorBlockRulesAccepted) {
            SheetCard {
                Text("Отметки видят и пропускают другие зрители, поэтому:", style = MaterialTheme.typography.titleMedium)
                Text(
                    "• отмечайте только саму вставку, без полезного до и после неё\n" +
                        "• выбирайте верный вид\n" +
                        "• не отмечайте то, что просто не нравится\n" +
                        "• голосуйте против, только если отметка ошибочна\n\n" +
                        "На сервер SponsorBlock уходят номер ролика, время, вид и ваш случайный ID. Имя и аккаунт не отправляются. " +
                        "Отметки открыты для всех.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            SheetButtons("Понятно", onConfirm = { settings.sponsorBlockRulesAccepted = true })
            return@GroupSheetContent
        }
        marking.message?.let {
            SheetCard(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        NewMark(videoId, player, onClose)
        val parts = YouTubeSponsorBlock.parts[videoId].orEmpty().filter { it.uuid.isNotEmpty() }
        SheetLabel(if (parts.isEmpty()) "В этом ролике ещё нет отметок" else "Отметки в этом ролике")
        parts.forEach { part ->
            MarkCard(videoId, part) {
                YouTubeSponsorBlock.seekExactly(player, part.range.first)
                onClose()
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun NewMark(
    videoId: String,
    player: ExoPlayer,
    onClose: () -> Unit,
) {
    val marking = SponsorBlockMarking
    val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
    val highlight = marking.category == SPONSOR_BLOCK_HIGHLIGHT
    SheetCard {
        Text("Новая отметка", style = MaterialTheme.typography.titleMedium)
        MarkTime(if (highlight) "Момент" else "Начало", marking.start, player, duration) { marking.start = it }
        if (!highlight) MarkTime("Конец", marking.end, player, duration) { marking.end = it }
        if (marking.start == null || (!highlight && marking.end == null)) {
            Text(
                "Окно можно закрыть и смотреть дальше: начатая отметка сохранится",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    SheetChips(sponsorBlockKindIds.map { it to sponsorBlockKindName(it) }, marking.category, title = "Вид") { marking.category = it }
    val draft = marking.draft()
    val refusal = draft?.problem(duration)
    refusal?.let {
        Text(
            it.text(),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
    val ready = draft != null && refusal == null && !marking.sending
    SheetButtons(
        confirmText = if (marking.sending) "Отправка…" else "Отправить",
        onConfirm = { draft?.let { marking.send(videoId, duration, it) } },
        confirmEnabled = ready,
        dismissText = "Проверить",
        dismissEnabled = ready,
        onDismiss = {
            draft?.let {
                marking.preview(player, it)
                onClose()
            }
        },
    )
}

@Composable
private fun MarkTime(
    name: String,
    time: Long?,
    player: ExoPlayer,
    duration: Long,
    onTime: (Long) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                time?.let(::exactTime) ?: "—",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { if (time == null) contentDescription = "не задано" },
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { onTime(player.currentPosition.coerceIn(0, duration.coerceAtLeast(0))) }) { Text("Сейчас") }
            if (time != null) {
                timeSteps.forEach { (step, label) ->
                    TextButton(
                        onClick = { onTime((time + step).coerceIn(0, duration.coerceAtLeast(0))) },
                        modifier = Modifier.semantics { contentDescription = "$name $label" },
                    ) { Text(label) }
                }
            }
        }
    }
}

/** A mark of somebody else. A press opens what can be done with it. */
@Composable
private fun MarkCard(
    videoId: String,
    part: SponsorBlockPart,
    onGoTo: () -> Unit,
) {
    val marking = SponsorBlockMarking
    val highlight = part.category == SPONSOR_BLOCK_HIGHLIGHT
    var open by remember(part.uuid) { mutableStateOf(false) }
    var changesKind by remember(part.uuid) { mutableStateOf(false) }
    SheetCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { open = !open }
                    .semantics { stateDescription = if (open) "Развёрнуто" else "Свёрнуто" }
                    .heightIn(min = 48.dp),
        ) {
            Box(Modifier.size(16.dp).background(sponsorBlockColor(part.category), CircleShape))
            Column(Modifier.weight(1f)) {
                Text(sponsorBlockKindName(part.category), style = MaterialTheme.typography.titleMedium)
                val from = exactTime(part.range.first)
                Text(
                    listOfNotNull(
                        if (highlight) from else "$from – ${exactTime(part.range.last)}",
                        marking.voted[part.uuid]?.let { if (it) "вы за" else "вы против" },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (open) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onGoTo) { Text("Перейти") }
                TextButton(onClick = { marking.vote(videoId, part, up = true) }, enabled = !marking.sending) { Text("Верно") }
                TextButton(onClick = { marking.vote(videoId, part, up = false) }, enabled = !marking.sending) { Text("Неверно") }
                // A moment cannot become a part, nor the other way round.
                if (!highlight) TextButton(onClick = { changesKind = !changesKind }) { Text("Другой вид") }
            }
            if (changesKind) {
                SheetChips(
                    options = (sponsorBlockCategoryIds - part.category).map { it to sponsorBlockKindName(it) },
                    selected = null,
                    title = "Что это на самом деле",
                ) {
                    changesKind = false
                    marking.changeKind(videoId, part, it)
                }
            }
        }
    }
}
