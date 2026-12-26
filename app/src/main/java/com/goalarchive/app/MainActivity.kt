package com.goalarchive.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.goalarchive.app.domain.BrandIdentity
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.screens.*
import com.goalarchive.app.ui.theme.GoalArchiveTheme
import com.goalarchive.app.ui.theme.LocalGoalArchiveTokens
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var activeVm: MainViewModel? = null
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
            activeVm = vm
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

    override fun onResume() {
        super.onResume()
        activeVm?.refreshDateIfDayRolledOver()
    }
}

@Composable
fun SadhanaAndGoalsHubScreen(
    vm: MainViewModel,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { onSelectTab(0) }, text = { Text("जप व अनुष्ठान") })
            Tab(selected = selectedTab == 1, onClick = { onSelectTab(1) }, text = { Text("लक्ष्य") })
            Tab(selected = selectedTab == 2, onClick = { onSelectTab(2) }, text = { Text("ग्रंथ व पाठ") })
        }
        when (selectedTab) {
            0 -> RitualsScreen(vm)
            1 -> GoalsScreen(vm)
            else -> ScriptureScreen(vm)
        }
    }
}

@Composable
fun MainAppShell(vm: MainViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val tokens = LocalGoalArchiveTokens.current
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "today"

    var showGlobalSearch by remember { mutableStateOf(false) }
    var sadhanaTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        vm.uiMessage.collectLatest { msg -> snackbarHostState.showSnackbar(msg) }
    }

    fun navigateTo(route: String) {
        scope.launch { drawerState.close() }
        navController.navigate(route) {
            popUpTo("today") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Clean 5-Tab Bottom Navigation
    val bottomItems = listOf(
        Triple("today", "आज", Icons.Default.Today),
        Triple("pending", "काम", Icons.Default.Checklist),
        Triple("routine", "रूटीन", Icons.Default.Timer),
        Triple("sadhana", "साधना", Icons.Default.AutoAwesome),
        Triple("analytics", "विश्लेषण", Icons.Default.Assessment)
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(288.dp),
                drawerContainerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 16.dp)
                ) {
                    // Royal Branded Drawer Header
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Image(
                            painter = painterResource(
                                id = if (tokens.isRoyalDark) R.drawable.goal_archive_logo_dark else R.drawable.goal_archive_logo_light
                            ),
                            contentDescription = BrandIdentity.APP_NAME,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                        )
                        Text(
                            text = BrandIdentity.APP_NAME,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = tokens.accentGold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = BrandIdentity.APP_SUBTITLE,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${BrandIdentity.CREATED_FOR} • ${BrandIdentity.FOUNDER_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    // Clean 5-Item Drawer (Zero Clutter)
                    NavigationDrawerItem(
                        label = { Text("रात्रि डायरी (दैनिक समीक्षा)") },
                        selected = currentRoute == "review",
                        onClick = { navigateTo("review") },
                        icon = { Icon(Icons.Default.NightlightRound, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("24-घंटे समय इतिहास") },
                        selected = currentRoute == "time",
                        onClick = { navigateTo("time") },
                        icon = { Icon(Icons.Default.Schedule, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("ग्लोबल सर्च (खोजें)") },
                        selected = false,
                        onClick = { scope.launch { drawerState.close() }; showGlobalSearch = true },
                        icon = { Icon(Icons.Default.Search, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("बैकअप, अपडेट व सेटिंग्स") },
                        selected = currentRoute == "settings",
                        onClick = { navigateTo("settings") },
                        icon = { Icon(Icons.Default.Settings, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    NavigationDrawerItem(
                        label = { Text(if (tokens.isRoyalDark) "Royal Light थीम लगाएं" else "Royal Dark थीम लगाएं") },
                        selected = false,
                        onClick = { vm.toggleThemeQuick() },
                        icon = { Icon(if (tokens.isRoyalDark) Icons.Default.LightMode else Icons.Default.DarkMode, null, tint = tokens.accentGold) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    bottomItems.forEach { (route, label, icon) ->
                        NavigationBarItem(
                            selected = currentRoute == route,
                            onClick = { navigateTo(route) },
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
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        onOpenSearch = { showGlobalSearch = true },
                        onOpenPending = { navigateTo("pending") },
                        onOpenRoutine = { navigateTo("routine") },
                        onOpenSadhana = { navigateTo("sadhana") },
                        onOpenAnalytics = { navigateTo("analytics") }
                    )
                }
                composable("pending") { PendingWorkScreen(vm) }
                composable("routine") { DailyRoutineScreen(vm) }
                composable("sadhana") { SadhanaAndGoalsHubScreen(vm, selectedTab = sadhanaTab, onSelectTab = { sadhanaTab = it }) }
                composable("analytics") { AnalyticsDashboardScreen(vm) }
                composable("time") { TimeLogScreen(vm) }
                composable("review") { DailyReviewScreen(vm) }
                composable("settings") { SettingsScreen(vm) }
            }
        }
    }

    if (showGlobalSearch) {
        GlobalSearchDialog(
            vm = vm,
            onDismiss = { showGlobalSearch = false },
            onNavigate = { route ->
                showGlobalSearch = false
                when (route) {
                    "sadhana_jap" -> { sadhanaTab = 0; navigateTo("sadhana") }
                    "sadhana_goals" -> { sadhanaTab = 1; navigateTo("sadhana") }
                    "sadhana_scripture" -> { sadhanaTab = 2; navigateTo("sadhana") }
                    else -> navigateTo(route)
                }
            }
        )
    }
}

@Composable
fun GlobalSearchDialog(
    vm: MainViewModel,
    onDismiss: () -> Unit,
    onNavigate: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val routines by vm.activeRoutines.collectAsState()
    val goals by vm.activeGoals.collectAsState()
    val tasks by vm.activeTasks.collectAsState()
    val rituals by vm.rituals.collectAsState()
    val scriptures by vm.scriptures.collectAsState()

    val q = query.trim()
    val matchedRoutines = remember(q, routines) { if (q.isEmpty()) emptyList() else routines.filter { it.title.contains(q, true) } }
    val matchedGoals = remember(q, goals) { if (q.isEmpty()) emptyList() else goals.filter { it.title.contains(q, true) } }
    val matchedTasks = remember(q, tasks) { if (q.isEmpty()) emptyList() else tasks.filter { it.title.contains(q, true) } }
    val matchedRituals = remember(q, rituals) { if (q.isEmpty()) emptyList() else rituals.filter { it.name.contains(q, true) } }
    val matchedScriptures = remember(q, scriptures) { if (q.isEmpty()) emptyList() else scriptures.filter { it.title.contains(q, true) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ग्लोबल सर्च") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("रूटीन, लक्ष्य, कार्य, जप या ग्रंथ खोजें...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (q.isNotEmpty()) {
                    Column(
                        modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        matchedRoutines.forEach { rt ->
                            TextButton(onClick = { onNavigate("routine") }) { Text("रूटीन: ${rt.title}") }
                        }
                        matchedGoals.forEach { g ->
                            TextButton(onClick = { onNavigate("sadhana_goals") }) { Text("लक्ष्य: ${g.title}") }
                        }
                        matchedTasks.forEach { t ->
                            TextButton(onClick = { onNavigate("pending") }) { Text("कार्य: ${t.title}") }
                        }
                        matchedRituals.forEach { r ->
                            TextButton(onClick = { onNavigate("sadhana_jap") }) { Text("जप: ${r.name}") }
                        }
                        matchedScriptures.forEach { s ->
                            TextButton(onClick = { onNavigate("sadhana_scripture") }) { Text("ग्रंथ: ${s.title}") }
                        }
                        if (matchedRoutines.isEmpty() && matchedGoals.isEmpty() && matchedTasks.isEmpty() && matchedRituals.isEmpty() && matchedScriptures.isEmpty()) {
                            Text("कोई परिणाम नहीं मिला।", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("बंद करें") } }
    )
}
