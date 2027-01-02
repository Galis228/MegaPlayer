package com.megaplayer.shared.ui.video

import androidx.compose.ui.graphics.vector.ImageVector
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.video_button_audio_track
import com.megaplayer.shared.generated.resources.video_button_back
import com.megaplayer.shared.generated.resources.video_button_background
import com.megaplayer.shared.generated.resources.video_button_captions
import com.megaplayer.shared.generated.resources.video_button_fullscreen
import com.megaplayer.shared.generated.resources.video_button_lock
import com.megaplayer.shared.generated.resources.video_button_more
import com.megaplayer.shared.generated.resources.video_button_next
import com.megaplayer.shared.generated.resources.video_button_pip
import com.megaplayer.shared.generated.resources.video_button_play
import com.megaplayer.shared.generated.resources.video_button_previous
import com.megaplayer.shared.generated.resources.video_button_queue
import com.megaplayer.shared.generated.resources.video_button_rotate
import com.megaplayer.shared.generated.resources.video_button_speed
import com.megaplayer.shared.generated.resources.video_button_step_back
import com.megaplayer.shared.generated.resources.video_button_step_forward
import com.megaplayer.shared.generated.resources.video_button_to_fullscreen
import com.megaplayer.shared.settings.VideoButton
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.icons.materialSymbol
import org.jetbrains.compose.resources.StringResource

private val VideoButton.label: StringResource
    get() =
        when (this) {
            VideoButton.BACK -> Res.string.video_button_back
            VideoButton.SPEED -> Res.string.video_button_speed
            VideoButton.AUDIO_TRACK -> Res.string.video_button_audio_track
            VideoButton.CAPTIONS -> Res.string.video_button_captions
            VideoButton.QUEUE -> Res.string.video_button_queue
            VideoButton.MORE -> Res.string.video_button_more
            VideoButton.PREVIOUS -> Res.string.video_button_previous
            VideoButton.STEP_BACK -> Res.string.video_button_step_back
            VideoButton.PLAY -> Res.string.video_button_play
            VideoButton.STEP_FORWARD -> Res.string.video_button_step_forward
            VideoButton.NEXT -> Res.string.video_button_next
            VideoButton.LOCK -> Res.string.video_button_lock
            VideoButton.FULLSCREEN -> Res.string.video_button_fullscreen
            VideoButton.ROTATE -> Res.string.video_button_rotate
            VideoButton.BACKGROUND -> Res.string.video_button_background
            VideoButton.PIP -> Res.string.video_button_pip
        }

/** The icons to choose from. The first is the usual one; the order is saved, so new ones go to the end. */
private val VideoButton.icons: List<ImageVector>
    get() =
        when (this) {
            VideoButton.BACK -> {
                listOf(
                    MegaPlayerIcons.AutoMirrored.Filled.ArrowBack,
                    MegaPlayerIcons.AutoMirrored.Filled.KeyboardArrowLeft,
                    MegaPlayerIcons.Rounded.KeyboardArrowDown,
                    MegaPlayerIcons.Filled.Close,
                )
            }

            VideoButton.SPEED -> {
                listOf(MegaPlayerIcons.Filled.Speed, MegaPlayerIcons.Outlined.Timer, MegaPlayerIcons.Outlined.Bolt)
            }

            VideoButton.AUDIO_TRACK -> {
                listOf(MegaPlayerIcons.Outlined.Equalizer, MegaPlayerIcons.Outlined.GraphicEq, MegaPlayerIcons.Outlined.Language)
            }

            VideoButton.CAPTIONS -> {
                listOf(
                    MegaPlayerIcons.Filled.ClosedCaption,
                    MegaPlayerIcons.Outlined.ClosedCaption,
                    MegaPlayerIcons.Outlined.Notes,
                    MegaPlayerIcons.Outlined.Translate,
                )
            }

            VideoButton.QUEUE -> {
                listOf(
                    MegaPlayerIcons.AutoMirrored.Filled.QueueMusic,
                    MegaPlayerIcons.AutoMirrored.Filled.PlaylistPlay,
                    MegaPlayerIcons.AutoMirrored.Filled.List,
                )
            }

            VideoButton.MORE -> {
                listOf(
                    MegaPlayerIcons.Filled.MoreVert,
                    MegaPlayerIcons.Filled.MoreHoriz,
                    MegaPlayerIcons.Outlined.Settings,
                    MegaPlayerIcons.Outlined.Tune,
                )
            }

            VideoButton.PREVIOUS -> {
                listOf(
                    MegaPlayerIcons.Rounded.SkipPrevious,
                    MegaPlayerIcons.Filled.ChevronLeft,
                    MegaPlayerIcons.AutoMirrored.Filled.ArrowBack,
                )
            }

            VideoButton.STEP_BACK -> {
                listOf(
                    MegaPlayerIcons.Outlined.Replay,
                    VideoIcons.FastRewind,
                    MegaPlayerIcons.Outlined.Undo,
                    MegaPlayerIcons.Filled.ChevronLeft,
                )
            }

            VideoButton.PLAY -> {
                listOf(MegaPlayerIcons.Rounded.PlayArrow, MegaPlayerIcons.Filled.PlayArrow, MegaPlayerIcons.Outlined.PlayArrow)
            }

            VideoButton.STEP_FORWARD -> {
                listOf(MegaPlayerIcons.Outlined.FastForward, VideoIcons.Forward, VideoIcons.Redo, MegaPlayerIcons.Filled.ChevronRight)
            }

            VideoButton.NEXT -> {
                listOf(
                    MegaPlayerIcons.Rounded.SkipNext,
                    MegaPlayerIcons.Filled.ChevronRight,
                    MegaPlayerIcons.AutoMirrored.Filled.ArrowForward,
                )
            }

            VideoButton.LOCK -> {
                listOf(MegaPlayerIcons.Rounded.LockOpen, MegaPlayerIcons.Rounded.Lock, MegaPlayerIcons.Outlined.Security)
            }

            VideoButton.FULLSCREEN -> {
                listOf(
                    MegaPlayerIcons.Filled.FullscreenExit,
                    MegaPlayerIcons.Outlined.AspectRatio,
                    MegaPlayerIcons.Rounded.KeyboardArrowDown,
                )
            }

            VideoButton.ROTATE -> {
                listOf(MegaPlayerIcons.Outlined.Sync, MegaPlayerIcons.Outlined.ScreenRotation, MegaPlayerIcons.Outlined.Refresh)
            }

            VideoButton.BACKGROUND -> {
                listOf(
                    MegaPlayerIcons.Outlined.Headphones,
                    MegaPlayerIcons.Filled.MusicNote,
                    MegaPlayerIcons.AutoMirrored.Filled.VolumeUp,
                )
            }

            VideoButton.PIP -> {
                listOf(
                    MegaPlayerIcons.Filled.PictureInPicture,
                    MegaPlayerIcons.Outlined.PictureInPicture,
                    MegaPlayerIcons.AutoMirrored.Filled.OpenInNew,
                )
            }
        }

