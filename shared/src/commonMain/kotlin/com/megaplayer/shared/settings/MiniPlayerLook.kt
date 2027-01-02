package com.megaplayer.shared.settings

/** The place in the list is saved, so new ones go to the end. */
enum class MiniPlayerProgress {
    NONE,
    BOTTOM,
    TOP,
    BACKGROUND,
}

/** The names are saved. */
enum class MiniPlayerBackground {
    DEFAULT,
    BLURRED_ARTWORK,
    GRADIENT,
    SOLID_BLACK,
    ;

    /** Keeps the texts readable only in white, whatever the theme. */
    val isDark get() = this != DEFAULT

    companion object {
        fun of(saved: String): MiniPlayerBackground = entries.firstOrNull { it.name == saved } ?: DEFAULT
    }
}

/** From the button that matters most to the one that gives way first on a narrow screen. The names are saved. */
enum class MiniPlayerButton {
    PLAY,
    CLOSE,
    NEXT,
    PREVIOUS,
    LIKE,
    WINDOW,
    PLAYLIST,
    SUBSCRIBE,
}

val MusicMiniButtons =
    listOf(
        MiniPlayerButton.PREVIOUS,
        MiniPlayerButton.PLAY,
        MiniPlayerButton.NEXT,
        MiniPlayerButton.LIKE,
        MiniPlayerButton.PLAYLIST,
        MiniPlayerButton.SUBSCRIBE,
        MiniPlayerButton.CLOSE,
    )

val VideoMiniButtons =
    listOf(
        MiniPlayerButton.PREVIOUS,
        MiniPlayerButton.PLAY,
        MiniPlayerButton.NEXT,
        MiniPlayerButton.WINDOW,
        MiniPlayerButton.CLOSE,
    )

/** How one of the two mini players looks. Sizes are in dp. */
data class MiniPlayerLook(
    val heightDp: Int,
    val cornerDp: Int,
    val marginDp: Int,
    val background: MiniPlayerBackground,
    val opacityPercent: Int,
    val progress: MiniPlayerProgress,
    /** The visible ones, from the start to the end. */
    val buttons: List<MiniPlayerButton>,
)

val MiniPlayerHeights = 56..96
val MiniPlayerCorners = 0..40
val MiniPlayerMargins = 0..24
val MiniPlayerOpacities = 50..100

fun Settings.musicMiniLook(): MiniPlayerLook =
    MiniPlayerLook(
        heightDp = miniPlayerHeightDp.coerceIn(MiniPlayerHeights),
        cornerDp = miniPlayerCornerDp.cornerFor(miniPlayerHeightDp),
        marginDp = miniPlayerMarginDp.coerceIn(MiniPlayerMargins),
        background = MiniPlayerBackground.of(miniPlayerBackgroundStyle),
        opacityPercent = miniPlayerOpacityPercent.coerceIn(MiniPlayerOpacities),
        progress = miniPlayerProgress,
        buttons = musicMiniButtonOrder().filter { showsMusicMiniButton(it) },
    )

fun Settings.videoMiniLook(): MiniPlayerLook =
    MiniPlayerLook(
        heightDp = videoMiniHeightDp.coerceIn(MiniPlayerHeights),
        cornerDp = videoMiniCornerDp.cornerFor(videoMiniHeightDp),
        marginDp = videoMiniMarginDp.coerceIn(MiniPlayerMargins),
        background = MiniPlayerBackground.of(videoMiniBackgroundStyle),
        opacityPercent = videoMiniOpacityPercent.coerceIn(MiniPlayerOpacities),
        progress = videoMiniProgress,
        buttons = videoMiniButtonOrder().filter { showsVideoMiniButton(it) },
    )

private fun Int.cornerFor(heightDp: Int): Int = coerceIn(MiniPlayerCorners).coerceAtMost(heightDp.coerceIn(MiniPlayerHeights) / 2)

fun Settings.musicMiniButtonOrder(): List<MiniPlayerButton> = miniButtonOrder(miniPlayerButtonOrder, MusicMiniButtons)

fun Settings.videoMiniButtonOrder(): List<MiniPlayerButton> = miniButtonOrder(videoMiniButtonOrder, VideoMiniButtons)

fun Settings.showsMusicMiniButton(button: MiniPlayerButton): Boolean =
    when (button) {
        MiniPlayerButton.PLAY -> showExpressiveMiniPlayerPlayPauseButton
        MiniPlayerButton.CLOSE -> showMiniPlayerCloseButton
        MiniPlayerButton.NEXT -> showExpressiveMiniPlayerNextButton
        MiniPlayerButton.PREVIOUS -> showExpressiveMiniPlayerPreviousButton
        MiniPlayerButton.LIKE -> showExpressiveMiniPlayerLikeButton
        MiniPlayerButton.PLAYLIST -> showExpressiveMiniPlayerPlaylistButton
        MiniPlayerButton.SUBSCRIBE -> showExpressiveMiniPlayerSubscribeButton
        MiniPlayerButton.WINDOW -> false
    }

fun Settings.showMusicMiniButton(
    button: MiniPlayerButton,
    visible: Boolean,
) {
    when (button) {
        MiniPlayerButton.PLAY -> showExpressiveMiniPlayerPlayPauseButton = visible
        MiniPlayerButton.CLOSE -> showMiniPlayerCloseButton = visible
        MiniPlayerButton.NEXT -> showExpressiveMiniPlayerNextButton = visible
        MiniPlayerButton.PREVIOUS -> showExpressiveMiniPlayerPreviousButton = visible
        MiniPlayerButton.LIKE -> showExpressiveMiniPlayerLikeButton = visible
        MiniPlayerButton.PLAYLIST -> showExpressiveMiniPlayerPlaylistButton = visible
        MiniPlayerButton.SUBSCRIBE -> showExpressiveMiniPlayerSubscribeButton = visible
        MiniPlayerButton.WINDOW -> Unit
    }
}

fun Settings.showsVideoMiniButton(button: MiniPlayerButton): Boolean = button.name in videoMiniButtons.split(',')

fun Settings.showVideoMiniButton(
    button: MiniPlayerButton,
    visible: Boolean,
) {
    videoMiniButtons = VideoMiniButtons.filter { if (it == button) visible else showsVideoMiniButton(it) }.joinToString(",") { it.name }
}

/** The saved order without what is unknown or repeated; buttons it does not name take their usual places. */
internal fun miniButtonOrder(
    saved: String,
    usual: List<MiniPlayerButton>,
): List<MiniPlayerButton> {
    val named = saved.split(',').mapNotNull { name -> usual.firstOrNull { it.name == name } }.distinct()
    if (named.isEmpty()) return usual
    return usual.filterNot { it in named }.fold(named) { order, button ->
        val before = usual.take(usual.indexOf(button)).lastOrNull { it in order }
        order.toMutableList().apply { add(before?.let { indexOf(it) + 1 } ?: 0, button) }
    }
}

/** The buttons that leave [textDp] of [widthDp] to the title. The least important ones go first, a lone one always stays. */
fun miniButtonsThatFit(
    buttons: List<MiniPlayerButton>,
    widthDp: Float,
    buttonDp: Float = 48f,
    textDp: Float = 72f,
): List<MiniPlayerButton> {
    val room = ((widthDp - textDp) / buttonDp).toInt().coerceAtLeast(1)
    if (buttons.size <= room) return buttons
    val kept = buttons.sorted().take(room).toSet()
    return buttons.filter { it in kept }
}
