package com.goalarchive.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.screens.*
import com.goalarchive.app.ui.theme.GoalArchiveTheme
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* App remains fully usable even if denied */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            val vm: MainViewModel = viewModel()
            val settings by vm.settings.collectAsState()
            var showSplash by remember { mutableStateOf(true) }

            GoalArchiveTheme(
                themeMode = settings?.themeMode ?: "ROYAL_DARK",
                fontScaleMultiplier = settings?.fontScale ?: 1.0f
            ) {
                if (showSplash) {
                    SplashScreen(onFinished = { showSplash = false })
                } else {
                    MainAppShell(vm)
                }
            }
        }
    }
}

@Composable
fun SadhanaHubScreen(vm: MainViewModel) {
    var selectedTab by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("जप व अनुष्ठान") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("ग्रंथ व पाठ") })
        }
        if (selectedTab == 0) {
            RitualsScreen(vm)
        } else {
            ScriptureScreen(vm)
        }
    }
}

@Composable
fun MainAppShell(vm: MainViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "today"

    LaunchedEffect(Unit) {
        vm.uiMessage.collectLatest { msg -> snackbarHostState.showSnackbar(msg) }
    }

    val navItems = listOf(
        Triple("today", "आज", Icons.Default.Today),
        Triple("rules", "नियम", Icons.Default.Checklist),
        Triple("goals", "लक्ष्य", Icons.Default.Flag),
        Triple("sadhana", "साधना", Icons.Default.AutoAwesome),
        Triple("more", "और", Icons.Default.Menu)
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                navItems.forEach { (route, label, icon) ->
                    NavigationBarItem(
                        selected = currentRoute == route,
                        onClick = {
                            navController.navigate(route) {
                                popUpTo("today") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "today",
            modifier = Modifier.padding(padding)
        ) {
            composable("today") {
                TodayScreen(
                    vm = vm,
                    onOpenRules = { navController.navigate("rules") },
                    onOpenGoals = { navController.navigate("goals") },
                    onOpenRituals = { navController.navigate("sadhana") },
                    onOpenTimeLog = { navController.navigate("time") }
                )
            }
            composable("rules") { RulesScreen(vm) }
            composable("goals") { GoalsScreen(vm) }
            composable("sadhana") { SadhanaHubScreen(vm) }
            composable("rituals") { RitualsScreen(vm) }
            composable("time") { TimeLogScreen(vm) }
            composable("more") {
                MoreHubScreen(
                    vm = vm,
                    onOpenRules = { navController.navigate("time") },
                    onOpenScriptures = { navController.navigate("scriptures") },
                    onOpenReports = { navController.navigate("reports") },
                    onOpenReview = { navController.navigate("review") },
                    onOpenSettings = { navController.navigate("settings") }
                )
            }
            composable("scriptures") { ScriptureScreen(vm) }
            composable("reports") {
                CalendarReportScreen(
                    vm = vm,
                    onSelectDateAndOpenToday = { navController.navigate("today") }
                )
            }
            composable("review") { DailyReviewScreen(vm) }
            composable("settings") { SettingsScreen(vm) }
        }
    }
}
