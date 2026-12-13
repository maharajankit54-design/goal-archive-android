package com.goalarchive.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("फोकस टाइमर") })
        }
        when (selectedTab) {
            0 -> RitualsScreen(vm)
            1 -> ScriptureScreen(vm)
            else -> FocusTimerScreen(vm)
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

    val bottomItems = listOf(
        Triple("today", "आज", Icons.Default.Today),
        Triple("routine", "रूटीन", Icons.Default.Timer),
        Triple("goals", "लक्ष्य", Icons.Default.Flag),
        Triple("sadhana", "साधना", Icons.Default.AutoAwesome),
        Triple("analytics", "विश्लेषण", Icons.Default.Assessment)
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(296.dp),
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

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    Text("दैनिक अनुशासन", style = MaterialTheme.typography.labelSmall, color = tokens.accentGold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                    NavigationDrawerItem(
                        label = { Text("आज (होम डैशबोर्ड)") },
                        selected = currentRoute == "today",
                        onClick = { navigateTo("today") },
                        icon = { Icon(Icons.Default.Today, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("डेली रूटीन व लाइव टाइमर") },
                        selected = currentRoute == "routine",
                        onClick = { navigateTo("routine") },
                        icon = { Icon(Icons.Default.Timer, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("विश्लेषण व 24h लोडिंग चार्ट") },
                        selected = currentRoute == "analytics",
                        onClick = { navigateTo("analytics") },
                        icon = { Icon(Icons.Default.Assessment, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("नित्य नियम (चेकलिस्ट)") },
                        selected = currentRoute == "rules",
                        onClick = { navigateTo("rules") },
                        icon = { Icon(Icons.Default.Checklist, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("फोकस / साधना टाइमर") },
                        selected = currentRoute == "focus",
                        onClick = { navigateTo("focus") },
                        icon = { Icon(Icons.Default.Timer, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    Text("लक्ष्य व साधना", style = MaterialTheme.typography.labelSmall, color = tokens.accentGold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                    NavigationDrawerItem(
                        label = { Text("लक्ष्य व माइलस्टोन") },
                        selected = currentRoute == "goals",
                        onClick = { navigateTo("goals") },
                        icon = { Icon(Icons.Default.Flag, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("जप व अनुष्ठान") },
                        selected = currentRoute == "sadhana",
                        onClick = { navigateTo("sadhana") },
                        icon = { Icon(Icons.Default.AutoAwesome, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("ग्रंथ व पाठ पुस्तकालय") },
                        selected = currentRoute == "scriptures",
                        onClick = { navigateTo("scriptures") },
                        icon = { Icon(Icons.Default.MenuBook, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    Text("समय व विश्लेषण", style = MaterialTheme.typography.labelSmall, color = tokens.accentGold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                    NavigationDrawerItem(
                        label = { Text("24-घंटे समय लॉग") },
                        selected = currentRoute == "time",
                        onClick = { navigateTo("time") },
                        icon = { Icon(Icons.Default.Schedule, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("स्मार्ट इनसाइट्स (30 दिन)") },
                        selected = currentRoute == "insights",
                        onClick = { navigateTo("insights") },
                        icon = { Icon(Icons.Default.Insights, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("मासिक कैलेंडर व रिपोर्ट") },
                        selected = currentRoute == "reports",
                        onClick = { navigateTo("reports") },
                        icon = { Icon(Icons.Default.Assessment, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("रात्रि समीक्षा व डायरी") },
                        selected = currentRoute == "review",
                        onClick = { navigateTo("review") },
                        icon = { Icon(Icons.Default.NightlightRound, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    NavigationDrawerItem(
                        label = { Text("ग्लोबल सर्च (खोजें)") },
                        selected = false,
                        onClick = { scope.launch { drawerState.close() }; showGlobalSearch = true },
                        icon = { Icon(Icons.Default.Search, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("थीम, बैकअप व सेटिंग्स") },
                        selected = currentRoute == "settings",
                        onClick = { navigateTo("settings") },
                        icon = { Icon(Icons.Default.Settings, null) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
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
                        onOpenRules = { navigateTo("rules") },
                        onOpenGoals = { navigateTo("goals") },
                        onOpenRituals = { navigateTo("sadhana") },
                        onOpenTimeLog = { navigateTo("time") }
                    )
                }
                composable("routine") { DailyRoutineScreen(vm) }
                composable("analytics") { AnalyticsDashboardScreen(vm) }
                composable("rules") { RulesScreen(vm) }
                composable("goals") { GoalsScreen(vm) }
                composable("sadhana") { SadhanaHubScreen(vm) }
                composable("focus") { FocusTimerScreen(vm) }
                composable("rituals") { RitualsScreen(vm) }
                composable("time") { TimeLogScreen(vm) }
                composable("scriptures") { ScriptureScreen(vm) }
                composable("insights") { SmartInsightsScreen(vm) }
                composable("reports") {
                    CalendarReportScreen(
                        vm = vm,
                        onSelectDateAndOpenToday = { navigateTo("today") }
                    )
                }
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
                navigateTo(route)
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
    val rules by vm.activeRules.collectAsState()
    val goals by vm.activeGoals.collectAsState()
    val tasks by vm.activeTasks.collectAsState()
    val rituals by vm.rituals.collectAsState()
    val scriptures by vm.scriptures.collectAsState()

    val q = query.trim()
    val matchedRules = remember(q, rules) { if (q.isEmpty()) emptyList() else rules.filter { it.title.contains(q, true) } }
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
                    placeholder = { Text("नियम, लक्ष्य, कार्य, जप या ग्रंथ खोजें...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (q.isNotEmpty()) {
                    Column(
                        modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        matchedRules.forEach { r ->
                            TextButton(onClick = { onNavigate("rules") }) { Text("नियम: ${r.title}") }
                        }
                        matchedGoals.forEach { g ->
                            TextButton(onClick = { onNavigate("goals") }) { Text("लक्ष्य: ${g.title}") }
                        }
                        matchedTasks.forEach { t ->
                            TextButton(onClick = { onNavigate("today") }) { Text("कार्य: ${t.title}") }
                        }
                        matchedRituals.forEach { r ->
                            TextButton(onClick = { onNavigate("sadhana") }) { Text("जप: ${r.name}") }
                        }
                        matchedScriptures.forEach { s ->
                            TextButton(onClick = { onNavigate("scriptures") }) { Text("ग्रंथ: ${s.title}") }
                        }
                        if (matchedRules.isEmpty() && matchedGoals.isEmpty() && matchedTasks.isEmpty() && matchedRituals.isEmpty() && matchedScriptures.isEmpty()) {
                            Text("कोई परिणाम नहीं मिला।", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("बंद करें") } }
    )
}
