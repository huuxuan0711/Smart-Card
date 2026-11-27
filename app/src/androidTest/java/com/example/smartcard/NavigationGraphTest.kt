package com.example.smartcard

import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.checkbox.MaterialCheckBox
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
                assertEquals(39, leaves(controller(activity).graph).size)
            }
            val layouts = R.layout::class.java.fields.filter { it.name.startsWith("fragment_") }
            assertEquals(39, layouts.size)
            for (layout in layouts) {
                val route = layout.name.removePrefix("fragment_")
                val title = R.string::class.java.getField("title_$route").getInt(null)
                scenario.step {
                    it.comparisonReviewed = true
                    it.navigate(route)
                }
                scenario.step { activity ->
                    assertEquals(activity.getString(title), activity.findViewById<TextView>(R.id.page_title).text)
                    assertTrue(host(activity).childFragmentManager.primaryNavigationFragment is ReleasePassFragment)
                }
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
            click(scenario, R.id.request_one)
            click(scenario, R.id.detail_sign)
            assertDestination(scenario, R.id.comparisonFragment)
            click(scenario, R.id.comparison_continue)
            assertDestination(scenario, R.id.comparisonFragment)
            scenario.step { it.findViewById<MaterialCheckBox>(R.id.comparison_ack).isChecked = true }
            click(scenario, R.id.comparison_continue)
            scenario.recreate()
            assertDestination(scenario, R.id.signFragment)
            scenario.step { it.onBackPressedDispatcher.onBackPressed() }
            assertDestination(scenario, R.id.comparisonFragment)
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
            click(scenario, R.id.request_one)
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
            click(scenario, R.id.home_request)
            assertDestination(scenario, R.id.requestDetailFragment)
            scenario.step {
                assertEquals(R.id.nav_requests, it.findViewById<BottomNavigationView>(R.id.bottom_navigation).selectedItemId)
            }
            selectTab(scenario, R.id.nav_requests)
            assertDestination(scenario, R.id.requestsFragment)
            selectTab(scenario, R.id.nav_home)
            assertDestination(scenario, R.id.homeFragment)
            click(scenario, R.id.home_deploy)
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

    private fun ActivityScenario<MainActivity>.step(block: (MainActivity) -> Unit) {
        onActivity {
            block(it)
            host(it).childFragmentManager.executePendingTransactions()
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    private fun click(scenario: ActivityScenario<MainActivity>, id: Int) {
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
