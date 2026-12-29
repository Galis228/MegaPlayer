package com.megaplayer.android.youtube

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import com.megaplayer.android.video.VideoSeekState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w400dp-h800dp-xhdpi")
class YouTubeShortSeekBarTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()
    private val seek = VideoSeekState(0L).apply { duration = 10_000L }
    private val sought = mutableListOf<Long>()
    private lateinit var pager: PagerState

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(
                object : ExternalResource() {
                    override fun before() {
                        val app = RuntimeEnvironment.getApplication()
                        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
                    }
                },
            ).around(compose)

    @Before
    fun showFeed() {
        compose.setContent {
            pager = rememberPagerState { 3 }
            VerticalPager(pager, Modifier.fillMaxSize()) { page ->
                Box(Modifier.fillMaxSize()) {
                    if (page == 0) ShortSeekBar(seek, { sought += it }, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
    }

    @Test
    fun aTapAndASwipeAlongTheBarSeek() {
        val bar = compose.onNodeWithContentDescription("Перемотка")
        bar.performTouchInput { click(Offset(width / 2f, height / 2f)) }
        compose.waitForIdle()
        assertEquals(listOf(5_000L), sought)
        bar.performTouchInput { swipeRight(startX = width * 0.1f, endX = width * 0.8f) }
        compose.waitForIdle()
        assertEquals(2, sought.size)
        assertEquals(8_000.0, sought[1].toDouble(), 20.0)
        assertNull(seek.scrub)
        assertEquals(0, pager.currentPage)
    }

    @Test
    fun aSwipeUpFromTheBarTurnsThePage() {
        compose.onNodeWithContentDescription("Перемотка").performTouchInput {
            down(center)
            repeat(20) {
                advanceEventTime(8)
                moveBy(Offset(0f, -50f))
            }
            up()
        }
        compose.waitForIdle()
        assertEquals(1, pager.currentPage)
        assertEquals(emptyList<Long>(), sought)
    }
}
