package com.just4apps.delete

import android.os.Build
import android.view.View
import android.widget.CheckBox
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.doubleClick
import androidx.test.espresso.action.ViewActions.swipeLeft
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isChecked
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withContentDescription
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.viewpager2.widget.ViewPager2
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ViewerActivityTest {
    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(*mediaPermissions())
    @get:Rule(order = 1)
    val device = TestDevice()
    private lateinit var scenario: ActivityScenario<ViewerActivity>

    @After
    fun close() {
        if (::scenario.isInitialized) {
            scenario.close()
        }
    }

    @Test
    fun ticking_advancesAndUntickingStays() {
        device.addImages(3)
        open("0.png", "1 / 3")

        tick()
        waitForFile("1.png", "2 / 3")
        assertFalse(isTicked())

        onView(withId(R.id.btnPrevious)).perform(click())
        waitForFile("0.png", "1 / 3")
        assertTrue(isTicked())

        tick()
        assertFalse(isTicked())
        assertEquals("0.png", shownText(R.id.nameText))
        assertFalse(isEnabled(R.id.btnDelete))
    }

    @Test
    fun lastFile_staysAfterTicking() {
        device.addImages(2)
        open("0.png", "1 / 2")
        onView(withId(R.id.pager)).perform(swipeLeft())
        waitForFile("1.png", "2 / 2")

        tick()

        assertTrue(isTicked())
        assertEquals("1.png", shownText(R.id.nameText))
        assertFalse(isEnabled(R.id.btnNext))
    }

    @Test
    fun deleting_continuesFromTheSameFile() {
        device.addImages(6)
        open("0.png", "1 / 6")
        tick()
        waitForFile("1.png", "2 / 6")
        tick()
        waitForFile("2.png", "3 / 6")
        onView(withId(R.id.btnNext)).perform(click())
        waitForFile("3.png", "4 / 6")

        openReview("2 ticked")
        delete(count = 2, moveToTrash = false)

        waitForFile("3.png", "2 / 4")
        assertEquals(setOf("2.png", "3.png", "4.png", "5.png"), device.remainingNames())
        assertFalse(isEnabled(R.id.btnDelete))
        // the pages match the new list
        onView(withId(R.id.btnPrevious)).perform(click())
        waitForFile("2.png", "1 / 4")
        onView(withId(R.id.btnNext)).perform(click())
        onView(withId(R.id.btnNext)).perform(click())
        waitForFile("4.png", "3 / 4")
    }

    @Test
    fun deletingTheShownFile_continuesWithTheNextOne() {
        device.addImages(4)
        open("0.png", "1 / 4")
        onView(withId(R.id.btnNext)).perform(click())
        waitForFile("1.png", "2 / 4")
        tick()
        waitForFile("2.png", "3 / 4")
        onView(withId(R.id.btnPrevious)).perform(click())
        waitForFile("1.png", "2 / 4")

        openReview("1 ticked")
        delete(count = 1, moveToTrash = false)

        waitForFile("2.png", "2 / 3")
    }

    @Test
    fun deletingEverything_showsThatNothingIsLeft() {
        device.addImages(1)
        open("0.png", "1 / 1")
        tick()
        openReview("1 ticked")
        delete(count = 1, moveToTrash = false)

        waitUntil("the empty message is shown") {
            scenario.read { it.findViewById<View>(R.id.emptyText).visibility == View.VISIBLE }
        }
    }

    @Test
    fun decliningTheConfirmation_staysOnTheReviewScreen() {
        device.addImages(2)
        open("0.png", "1 / 2")
        tick()
        waitForFile("1.png", "2 / 2")
        openReview("1 ticked")

        onView(withId(R.id.btnReviewDelete)).perform(click())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            answerSystemDialog("Deny")
        } else {
            inDialog("No").perform(click())
        }

        waitUntil("the review screen is shown again") { reviewCount()?.startsWith("1 ticked") == true }
        assertTrue(isEnabled(R.id.btnReviewDelete))
        assertEquals(setOf("0.png", "1.png"), device.remainingNames())
    }

    @Test
    fun untickingInReview_deletesOnlyTheOthersAndStays() {
        device.addImages(4)
        open("0.png", "1 / 4")
        tickFirst(3)
        openReview("3 ticked")

        tapTile("1.png")
        waitForReview("2 ticked")
        assertEquals(listOf(true, false, true), tileTicks())
        // ticked again, and back
        tapTile("1.png")
        waitForReview("3 ticked")
        tapTile("1.png")
        waitForReview("2 ticked")
        delete(count = 2, moveToTrash = false)

        waitForReview("0 ticked")
        assertEquals(listOf(false), tileTicks())
        assertFalse(isEnabled(R.id.btnReviewDelete))
        assertEquals(setOf("1.png", "3.png"), device.remainingNames())

        pressBack()
        inDialog("You unticked 1 file here. Do you want to keep it unticked?").check(matches(isDisplayed()))
        inDialog("Yes").perform(click())
        waitForFile("3.png", "2 / 2")
        assertFalse(isEnabled(R.id.btnDelete))
    }

    @Test
    fun leavingReview_canRestoreTheTicks() {
        device.addImages(3)
        open("0.png", "1 / 3")
        tickFirst(2)
        openReview("2 ticked")
        tapTile("0.png")
        waitForReview("1 ticked")

        // what a rotation does
        scenario.recreate()
        waitForReview("1 ticked")
        assertEquals(listOf(false, true), tileTicks())

        pressBack()
        inDialog("No").perform(click())
        waitUntil("both files are ticked again") { shownText(R.id.tickedText)?.startsWith("2 ticked") == true }

        // nothing changed, so there is nothing to ask
        openReview("2 ticked")
        pressBack()
        waitUntil("the review screen is closed") { !isReviewing() }
    }

    @Test
    fun trash_isTheDefaultAndKeepsTheFile() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        val images = device.addImages(2)
        open("0.png", "1 / 2")
        tick()
        waitForFile("1.png", "2 / 2")
        openReview("1 ticked")
        onView(withId(R.id.trashBox)).check(matches(isChecked()))
        delete(count = 1, moveToTrash = true)

        waitForFile("1.png", "1 / 1")
        assertTrue(device.isInTrash(images[0]))
    }

    @Test
    fun exitingWithTicks_asksFirst() {
        device.addImages(2)
        open("0.png", "1 / 2")
        tick()
        waitForFile("1.png", "2 / 2")

        pressBack()
        inDialog("No").perform(click())
        assertEquals("1.png", shownText(R.id.nameText))
        assertTrue(isEnabled(R.id.btnDelete))

        pressBack()
        inDialog("Yes").perform(click())
        waitUntil("the viewer is closed") { scenario.state == Lifecycle.State.DESTROYED }
    }

    @Test
    fun recreating_keepsThePositionAndTicks() {
        device.addImages(4)
        open("0.png", "1 / 4")
        tick()
        waitForFile("1.png", "2 / 4")
        onView(withId(R.id.btnNext)).perform(click())
        waitForFile("2.png", "3 / 4")

        // what a rotation does
        scenario.recreate()

        waitForFile("2.png", "3 / 4")
        assertEquals(2, scenario.read { it.findViewById<ViewPager2>(R.id.pager).currentItem })
        assertTrue(isEnabled(R.id.btnDelete))
    }

    @Test
    fun zooming_keepsTheFileWhileDragging() {
        device.addImages(2)
        open("0.png", "1 / 2")
        waitUntil("the image is loaded") { shownImage()?.drawable != null }

        onView(withId(R.id.pager)).perform(doubleClick())
        waitUntil("the image is zoomed") { (shownImage()?.zoom ?: 1f) > 1f }
        onView(withId(R.id.pager)).perform(swipeLeft())
        assertEquals("0.png", shownText(R.id.nameText))

        onView(withId(R.id.pager)).perform(doubleClick())
        waitUntil("the image is fitted") { shownImage()?.zoom == 1f }
        onView(withId(R.id.pager)).perform(swipeLeft())
        waitForFile("1.png", "2 / 2")
    }

    @Test
    fun video_playsMutedAndStopsWhenLeaving() {
        device.addVideo()
        device.addImages(1)
        open("video.mp4", "1 / 2")

        waitUntil("the video plays") { scenario.read { currentPlayer(it)?.isPlaying == true } }
        assertEquals(0f, scenario.read { currentPlayer(it)!!.volume })
        scenario.onActivity { page(it)!!.muteButton.performClick() }
        assertEquals(1f, scenario.read { currentPlayer(it)!!.volume })

        val player = scenario.read { currentPlayer(it)!! }
        onView(withId(R.id.btnNext)).perform(click())
        waitForFile("0.png", "2 / 2")
        waitUntil("the video stops") { scenario.read { !player.isPlaying && player.mediaItemCount == 0 } }

        onView(withId(R.id.btnPrevious)).perform(click())
        waitUntil("the video plays again") { scenario.read { currentPlayer(it)?.isPlaying == true } }
        assertEquals("every video starts muted", 0f, scenario.read { currentPlayer(it)!!.volume })
    }

    private fun open(name: String, position: String) {
        scenario = ActivityScenario.launch(
            ViewerActivity.intent(device.context, device.folder, SortOrder.OLDEST_FIRST)
        )
        waitForFile(name, position)
    }

    private fun waitForFile(name: String, position: String) {
        waitUntil("$name is shown at $position") {
            shownText(R.id.nameText) == name && shownText(R.id.positionText) == position &&
                scenario.read { page(it)?.file?.name } == name
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    private fun tick() = onView(withId(R.id.tickBox)).perform(click())

    private fun isTicked() = scenario.read { it.findViewById<CheckBox>(R.id.tickBox).isChecked }

    private fun isEnabled(id: Int) = scenario.read { it.findViewById<View>(id).isEnabled }

    private fun inDialog(text: String) = onView(withText(text)).inRoot(isDialog())

    private fun tickFirst(count: Int) = repeat(count) {
        tick()
        waitUntil("the next file is shown") { shownText(R.id.nameText) == "${it + 1}.png" }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    private fun openReview(count: String) {
        onView(withId(R.id.btnDelete)).perform(click())
        waitForReview(count)
    }

    private fun waitForReview(count: String) {
        waitUntil("the review screen shows $count") { isReviewing() && reviewCount()?.startsWith(count) == true }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    private fun isReviewing() = scenario.read { it.findViewById<View>(R.id.reviewPanel).visibility == View.VISIBLE }

    private fun reviewCount() = shownText(R.id.reviewCountText)

    private fun tapTile(name: String) = onView(withContentDescription(name)).perform(click())

    private fun tileTicks(): List<Boolean> = scenario.read { activity ->
        val list = activity.findViewById<RecyclerView>(R.id.reviewList)
        (0 until list.adapter!!.itemCount).map {
            val tile = list.findViewHolderForAdapterPosition(it)!!.itemView
            tile.findViewById<View>(R.id.tileTick).visibility == View.VISIBLE
        }
    }

    /** Presses Delete on the review screen and confirms, in the system's dialog since Android 11. */
    private fun delete(count: Int, moveToTrash: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!moveToTrash) {
                onView(withId(R.id.trashBox)).perform(click())
            }
            onView(withId(R.id.btnReviewDelete)).perform(click())
            answerSystemDialog("Allow")
        } else {
            onView(withId(R.id.btnReviewDelete)).perform(click())
            val files = if (count == 1) "file" else "files"
            inDialog("Are you sure you want to delete $count $files?").check(matches(isDisplayed()))
            inDialog("Yes").perform(click())
        }
    }

    private fun page(activity: ViewerActivity): MediaPagerAdapter.Page? {
        val pager = activity.findViewById<ViewPager2>(R.id.pager)
        val list = pager.getChildAt(0) as RecyclerView
        return list.findViewHolderForAdapterPosition(pager.currentItem) as? MediaPagerAdapter.Page
    }

    private fun currentPlayer(activity: ViewerActivity) =
        page(activity)?.itemView?.findViewById<PlayerView>(R.id.video)?.player

    private fun shownImage(): ZoomImageView? = scenario.read { page(it)?.itemView?.findViewById(R.id.image) }
}

/** The text of a view on the visible screen, or null if it isn't there. */
fun shownText(id: Int): String? {
    var text: String? = null
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        text = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
            .firstNotNullOfOrNull { it.findViewById<TextView>(id) }?.text?.toString()
    }
    return text
}
