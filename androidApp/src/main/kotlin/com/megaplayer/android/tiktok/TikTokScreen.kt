package com.megaplayer.android.tiktok

import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import com.megaplayer.android.extensions.findActivity
import com.megaplayer.android.playback.LocalPlayerConnection
import com.megaplayer.android.utils.shareText
import com.megaplayer.android.video.InAppVideo
import com.megaplayer.android.video.VideoWindow
import com.megaplayer.android.youtube.AppSection
import com.megaplayer.android.youtube.SectionSwitch
import com.megaplayer.android.youtube.YouTubeSection
import com.megaplayer.shared.ui.icons.MegaPlayerIcons

/** The site of TikTok as a section of the app. */
@OptIn(UnstableApi::class)
@Composable
fun TikTokScreen(onSection: (AppSection) -> Unit) {
    val context = LocalContext.current
    val viewModel = viewModel { TikTokViewModel() }
    val browser = remember(viewModel, context) { viewModel.browser(context) }
    val music = LocalPlayerConnection.current
    val link = YouTubeSection.startTikTok

    LaunchedEffect(Unit) { music?.pausePlayback() }
    // The player for the phone's videos hands its video over a moment after a link closed it.
    LaunchedEffect(InAppVideo.visible) { InAppVideo.close(context) }
    LaunchedEffect(link) {
        if (link != null) {
            browser.open(link)
            YouTubeSection.startTikTok = null
        }
    }
    DisposableEffect(browser, context) {
        onDispose { browser.detach(context) }
    }
    // Also stops the sound when the phone is locked or a page of the app opens above.
    LifecycleResumeEffect(browser) {
        browser.resume()
        onPauseOrDispose { browser.pause() }
    }
    BackHandler { if (!browser.back()) onSection(AppSection.Music) }

    val fullscreen = browser.fullscreen
    // The app marks the space of the system bar as used, which holds only for pages with its own menu below.
    val bottom = WindowInsets.navigationBars.union(WindowInsets.ime).asPaddingValues()
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize().padding(bottom = bottom.calculateBottomPadding())) {
            TopBar(browser, onSection)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                WebPage(browser.view)
                if (browser.progress < 1f && !browser.failed) {
                    LinearProgressIndicator(progress = { browser.progress }, modifier = Modifier.fillMaxWidth().height(2.dp))
                }
                if (browser.failed) LoadError(browser::reload)
                browser.popup?.let { popup ->
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                        PopupBar(browser.popupHost, browser::closePopup)
                        WebPage(popup, Modifier.weight(1f))
                    }
                }
            }
        }
        if (fullscreen != null) {
            WebPage(fullscreen, Modifier.background(Color.Black))
            val activity = context.findActivity()
            DisposableEffect(activity) {
                val window = activity?.let(::VideoWindow)
                window?.hideBars()
                onDispose { window?.showBars() }
            }
        }
    }
}

@Composable
private fun WebPage(
    page: View,
    modifier: Modifier = Modifier,
) {
    key(page) {
        AndroidView(
            factory = {
                // It may still hang where it was shown before.
                (page.parent as? ViewGroup)?.removeView(page)
                page.apply { keepScreenOn = true }
            },
            modifier = modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun TopBar(
    browser: TikTokBrowser,
    onSection: (AppSection) -> Unit,
) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .height(60.dp)
                .padding(start = 12.dp, end = 4.dp),
    ) {
        SectionSwitch(AppSection.TikTok, onSection, Modifier.weight(1f).widthIn(max = 480.dp))
        Box {
            IconButton(onClick = { menu = true }) { Icon(MegaPlayerIcons.Rounded.MoreVert, "Меню TikTok", tint = Color.White) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("В начало ленты") },
                    onClick = {
                        menu = false
                        browser.openStart()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Обновить страницу") },
                    onClick = {
                        menu = false
                        browser.reload()
                    },
                )
                DropdownMenuItem(
                    text = { Text(if (browser.desktop) "Версия для телефона" else "Версия для компьютера") },
                    onClick = {
                        menu = false
                        browser.useDesktop(!browser.desktop)
                    },
                )
                DropdownMenuItem(
                    text = { Text(if (browser.filtered) "Не закрывать окна TikTok" else "Закрывать окна TikTok") },
                    onClick = {
                        menu = false
                        browser.useFilter(!browser.filtered)
                    },
                )
                DropdownMenuItem(
                    text = { Text("Отчёт о застревании") },
                    onClick = {
                        menu = false
                        browser.report { context.shareText(it) }
                    },
                )
            }
        }
    }
}

@Composable
private fun PopupBar(
    host: String,
    onClose: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        IconButton(onClick = onClose) { Icon(MegaPlayerIcons.Outlined.Close, "Закрыть окно") }
        // Someone types a password here, so the address has to be in sight.
        Text(host, maxLines = 1, overflow = TextOverflow.StartEllipsis, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun LoadError(onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("TikTok не открылся. Проверьте интернет.", color = Color.White, textAlign = TextAlign.Center)
            TextButton(onClick = onRetry) { Text("Повторить") }
        }
    }
}
