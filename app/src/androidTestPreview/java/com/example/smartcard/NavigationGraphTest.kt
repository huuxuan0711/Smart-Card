package com.example.smartcard

import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.recyclerview.widget.ConcatAdapter
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.checkbox.MaterialCheckBox
import com.example.smartcard.ui.common.PreviewListAdapter
import com.example.smartcard.ui.common.PreviewListItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the real NavHost, XML actions, independent tab stacks and saved Fragment state. */
@RunWith(AndroidJUnit4::class)
class NavigationGraphTest {
    @Test
    fun allXmlDestinationsOpenAndBottomTabsMatchTheirGraphs() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.step { activity ->
                assertEquals(41, leaves(controller(activity).graph).size)
            }
            val layouts = R.layout::class.java.fields.filter { it.name.startsWith("fragment_") }
            assertEquals(41, layouts.size)
            for (layout in layouts) {
                val route = layout.name.removePrefix("fragment_")
                val title = R.string::class.java.getField("title_$route").getInt(null)
                scenario.step {
                    it.comparisonReviewed = true
                    it.navigate(route)
                }
                scenario.step { activity ->
                    assertEquals(activity.getString(title), activity.findViewById<TextView>(R.id.page_title).text)
                    assertEquals((controller(activity).currentDestination as androidx.navigation.fragment.FragmentNavigator.Destination).className,
                        host(activity).childFragmentManager.primaryNavigationFragment!!::class.java.name)
                }
                LayoutCapture.capture(scenario, route)
                // The login screen exposes only Back and Enter workspace; finish
                // that flow before testing another screen through the tab menu.
                if (route == "login") click(scenario, R.id.login_submit)
            }
            scenario.step { it.openHome() }
            for ((tab, destination) in listOf(
                R.id.nav_requests to R.id.requestsFragment,
                R.id.nav_card to R.id.cardFragment,
                R.id.nav_history to R.id.historyFragment,
                R.id.nav_more to R.id.moreFragment,
                R.id.nav_home to R.id.homeFragment
            )) {
                selectTab(scenario, tab)
                assertDestination(scenario, destination)
            }
        }
    }

    @Test
    fun reviewAcknowledgementAndBackStackSurviveRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            click(scenario, R.id.home_review)
            RecyclerViewTestSupport.clickItem(scenario, "request_one")
            click(scenario, R.id.detail_sign)
            assertDestination(scenario, R.id.comparisonFragment)
            click(scenario, R.id.comparison_continue)
            assertDestination(scenario, R.id.comparisonFragment)
            RecyclerViewTestSupport.reveal(scenario, R.id.comparison_ack)
            scenario.step { it.findViewById<MaterialCheckBox>(R.id.comparison_ack).isChecked = true }
            click(scenario, R.id.comparison_continue)
            scenario.recreate()
            assertDestination(scenario, R.id.signFragment)
            scenario.step { it.onBackPressedDispatcher.onBackPressed() }
            assertDestination(scenario, R.id.comparisonFragment)
            RecyclerViewTestSupport.reveal(scenario, R.id.comparison_ack)
            scenario.step { assertTrue(it.findViewById<MaterialCheckBox>(R.id.comparison_ack).isChecked) }
        }
    }

    @Test
    fun pinIsNotRestoredWithTheNavigationBackStack() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            selectTab(scenario, R.id.nav_card)
            click(scenario, R.id.card_pin)
            scenario.step {
                it.findViewById<EditText>(R.id.pin_old).setText("123456")
                it.findViewById<EditText>(R.id.pin_new).setText("234567")
            }
            scenario.recreate()
            assertDestination(scenario, R.id.changePinFragment)
            scenario.step {
                assertTrue(it.findViewById<EditText>(R.id.pin_old).text.isEmpty())
                assertTrue(it.findViewById<EditText>(R.id.pin_new).text.isEmpty())
            }
            click(scenario, R.id.back_button)
            assertDestination(scenario, R.id.cardFragment)
        }
    }

    @Test
    fun tabsRestoreIndependentFlowsAndReselectReturnsToTabStart() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            selectTab(scenario, R.id.nav_requests)
            RecyclerViewTestSupport.clickItem(scenario, "request_one")
            click(scenario, R.id.detail_sign)
            selectTab(scenario, R.id.nav_card)
            click(scenario, R.id.card_pin)
            scenario.step { it.findViewById<EditText>(R.id.pin_old).setText("123456") }
            selectTab(scenario, R.id.nav_requests)
            assertDestination(scenario, R.id.comparisonFragment)
            scenario.step { it.onBackPressedDispatcher.onBackPressed() }
            assertDestination(scenario, R.id.requestDetailFragment)
            selectTab(scenario, R.id.nav_card)
            assertDestination(scenario, R.id.changePinFragment)
            scenario.step { assertTrue(it.findViewById<EditText>(R.id.pin_old).text.isEmpty()) }
            selectTab(scenario, R.id.nav_requests)
            assertDestination(scenario, R.id.requestDetailFragment)
            selectTab(scenario, R.id.nav_requests)
            assertDestination(scenario, R.id.requestsFragment)
        }
    }

    @Test
    fun shortcutsSelectTheirTabAndReselectOpensItsStartPage() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            RecyclerViewTestSupport.clickItem(scenario, "home_request")
            assertDestination(scenario, R.id.requestDetailFragment)
            scenario.step {
                assertEquals(R.id.nav_requests, it.findViewById<BottomNavigationView>(R.id.bottom_navigation).selectedItemId)
            }
            selectTab(scenario, R.id.nav_requests)
            assertDestination(scenario, R.id.requestsFragment)
            selectTab(scenario, R.id.nav_home)
            assertDestination(scenario, R.id.homeFragment)
            RecyclerViewTestSupport.clickItem(scenario, "home_deploy")
            assertDestination(scenario, R.id.deploymentDetailFragment)
            scenario.step {
                assertEquals(R.id.nav_more, it.findViewById<BottomNavigationView>(R.id.bottom_navigation).selectedItemId)
            }
            selectTab(scenario, R.id.nav_more)
            assertDestination(scenario, R.id.moreFragment)
        }
    }

    @Test
    fun enteringWorkspaceClearsLoginAndOldTabStacks() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            selectTab(scenario, R.id.nav_card)
            click(scenario, R.id.card_pin)
            selectTab(scenario, R.id.nav_more)
            click(scenario, R.id.more_login)
            assertDestination(scenario, R.id.loginFragment)
            scenario.step { assertFalse(it.findViewById<View>(R.id.bottom_navigation).isShown) }
            click(scenario, R.id.login_submit)
            assertDestination(scenario, R.id.homeFragment)
            scenario.step { assertNull(controller(it).previousBackStackEntry) }
            selectTab(scenario, R.id.nav_card)
            assertDestination(scenario, R.id.cardFragment)
        }
    }

    @Test
    fun requestFiltersUpdateAdapterDataAndSurviveReturningToTab() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            selectTab(scenario, R.id.nav_requests)
            RecyclerViewTestSupport.await(scenario) { rows(it).currentList.map { row -> row.key } == listOf("request_one", "request_two") }
            click(scenario, R.id.filter_all)
            RecyclerViewTestSupport.await(scenario) { rows(it).itemCount == 4 }
            click(scenario, R.id.filter_mine)
            RecyclerViewTestSupport.await(scenario) { rows(it).currentList.singleOrNull()?.key == "request_draft" }
            selectTab(scenario, R.id.nav_card)
            selectTab(scenario, R.id.nav_requests)
            RecyclerViewTestSupport.await(scenario) { rows(it).currentList.singleOrNull()?.key == "request_draft" }
            RecyclerViewTestSupport.clickItem(scenario, "request_draft")
            assertDestination(scenario, R.id.requestFormFragment)
        }
    }

    @Test
    fun longListsRecycleViewsAndRebindingClearsOldRowState() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            selectTab(scenario, R.id.nav_requests)
            var adapter: PreviewListAdapter? = null
            lateinit var data: List<PreviewListItem>
            scenario.step {
                adapter = rows(it)
                val sample = checkNotNull(adapter).currentList.first()
                data = List(200) { index -> sample.copy(key = "stress_$index") }
                checkNotNull(adapter).submitList(data)
            }
            RecyclerViewTestSupport.await(scenario) { rows(it).itemCount == 200 }
            scenario.step {
                val recycler = checkNotNull(RecyclerViewTestSupport.recycler(it))
                assertTrue("Rows must be recycled instead of all 200 being inflated", recycler.childCount in 1..24)
                recycler.scrollToPosition(200) // One header before the 200 data rows.
            }
            RecyclerViewTestSupport.await(scenario) {
                RecyclerViewTestSupport.recycler(it)?.findViewHolderForAdapterPosition(200)?.itemView?.tag == "stress_199"
            }
            scenario.step {
                data = data.dropLast(1) + data.last().copy(
                    title = R.string.request_draft_title, status = 0, detail = 0, meta = 0, route = "request_form"
                )
                checkNotNull(adapter).submitList(data)
            }
            RecyclerViewTestSupport.await(scenario) {
                val row = RecyclerViewTestSupport.recycler(it)?.findViewHolderForAdapterPosition(200)?.itemView
                row?.findViewById<TextView>(R.id.list_item_title)?.text == it.getString(R.string.request_draft_title) &&
                    row.findViewById<View>(R.id.list_item_status).visibility == View.GONE &&
                    row.findViewById<View>(R.id.list_item_detail).visibility == View.GONE &&
                    row.findViewById<View>(R.id.list_item_meta).visibility == View.GONE
            }
            RecyclerViewTestSupport.clickItem(scenario, "stress_199")
            assertDestination(scenario, R.id.requestFormFragment)
        }
    }

    private fun rows(activity: MainActivity): PreviewListAdapter =
        (checkNotNull(RecyclerViewTestSupport.recycler(activity)).adapter as ConcatAdapter)
            .adapters.filterIsInstance<PreviewListAdapter>().single()

    private fun ActivityScenario<MainActivity>.step(block: (MainActivity) -> Unit) {
        onActivity {
            block(it)
            host(it).childFragmentManager.executePendingTransactions()
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    private fun click(scenario: ActivityScenario<MainActivity>, id: Int) {
        RecyclerViewTestSupport.reveal(scenario, id)
        scenario.step { activity ->
            checkNotNull(activity.findViewById<View>(id)) {
                "Missing ${activity.resources.getResourceEntryName(id)} at ${controller(activity).currentDestination}"
            }.performClick()
        }
    }

    private fun selectTab(scenario: ActivityScenario<MainActivity>, id: Int) {
        scenario.step { it.findViewById<BottomNavigationView>(R.id.bottom_navigation).selectedItemId = id }
    }

    private fun assertDestination(scenario: ActivityScenario<MainActivity>, id: Int) {
        scenario.step { assertEquals(id, controller(it).currentDestination?.id) }
    }

    private fun host(activity: MainActivity): NavHostFragment =
        activity.supportFragmentManager.findFragmentById(R.id.fragment_container) as NavHostFragment

    private fun controller(activity: MainActivity): NavController = host(activity).navController

    private fun leaves(graph: NavGraph): List<NavDestination> = graph.flatMap {
        if (it is NavGraph) leaves(it) else listOf(it)
    }
}
