package com.just4apps.delete

import android.widget.Button
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.RootMatchers.isPlatformPopup
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartActivityTest {
    @get:Rule(order = 0)
    val permissions: GrantPermissionRule = GrantPermissionRule.grant(*mediaPermissions())
    @get:Rule(order = 1)
    val device = TestDevice()

    @Test
    fun choosingAFolderAndOrder_opensOnlyItsFiles() {
        device.addImages(3)
        ActivityScenario.launch(StartActivity::class.java).use { scenario ->
            waitUntil("the folders are loaded") { scenario.read { it.findViewById<Button>(R.id.btnStart).isEnabled } }
            // the test folder may be below the visible part of the list
            scenario.onActivity { activity ->
                val list = activity.findViewById<RecyclerView>(R.id.folderList)
                val folders = foldersOf(activity.queryMediaFiles()!!).map { it.path }
                list.scrollToPosition(folders.indexOf(device.folder) + 1)
            }
            onView(withText("Pictures/MassDeleteTest")).perform(click())
            onView(withId(R.id.orderSpinner)).perform(click())
            onView(withText(R.string.sort_name_z_to_a)).inRoot(isPlatformPopup()).perform(click())
            onView(withId(R.id.btnStart)).perform(click())

            waitUntil("the first file is shown") { shownText(R.id.positionText) == "1 / 3" }
            assertEquals("2.png", shownText(R.id.nameText))
        }
    }
}