/** The same for the small player, where three buttons lead somewhere else. */
private val VideoButton.compactIcons: List<ImageVector>
    get() =
        when (this) {
            VideoButton.BACK -> {
                listOf(
                    MegaPlayerIcons.Rounded.KeyboardArrowDown,
                    MegaPlayerIcons.AutoMirrored.Filled.ArrowBack,
                    MegaPlayerIcons.AutoMirrored.Filled.KeyboardArrowLeft,
                    MegaPlayerIcons.Filled.Close,
                )
            }

            VideoButton.MORE -> {
                listOf(
                    MegaPlayerIcons.Outlined.Tune,
                    MegaPlayerIcons.Outlined.Settings,
                    MegaPlayerIcons.Filled.MoreVert,
                    MegaPlayerIcons.Filled.MoreHoriz,
                )
            }

            VideoButton.FULLSCREEN -> {
                listOf(
                    MegaPlayerIcons.Filled.Fullscreen,
                    MegaPlayerIcons.Outlined.AspectRatio,
                    MegaPlayerIcons.Outlined.ScreenRotation,
                )
            }

            else -> {
                icons
            }
        }

fun VideoButton.icons(compact: Boolean): List<ImageVector> = if (compact) compactIcons else icons

fun VideoButton.label(compact: Boolean): StringResource =
    if (compact && this == VideoButton.FULLSCREEN) Res.string.video_button_to_fullscreen else label

fun VideoButton.icon(
    choice: Int,
    compact: Boolean = false,
): ImageVector = icons(compact).let { it.getOrElse(choice) { _ -> it.first() } }

/** What the play button shows while the video plays. */
fun pauseIcon(choice: Int): ImageVector = if (choice == 0) MegaPlayerIcons.Rounded.Pause else MegaPlayerIcons.Filled.Pause

/** The mirror images of icons that point the other way. */
private object VideoIcons {
    val FastRewind: ImageVector by lazy {
        materialSymbol(
            name = "Video.FastRewind",
            pathData =
                "M860-240 500-480l360-240v480ZM460-240 100-480l360-240v480ZM380-390v-180l-136 90 136 90ZM780-390v-180l-136 90 136 90Z",
        )
    }

    val Forward: ImageVector by lazy {
        materialSymbol(
            name = "Video.Forward",
            pathData =
                "M480-80q75 0 140.5-28.5t114-77q48.5-48.5 77-114T840-440h-80q0 117-81.5 198.5T480-160q-117 0-198.5-81.5T200-440" +
                    "q0-117 81.5-198.5T480-720h6l-62 62 56 58 160-160-160-160-56 58 62 62h-6q-75 0-140.5 28.5t-114 77q-48.5 48.5-77" +
                    " 114T120-440q0 75 28.5 140.5t77 114q48.5 48.5 114 77T480-80Z",
        )
    }

    val Redo: ImageVector by lazy {
        materialSymbol(
            name = "Video.Redo",
            pathData =
                "M680-200v-80h-284q-63 0-109.5-40T240-420q0-60 46.5-100T396-560H648l-104 104 56 56 200-200-200-200-56 56 104 10" +
                    "4h-252q-97 0-166.5 63T160-420q0 94 69.5 157T396-200H680Z",
        )
    }
}
