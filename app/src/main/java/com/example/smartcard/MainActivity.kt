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
import androidx.navigation.navOptions
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.NavigationUI
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.example.smartcard.ui.common.WorkflowContext
import com.example.smartcard.core.permissions.RoutePermissions
import com.example.smartcard.ui.workspace.WorkspaceUiState
import com.example.smartcard.ui.workspace.WorkspaceViewModel
import androidx.lifecycle.*
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/** Single Activity host. NavHostFragment owns destinations, Back and saved tab stacks. */
class MainActivity : AppCompatActivity() {
    internal lateinit var workspaceModel: WorkspaceViewModel
        private set
    private var displayedScope: com.example.smartcard.domain.model.ProjectScope? = null
    private lateinit var navigation: BottomNavigationView
    private lateinit var navController: NavController
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as ReleasePassApplication).container
        workspaceModel = ViewModelProvider(this, container.workspaceFactory)[WorkspaceViewModel::class.java]
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        navigation = findViewById(R.id.bottom_navigation)
        val navHost = supportFragmentManager.findFragmentById(R.id.fragment_container) as NavHostFragment
        navController = navHost.navController
        findViewById<View>(R.id.fragment_container).isVisible = false
        // The Activity owns insets; Fragment layouts do not apply them again.
        ViewCompat.setOnApplyWindowInsetsListener(navigation) { _, insets -> insets }
        val root = findViewById<View>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, keyboard.bottom))
            navigation.isVisible = workspaceModel.state.value.selected != null && navController.currentDestination?.id !in setOf(R.id.loginFragment, R.id.projectsFragment, R.id.connectionFragment, R.id.flowGuideFragment) && keyboard.bottom == 0
            findViewById<View>(R.id.brand_header).isVisible = keyboard.bottom == 0 &&
                resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE && navController.currentDestination?.id != R.id.flowGuideFragment
            findViewById<View>(R.id.screen_heading).isVisible = keyboard.bottom == 0
            insets
        }

        navigation.setupWithNavController(navController)
        navigation.setOnItemSelectedListener { item ->
            val route = when (item.itemId) {
                R.id.nav_home -> "home"; R.id.nav_more -> "more"; R.id.nav_requests -> "requests"; R.id.nav_card -> "card"; else -> "history"
            }
            if (liveDestinationAllowed(route)) NavigationUI.onNavDestinationSelected(item, navController) else false
        }
        navigation.setOnItemReselectedListener { item ->
            val graph = navController.graph.findNode(item.itemId) as? NavGraph
            graph?.let { navController.popBackStack(it.findStartDestination().id, false) }
        }
        findViewById<View>(R.id.project_selector).setOnClickListener { navigate("projects") }
        findViewById<View>(R.id.back_button).setOnClickListener { onSupportNavigateUp() }
        navController.addOnDestinationChangedListener { _, destination, _ ->
            val route = AppNavigation.routeFor(destination.id) ?: return@addOnDestinationChangedListener
            val screen = AppScreens.screens.getValue(route)
            findViewById<TextView>(R.id.page_title).setText(screen.title)
            findViewById<View>(R.id.page_subtitle).isVisible = false
            findViewById<View>(R.id.back_button).isVisible = destination.id !in AppNavigation.topLevelDestinations &&
                destination.id != R.id.loginFragment && (destination.id != R.id.projectsFragment || workspaceModel.state.value.selected != null)
            findViewById<View>(R.id.project_selector).isVisible = workspaceModel.state.value.session != null && destination.id !in setOf(R.id.loginFragment, R.id.connectionFragment, R.id.flowGuideFragment)
            findViewById<View>(R.id.project_freeze).isVisible = false
            ViewCompat.requestApplyInsets(root)
            // Also guard restored entries and callers using NavController directly.
            // Wait until the current destination dispatch has completed before redirecting.
            root.post {
                if (!isFinishing && !supportFragmentManager.isStateSaved) renderLive(workspaceModel.state.value)
            }
        }
        renderLive(workspaceModel.state.value)
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { workspaceModel.state.collect(::renderLive) } }
        ViewCompat.requestApplyInsets(root)
    }

    internal fun navigate(destination: String, arguments: Bundle? = null) {
        if (!liveDestinationAllowed(destination)) return
        if (destination in setOf("connection", "flow_guide")) {
            navController.navigate(AppNavigation.destinations.getValue(destination).action, arguments)
            return
        }
        if (isAccountFeature(destination)) {
            val entry = AppNavigation.destinations.getValue(destination)
            if (navController.currentDestination?.hierarchy?.none { it.id == entry.graph } == true) {
                val item = navigation.menu.findItem(entry.graph)
                if (workspaceModel.state.value.selected != null && item.isVisible && item.isEnabled) NavigationUI.onNavDestinationSelected(item, navController)
                else {
                    // Account features must not require or expose an inaccessible tab start page.
                    navController.navigate(entry.graph)
                    val graph = navController.graph.findNode(entry.graph) as NavGraph
                    navController.navigate(entry.action, arguments, navOptions { popUpTo(graph.findStartDestination().id) { inclusive = true } })
                    return
                }
            }
            if (navController.currentDestination?.hierarchy?.none { it.id == entry.graph } == true) navController.navigate(entry.graph)
            navController.navigate(entry.action, arguments)
            return
        }
        val currentRoute = navController.currentDestination?.id?.let(AppNavigation::routeFor)
        val args = arguments ?: if (destination in WorkflowContext.requestRoutes && currentRoute in WorkflowContext.requestRoutes)
            navController.currentBackStackEntry?.arguments?.let { Bundle(it) } else null
        val entry = AppNavigation.destinations.getValue(destination)
        if (entry.graph in AppNavigation.tabGraphs &&
            navController.currentDestination?.hierarchy?.none { it.id == entry.graph } == true
        ) {
            // Enter through NavigationUI so shortcuts share exactly the same saved
            // tab stacks as bottom-navigation taps, including the tab's start page.
            NavigationUI.onNavDestinationSelected(navigation.menu.findItem(entry.graph), navController)
            if (navController.currentDestination?.hierarchy?.none { it.id == entry.graph } == true) {
                // A restored stack can leave NavigationUI on the previous graph. Resolve scoped actions only after entering their owner.
                navController.navigate(entry.graph)
            }
        }
        if (navController.currentDestination?.id != entry.id || args != null) {
            navController.navigate(entry.action, args)
        }
    }

    internal fun openHome() {
        if (workspaceModel.state.value.selected == null) return
        AppNavigation.tabGraphs.forEach { navController.clearBackStack(it) }
        navController.navigate(R.id.action_enter_workspace)
    }

    internal fun showSavedRelease(id: String) {
        if (!liveDestinationAllowed("request_detail")) return
        navController.navigate(R.id.action_open_request_detail, Bundle().apply { putString("request_id", id) }, navOptions {
            popUpTo(R.id.requestFormFragment) { inclusive = true }
        })
    }

    internal fun showQuotaGrant(cardId: String, grantId: String, admin: Boolean, replaceForm: Boolean) {
        if (!liveDestinationAllowed("quota_claim")) return
        val args = Bundle().apply { putString("card_id", cardId); putString("grant_id", grantId); putBoolean("quota_admin", admin) }
        if (replaceForm) {
            val entry = AppNavigation.destinations.getValue("quota_claim")
            navController.navigate(entry.graph, null, navOptions { popUpTo(R.id.adminGrantFragment) { inclusive = true } })
            navController.navigate(entry.action, args, navOptions { popUpTo(R.id.cardFragment) { inclusive = true } })
        } else navigate("quota_claim", args)
    }

    internal fun showDeploymentJob(id: String, replaceForm: Boolean) {
        if (!liveDestinationAllowed("deployment_detail")) return
        if (replaceForm) navController.popBackStack(R.id.prepareFragment, true)
        navigate("deployment_detail", Bundle().apply { putString("deployment_id", id) })
    }
    internal fun showRollbackRequest(id: String, replaceForm: Boolean) {
        if (!liveDestinationAllowed("request_detail")) return
        if (replaceForm) navController.popBackStack(R.id.rollbackFragment, true)
        navigate("request_detail", Bundle().apply { putString("request_id", id) })
    }
    override fun onSupportNavigateUp(): Boolean {
        if ((navController.currentDestination?.id == R.id.loginFragment ||
            navController.currentDestination?.id == R.id.projectsFragment && workspaceModel.state.value.selected == null)) return false
        return navController.navigateUp() || super.onSupportNavigateUp()
    }

    private fun isAccountFeature(route: String) = route in setOf("connection", "flow_guide", "backend_tools") || route in com.example.smartcard.ui.quota.LiveQuotaController.routes || route in com.example.smartcard.ui.account.LiveAccountController.accountRoutes
    private fun liveDestinationAllowed(route: String): Boolean {
        val state = workspaceModel.state.value
        if (state.session == null) return route in setOf("login", "connection", "flow_guide")
        if (!RoutePermissions.allows(route, state.session.account, state.selected?.id)) {
            Snackbar.make(findViewById(R.id.main), R.string.live_forbidden, Snackbar.LENGTH_LONG).show(); return false
        }
        if (route !in liveRoutes) {
            Snackbar.make(findViewById(R.id.main), R.string.live_feature_pending, Snackbar.LENGTH_LONG).show(); return false
        }
        return route == "projects" || isAccountFeature(route) || state.selected != null
    }

    private fun clearWorkspaceStack() {
        AppNavigation.tabGraphs.forEach { navController.clearBackStack(it) }
    }

    private fun renderLive(state: WorkspaceUiState) {
        val route = navController.currentDestination?.id?.let(AppNavigation::routeFor)
        if (state.session == null) {
            displayedScope = null
            if (route in setOf("connection", "flow_guide")) {
                if (navController.previousBackStackEntry?.destination?.id != R.id.loginFragment) {
                    clearWorkspaceStack(); navController.navigate(R.id.action_require_login)
                    navController.navigate(AppNavigation.destinations.getValue(route!!).action)
                }
            } else if (route != "login" || navController.previousBackStackEntry != null) {
                clearWorkspaceStack(); navController.navigate(R.id.action_require_login)
            }
        } else if (state.selected == null) {
            val accountFeatureAllowed = route != null && isAccountFeature(route) &&
                RoutePermissions.allows(route, state.session.account, null)
            if (!accountFeatureAllowed && route != "projects") {
                clearWorkspaceStack()
                // Enter the owning graph before resolving its project destination.
                navController.navigate(R.id.action_require_project)
                navController.navigate(R.id.action_open_projects, null, navOptions {
                    popUpTo(R.id.homeFragment) { inclusive = true }
                })
            }
        } else {
            if (displayedScope != state.scope) { clearWorkspaceStack(); displayedScope = state.scope }
            if (route == null || route !in liveRoutes || !RoutePermissions.allows(route, state.session.account, state.selected.id)) navController.navigate(R.id.action_enter_workspace)
        }
        findViewById<TextView>(R.id.project_selector).text = state.selected?.name ?: getString(R.string.change_project)
        navigation.menu.findItem(R.id.nav_requests).isEnabled = state.selected != null
        navigation.menu.findItem(R.id.nav_history).isEnabled = state.selected != null
        navigation.menu.findItem(R.id.nav_card).apply {
            isVisible = state.session?.account?.let { account -> state.selected?.let { account.hasRole(it.id, com.example.smartcard.domain.model.ProjectRole.APPROVER) } } == true
            isEnabled = isVisible
        }
        findViewById<View>(R.id.fragment_container).isVisible = true
        ViewCompat.requestApplyInsets(findViewById(R.id.main))
    }

    override fun onStop() {
        if (!isChangingConfigurations) (application as ReleasePassApplication).container.bridge.invalidateAuthentication()
        super.onStop()
    }

    private companion object {
        val liveRoutes = setOf("home", "projects", "more", "connection", "flow_guide", "backend_tools") + com.example.smartcard.ui.releases.LiveReleaseController.routes + com.example.smartcard.ui.approvals.LiveApprovalController.routes + com.example.smartcard.ui.quota.LiveQuotaController.routes + com.example.smartcard.ui.deployments.LiveDeploymentController.routes + com.example.smartcard.ui.account.LiveAccountController.routes
    }
}
