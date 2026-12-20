package id.lolos.cpns.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import id.lolos.cpns.ui.components.LoadingBlock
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
 * Rute didefinisikan type-safe lewat [Dest].
 */
@Composable
fun AppRoot(vm: AppShellViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val start by vm.startDestination.collectAsStateWithLifecycle()

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val initial = start
        if (initial == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingBlock("Menyiapkan aplikasi…")
            }
        } else {
            val startDestination = remember { initial }
            NavHost(navController = navController, startDestination = startDestination) {
                appGraph(navController)
            }
        }
    }
}

private fun NavGraphBuilder.appGraph(navController: NavHostController) {
    composable<Dest.Onboarding> {
        OnboardingScreen(
            onDone = {
                navController.navigate(Dest.Home) {
                    popUpTo<Dest.Onboarding> { inclusive = true }
                }
            },
        )
    }

    composable<Dest.Home> {
        TabScaffold(Dest.Home, navController) {
            HomeScreen(
                onNavigate = { dest -> navController.openFromHome(dest) },
            )
        }
    }

    composable<Dest.Review> {
        TabScaffold(Dest.Review, navController) {
            ReviewScreen(
                onOpenSession = { id -> navController.navigate(Dest.Practice(id)) },
                onDiscuss = { questionId -> navController.navigate(Dest.discussReview(questionId)) },
            )
        }
    }

    composable<Dest.Stats> {
        TabScaffold(Dest.Stats, navController) {
            StatsScreen(
                onOpenResult = { id -> navController.navigate(Dest.Result(id)) },
            )
        }
    }

    composable<Dest.Settings> {
        TabScaffold(Dest.Settings, navController) {
            SettingsScreen()
        }
    }

    composable<Dest.SimulasiSetup> {
        SimulasiSetupScreen(
            onBack = { navController.popBackStack() },
            onStarted = { id ->
                navController.navigate(Dest.Exam(id)) {
                    popUpTo<Dest.SimulasiSetup> { inclusive = true }
                }
            },
        )
    }

    composable<Dest.PracticeSetup> {
        PracticeSetupScreen(
            onBack = { navController.popBackStack() },
            onStarted = { id ->
                navController.navigate(Dest.Practice(id)) {
                    popUpTo<Dest.PracticeSetup> { inclusive = true }
                }
            },
        )
    }

    composable<Dest.SkbSetup> {
        SkbSetupScreen(
            onBack = { navController.popBackStack() },
            onStarted = { id ->
                navController.navigate(Dest.Exam(id)) {
                    popUpTo<Dest.SkbSetup> { inclusive = true }
                }
            },
        )
    }

    composable<Dest.Exam> {
        ExamScreen(
            onExit = { navController.popBackStack() },
            onFinished = { id ->
                navController.navigate(Dest.Result(id)) {
                    popUpTo<Dest.Exam> { inclusive = true }
                }
            },
        )
    }

    composable<Dest.Practice> { entry ->
        val args = entry.toRoute<Dest.Practice>()
        PracticeScreen(
            onExit = { navController.popBackStack() },
            onFinished = { id ->
                navController.navigate(Dest.Result(id)) {
                    popUpTo<Dest.Practice> { inclusive = true }
                }
            },
            onDiscuss = { questionId ->
                navController.navigate(Dest.Discuss(args.sessionId, questionId))
            },
        )
    }

    composable<Dest.Result> { entry ->
        val args = entry.toRoute<Dest.Result>()
        ResultScreen(
            onBack = { navController.popBackStack() },
            onHome = {
                navController.navigate(Dest.Home) {
                    popUpTo<Dest.Home> { inclusive = false }
                    launchSingleTop = true
                }
            },
            onDiscuss = { questionId ->
                navController.navigate(Dest.Discuss(args.sessionId, questionId))
            },
        )
    }

    composable<Dest.Discuss> {
        DiscussScreen(onBack = { navController.popBackStack() })
    }
}

/** Bungkus layar tab dengan Scaffold + NavigationBar bawah. */
@Composable
private fun TabScaffold(
    tab: Dest,
    navController: NavHostController,
    vm: TabViewModel = hiltViewModel(),
    content: @Composable () -> Unit,
) {
    val reviewCount by vm.reviewCount.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AppBottomBar(
                currentTab = tab,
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
    currentTab: Dest,
    reviewCount: Int,
    onSelect: (Dest) -> Unit,
) {
    Column {
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
        NavigationBarItem(
            selected = currentTab == Dest.Home,
            onClick = { onSelect(Dest.Home) },
            icon = { Icon(Icons.Rounded.Home, contentDescription = "Beranda") },
            label = { Text("Beranda") },
            colors = navItemColors(),
        )
        NavigationBarItem(
            selected = currentTab == Dest.Review,
            onClick = { onSelect(Dest.Review) },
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
            selected = currentTab == Dest.Stats,
            onClick = { onSelect(Dest.Stats) },
            icon = { Icon(Icons.Rounded.BarChart, contentDescription = "Statistik") },
            label = { Text("Statistik") },
            colors = navItemColors(),
        )
        NavigationBarItem(
            selected = currentTab == Dest.Settings,
            onClick = { onSelect(Dest.Settings) },
            icon = { Icon(Icons.Rounded.Settings, contentDescription = "Pengaturan") },
            label = { Text("Pengaturan") },
            colors = navItemColors(),
        )
        }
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
private fun NavHostController.navigateTab(dest: Dest) {
    navigate(dest) {
        popUpTo<Dest.Home> { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Navigasi dari Beranda: rute tab memakai navigasi tab, rute alur memakai push biasa. */
private fun NavHostController.openFromHome(dest: Dest) {
    if (dest in Dest.tabs) navigateTab(dest) else navigate(dest)
}
