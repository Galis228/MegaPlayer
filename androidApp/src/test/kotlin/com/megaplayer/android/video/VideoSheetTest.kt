package com.megaplayer.android.video

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.megaplayer.android.youtube.YouTubeActions
import com.megaplayer.android.youtube.YouTubeVideo
import com.megaplayer.android.youtube.toMediaItem
import com.megaplayer.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h800dp-xhdpi")
class VideoSheetTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    /** The bare application declares no activities. */
    private val activityIsKnown =
        object : ExternalResource() {
            override fun before() {
                val app = RuntimeEnvironment.getApplication()
                shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
            }
        }

    /** Around the content, which still reads the settings while it goes away. */
    private val ownSettings =
        object : ExternalResource() {
            override fun before() = Settings.replaceSharedForTest(Settings(MapSettings()))

            override fun after() = Settings.replaceSharedForTest(null)
        }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(activityIsKnown).around(ownSettings).around(compose)

    @Before
    fun showBar() {
        VideoPlayerHolder.get(compose.activity).setMediaItem(YouTubeVideo("a", "Video a", channel = "Channel").toMediaItem())
        InAppVideo.hosted = true
        InAppVideo.show()
        compose.setContent { VideoSheet(YouTubeActions({}, { _, _ -> }, {}, {}), collapsedBottom = { 0.dp }) }
        compose.waitForIdle()
    }

    @After
    fun release() {
        InAppVideo.hide()
        VideoPlayerHolder.release(compose.activity)
    }

    /** Holds the bar and moves it by [steps], each a move of the finger, then rests before letting go. */
    private fun pull(vararg steps: Pair<Int, Float>) {
        compose.onNodeWithText("Video a").performTouchInput {
            down(center)
            steps.forEach { (times, step) ->
                repeat(times) {
                    advanceEventTime(16)
                    moveBy(Offset(0f, step))
                }
            }
            advanceEventTime(300)
            up()
        }
        compose.waitForIdle()
    }

    @Test
    fun aSlowPullFromTheBarOpensTheVideo() {
        pull(40 to -20f)
        assertTrue(InAppVideo.expanded)
    }

    @Test
    fun aShortPullPutsTheBarBack() {
        pull(12 to -20f)
        assertFalse(InAppVideo.expanded)
        compose.onNodeWithText("Video a").assertIsDisplayed()
        // It is really back: the next pull starts from the bar.
        pull(40 to -20f)
        assertTrue(InAppVideo.expanded)
    }

    @Test
    fun aPullThatFirstGoesDownOpensTheVideoToo() {
        pull(3 to 10f, 45 to -20f)
        assertTrue(InAppVideo.expanded)
    }

    @Test
    fun withTheSwipeUpOffTheBarStays() {
        Settings.shared.videoMiniSwipeExpand = false
        compose.waitForIdle()
        pull(40 to -20f)
        assertFalse(InAppVideo.expanded)
        compose.onNodeWithText("Video a").assertIsDisplayed()
    }

    @Test
    fun withTheSwipeDownOffTheBarIsNotClosed() {
        Settings.shared.videoMiniSwipeClose = false
        compose.waitForIdle()
        pull(20 to 20f)
        compose.onNodeWithText("Video a").assertIsDisplayed()
        pull(40 to -20f)
        assertTrue(InAppVideo.expanded)
    }

    private fun barTop(): Float {
        val bar = compose.onNodeWithText("Video a").getUnclippedBoundsInRoot()
        return bar.top.value
    }

    /** Pulls the bar a little way up and has the system take the gesture away. */
    private fun breakOff(meanwhile: () -> Unit = {}) {
        val atRest = barTop()
        compose.onNodeWithText("Video a").performTouchInput {
            down(center)
            repeat(8) {
                advanceEventTime(16)
                moveBy(Offset(0f, -20f))
            }
        }
        meanwhile()
        compose.waitForIdle()
        // Halfway the title stands both in the bar and on the page.
        compose.onRoot().performTouchInput { cancel() }
        compose.waitForIdle()
        assertFalse(InAppVideo.expanded)
        assertEquals(atRest, barTop(), 0.5f)
    }

    @Test
    fun aPullTheSystemTakesAwayPutsTheBarBack() = breakOff()

    @Test
    fun aGestureTurnedOffHalfwayPutsTheBarBackToo() =
        breakOff {
            Settings.shared.videoMiniSwipeExpand = false
            Settings.shared.videoMiniSwipeClose = false
        }
}
