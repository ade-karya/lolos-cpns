package id.lolos.cpns.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.lolos.cpns.di.AppGraph
import id.lolos.cpns.ui.screens.DiscussScreen
import id.lolos.cpns.ui.screens.ExamScreen
import id.lolos.cpns.ui.screens.HomeScreen
import id.lolos.cpns.ui.screens.OnboardingScreen
import id.lolos.cpns.ui.screens.PracticeScreen
import id.lolos.cpns.ui.screens.PracticeSetupScreen
import id.lolos.cpns.ui.screens.ResultScreen
import id.lolos.cpns.ui.screens.ReviewScreen
import id.lolos.cpns.ui.screens.SettingsScreen
import id.lolos.cpns.ui.screens.SimulasiSetupScreen
import id.lolos.cpns.ui.screens.SkbSetupScreen
import id.lolos.cpns.ui.screens.StatsScreen

/**
 * Akar navigasi aplikasi:
 * - Tab (Beranda, Review, Statistik, Pengaturan) dibungkus Scaffold + NavigationBar.
 * - Layar alur (setup, ujian, latihan, hasil, diskusi, onboarding) full-screen.
 */
@Composable
fun AppRoot() {
    val context = LocalContext.current
    val graph = remember { AppGraph.get(context) }
    val navController = rememberNavController()
    val startDestination = remember {
        if (graph.settings.current().onboarded) Routes.HOME else Routes.ONBOARDING
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        NavHost(navController = navController, startDestination = startDestination) {
            appGraph(graph, navController)
        }
    }
}

private fun NavGraphBuilder.appGraph(graph: AppGraph, navController: NavHostController) {
    composable(Routes.ONBOARDING) {
        OnboardingScreen(
            graph = graph,
            onDone = {
                navController.navigate(Routes.HOME) {
                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                }
            },
        )
    }

    composable(Routes.HOME) {
        TabScaffold(Routes.HOME, graph, navController) {
            HomeScreen(
                graph = graph,
                onNavigate = { route -> navController.openFromHome(route) },
            )
        }
    }

    composable(Routes.REVIEW) {
        TabScaffold(Routes.REVIEW, graph, navController) {
            ReviewScreen(
                graph = graph,
                onOpenSession = { id -> navController.navigate(Routes.practice(id)) },
                onDiscuss = { questionId -> navController.navigate(Routes.discussReview(questionId)) },
            )
        }
    }

    composable(Routes.STATS) {
        TabScaffold(Routes.STATS, graph, navController) {
            StatsScreen(
                graph = graph,
                onOpenResult = { id -> navController.navigate(Routes.result(id)) },
            )
        }
    }

    composable(Routes.SETTINGS) {
        TabScaffold(Routes.SETTINGS, graph, navController) {
            SettingsScreen(graph = graph)
        }
    }

    composable(Routes.SETUP_SIMULASI) {
        SimulasiSetupScreen(
            graph = graph,
            onBack = { navController.popBackStack() },
            onStarted = { id ->
                navController.navigate(Routes.exam(id)) {
                    popUpTo(Routes.SETUP_SIMULASI) { inclusive = true }
                }
            },
        )
    }

    composable(Routes.SETUP_LATIHAN) {
        PracticeSetupScreen(
            graph = graph,
            onBack = { navController.popBackStack() },
            onStarted = { id ->
                navController.navigate(Routes.practice(id)) {
                    popUpTo(Routes.SETUP_LATIHAN) { inclusive = true }
                }
            },
        )
    }

    composable(Routes.SETUP_SKB) {
        SkbSetupScreen(
            graph = graph,
            onBack = { navController.popBackStack() },
            onStarted = { id ->
                navController.navigate(Routes.exam(id)) {
                    popUpTo(Routes.SETUP_SKB) { inclusive = true }
                }
            },
        )
    }

    composable(
        route = Routes.EXAM,
        arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
    ) { entry ->
        val sessionId = entry.arguments?.getString("sessionId").orEmpty()
        ExamScreen(
            graph = graph,
            sessionId = sessionId,
            onExit = { navController.popBackStack() },
            onFinished = { id ->
                navController.navigate(Routes.result(id)) {
                    popUpTo(Routes.EXAM) { inclusive = true }
                }
            },
        )
    }

    composable(
        route = Routes.PRACTICE,
        arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
    ) { entry ->
        val sessionId = entry.arguments?.getString("sessionId").orEmpty()
        PracticeScreen(
            graph = graph,
            sessionId = sessionId,
            onExit = { navController.popBackStack() },
            onFinished = { id ->
                navController.navigate(Routes.result(id)) {
                    popUpTo(Routes.PRACTICE) { inclusive = true }
                }
            },
            onDiscuss = { questionId -> navController.navigate(Routes.discuss(sessionId, questionId)) },
        )
    }

    composable(
        route = Routes.RESULT,
        arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
    ) { entry ->
        val sessionId = entry.arguments?.getString("sessionId").orEmpty()
        ResultScreen(
            graph = graph,
            sessionId = sessionId,
            onBack = { navController.popBackStack() },
            onHome = {
                navController.navigate(Routes.HOME) {
                    popUpTo(Routes.HOME) { inclusive = false }
                    launchSingleTop = true
                }
            },
            onDiscuss = { questionId -> navController.navigate(Routes.discuss(sessionId, questionId)) },
        )
    }

    composable(
        route = Routes.DISCUSS,
        arguments = listOf(
            navArgument("sessionId") { type = NavType.StringType },
            navArgument("questionId") { type = NavType.StringType },
        ),
    ) { entry ->
        val sessionId = entry.arguments?.getString("sessionId").orEmpty()
        val questionId = entry.arguments?.getString("questionId").orEmpty()
        DiscussScreen(
            graph = graph,
            sessionId = sessionId,
            questionId = questionId,
            onBack = { navController.popBackStack() },
        )
    }
}

