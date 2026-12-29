/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.megaplayer.shared.ui.screens

import androidx.compose.runtime.Composable
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.about
import com.megaplayer.shared.generated.resources.about_origin
import com.megaplayer.shared.generated.resources.brand_github
import com.megaplayer.shared.generated.resources.credits_license_name
import com.megaplayer.shared.generated.resources.updates_changelog_preview
import com.megaplayer.shared.ui.components.PlayerMenuAction
import com.megaplayer.shared.ui.components.PlayerMenuPrimaryActions
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.icons.MegaPlayerIconsBrand
import org.jetbrains.compose.resources.stringResource as sharedStringResource

private const val REPOSITORY_URL = "https://github.com/Galis228/MegaPlayer"

@Composable
fun rememberAboutScreenText(): AboutScreenText =
    AboutScreenText(
        title = sharedStringResource(Res.string.about),
        whatsNew = sharedStringResource(Res.string.updates_changelog_preview),
        github = sharedStringResource(Res.string.brand_github),
        license = sharedStringResource(Res.string.credits_license_name),
        origin = sharedStringResource(Res.string.about_origin),
    )

enum class AboutLinkKind {
    WHATS_NEW,
    REPOSITORY,
    LICENSE,
}

data class AboutLink(
    val kind: AboutLinkKind,
    val url: String,
)

/** A debug build has no release of its own, so it opens the list of releases. */
internal fun aboutLinks(
    version: String,
    isDebug: Boolean,
): List<AboutLink> =
    listOf(
        AboutLink(AboutLinkKind.WHATS_NEW, if (isDebug) "$REPOSITORY_URL/releases" else "$REPOSITORY_URL/releases/tag/v$version"),
        AboutLink(AboutLinkKind.REPOSITORY, REPOSITORY_URL),
        AboutLink(AboutLinkKind.LICENSE, "$REPOSITORY_URL/blob/main/LICENSE"),
    )

data class AboutScreenText(
    val title: String,
    val whatsNew: String,
    val github: String,
    val license: String,
    val origin: String,
) {
    fun linkLabel(kind: AboutLinkKind): String =
        when (kind) {
            AboutLinkKind.WHATS_NEW -> whatsNew
            AboutLinkKind.REPOSITORY -> github
            AboutLinkKind.LICENSE -> license
        }
}

@Composable
internal fun AboutLinks(
    links: List<AboutLink>,
    text: AboutScreenText,
    onOpenLink: (AboutLink) -> Unit,
) {
    PlayerMenuPrimaryActions(
        actions =
            links.map { link ->
                PlayerMenuAction(
                    icon =
                        when (link.kind) {
                            AboutLinkKind.WHATS_NEW -> MegaPlayerIcons.Outlined.NewReleases
                            AboutLinkKind.REPOSITORY -> MegaPlayerIconsBrand.Github
                            AboutLinkKind.LICENSE -> MegaPlayerIcons.Outlined.Info
                        },
                    title = text.linkLabel(link.kind),
                    onClick = { onOpenLink(link) },
                )
            },
    )
}
