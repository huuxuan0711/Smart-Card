package com.example.smartcard

import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.NavigationUI
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.bottomnavigation.BottomNavigationView

/** Single Activity host. NavHostFragment owns destinations, Back and saved tab stacks. */
class MainActivity : AppCompatActivity() {
    private lateinit var navigation: BottomNavigationView
    private lateinit var navController: NavController
    internal var comparisonReviewed = false
    internal var requestFilter = R.id.filter_pending

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        comparisonReviewed = savedInstanceState?.getBoolean(KEY_COMPARISON) ?: false
        requestFilter = savedInstanceState?.getInt(KEY_FILTER) ?: R.id.filter_pending
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        navigation = findViewById(R.id.bottom_navigation)
        val navHost = supportFragmentManager.findFragmentById(R.id.fragment_container) as NavHostFragment
        navController = navHost.navController
        // The Activity owns insets; Fragment layouts do not apply them again.
        ViewCompat.setOnApplyWindowInsetsListener(navigation) { _, insets -> insets }
        val root = findViewById<View>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, keyboard.bottom))
            navigation.isVisible = navController.currentDestination?.id != R.id.loginFragment && keyboard.bottom == 0
            findViewById<View>(R.id.brand_header).isVisible = keyboard.bottom == 0 &&
                resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
            findViewById<View>(R.id.screen_heading).isVisible = keyboard.bottom == 0
            insets
        }

        navigation.setupWithNavController(navController)
        navigation.setOnItemReselectedListener { item ->
            val graph = navController.graph.findNode(item.itemId) as? NavGraph
            graph?.let { navController.popBackStack(it.findStartDestination().id, false) }
        }
        findViewById<View>(R.id.project_selector).setOnClickListener { navigate("projects") }
        findViewById<View>(R.id.back_button).setOnClickListener { onSupportNavigateUp() }
        navController.addOnDestinationChangedListener { _, destination, _ ->
            val route = AppNavigation.routeFor(destination.id) ?: return@addOnDestinationChangedListener
            val screen = DesignPreview.screens.getValue(route)
            findViewById<TextView>(R.id.page_title).setText(screen.title)
            findViewById<TextView>(R.id.page_subtitle).apply {
                text = screen.subtitle?.let(::getString)
                isVisible = screen.subtitle != null
            }
            findViewById<View>(R.id.back_button).isVisible = destination.id !in AppNavigation.topLevelDestinations
            findViewById<View>(R.id.project_selector).isVisible = destination.id != R.id.loginFragment
            ViewCompat.requestApplyInsets(root)
        }
        ViewCompat.requestApplyInsets(root)
    }

    internal fun navigate(destination: String) {
        val target = if (destination == "sign" && !comparisonReviewed) "comparison" else destination
        val entry = AppNavigation.destinations.getValue(target)
        if (entry.graph in AppNavigation.tabGraphs &&
            navController.currentDestination?.hierarchy?.none { it.id == entry.graph } == true
        ) {
            // Enter through NavigationUI so shortcuts share exactly the same saved
            // tab stacks as bottom-navigation taps, including the tab's start page.
            NavigationUI.onNavDestinationSelected(navigation.menu.findItem(entry.graph), navController)
        }
        if (navController.currentDestination?.id != entry.id) {
            navController.navigate(entry.action)
        }
    }

    internal fun openHome() {
        comparisonReviewed = false
        requestFilter = R.id.filter_pending
        AppNavigation.tabGraphs.forEach { navController.clearBackStack(it) }
        navController.navigate(R.id.action_enter_workspace)
    }

    override fun onSupportNavigateUp(): Boolean =
        navController.navigateUp() || super.onSupportNavigateUp()

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(KEY_COMPARISON, comparisonReviewed)
        outState.putInt(KEY_FILTER, requestFilter)
        super.onSaveInstanceState(outState)
    }

    private companion object {
        const val KEY_COMPARISON = "design_comparison_reviewed"
        const val KEY_FILTER = "design_request_filter"
    }
}