/** Bungkus layar tab dengan Scaffold + NavigationBar bawah. */
@Composable
private fun TabScaffold(
    route: String,
    graph: AppGraph,
    navController: NavHostController,
    content: @Composable () -> Unit,
) {
    val reviewCount by graph.repo.reviewCount.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AppBottomBar(
                currentRoute = route,
                reviewCount = reviewCount,
                onSelect = { target -> navController.navigateTab(target) },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            content()
        }
    }
}

@Composable
private fun AppBottomBar(
    currentRoute: String,
    reviewCount: Int,
    onSelect: (String) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        NavigationBarItem(
            selected = currentRoute == Routes.HOME,
            onClick = { onSelect(Routes.HOME) },
            icon = { Icon(Icons.Rounded.Home, contentDescription = "Beranda") },
            label = { Text("Beranda") },
            colors = navItemColors(),
        )
        NavigationBarItem(
            selected = currentRoute == Routes.REVIEW,
            onClick = { onSelect(Routes.REVIEW) },
            icon = {
                BadgedBox(
                    badge = {
                        if (reviewCount > 0) {
                            Badge { Text(if (reviewCount > 99) "99+" else "$reviewCount") }
                        }
                    },
                ) {
                    Icon(Icons.Rounded.RateReview, contentDescription = "Review")
                }
            },
            label = { Text("Review") },
            colors = navItemColors(),
        )
        NavigationBarItem(
            selected = currentRoute == Routes.STATS,
            onClick = { onSelect(Routes.STATS) },
            icon = { Icon(Icons.Rounded.BarChart, contentDescription = "Statistik") },
            label = { Text("Statistik") },
            colors = navItemColors(),
        )
        NavigationBarItem(
            selected = currentRoute == Routes.SETTINGS,
            onClick = { onSelect(Routes.SETTINGS) },
            icon = { Icon(Icons.Rounded.Settings, contentDescription = "Pengaturan") },
            label = { Text("Pengaturan") },
            colors = navItemColors(),
        )
    }
}

@Composable
private fun navItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedTextColor = MaterialTheme.colorScheme.primary,
    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** Pindah tab ala navigasi bawah: simpan state tab sebelumnya & hindari tumpukan ganda. */
private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Navigasi dari Beranda: rute tab memakai navigasi tab, rute alur memakai push biasa. */
private fun NavHostController.openFromHome(route: String) {
    if (route in Routes.tabRoutes) {
        navigateTab(route)
    } else {
        navigate(route)
    }
}
