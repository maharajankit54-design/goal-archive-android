package com.goalarchive.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goalarchive.app.BuildConfig
import com.goalarchive.app.R
import com.goalarchive.app.domain.AppThemeMode
import com.goalarchive.app.domain.BrandIdentity
import com.goalarchive.app.domain.DevotionalDeity
import com.goalarchive.app.services.AppUpdateManager
import com.goalarchive.app.services.BackupManager
import com.goalarchive.app.services.ReminderScheduler
import com.goalarchive.app.services.UpdateCheckResult
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.components.SectionCard
import com.goalarchive.app.ui.theme.LocalGoalArchiveTokens
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun MoreHubScreen(
    vm: MainViewModel,
    onOpenRules: () -> Unit,
    onOpenScriptures: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val goals by vm.activeGoals.collectAsState()
    val rules by vm.activeRules.collectAsState()
    val scriptures by vm.scriptures.collectAsState()
    val rituals by vm.rituals.collectAsState()
    val tasks by vm.activeTasks.collectAsState()

    val q = searchQuery.trim()
    val searchResults = remember(q, goals, rules, scriptures, rituals, tasks) {
        if (q.isBlank()) emptyList()
        else buildList {
            goals.filter { it.title.contains(q, true) }.forEach { add("लक्ष्य: ${it.title}") }
            rules.filter { it.title.contains(q, true) }.forEach { add("नियम: ${it.title}") }
            scriptures.filter { it.title.contains(q, true) }.forEach { add("पाठ: ${it.title}") }
            rituals.filter { it.name.contains(q, true) }.forEach { add("अनुष्ठान: ${it.name}") }
            tasks.filter { it.title.contains(q, true) }.forEach { add("कार्य: ${it.title}") }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item { Text("खोज व अन्य अनुभाग", style = MaterialTheme.typography.headlineSmall) }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("ग्लोबल खोज (लक्ष्य, नियम, पाठ, जाप, कार्य)...") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (q.isNotBlank()) {
            item {
                SectionCard {
                    if (searchResults.isEmpty()) Text("'$q' के लिए कोई परिणाम नहीं मिला।", style = MaterialTheme.typography.bodyMedium)
                    else searchResults.forEach { res -> Text("• $res", style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
        val items = listOf(
            "नित्य नियम (Daily Rules)" to onOpenRules,
            "पाठ व स्तोत्र पुस्तकालय" to onOpenScriptures,
            "कैलेंडर और मासिक रिपोर्ट" to onOpenReports,
            "दिन का समापन (Daily Review)" to onOpenReview,
            "सेटिंग, थीम, बैकअप और अपडेट" to onOpenSettings
        )
        items.forEach { (label, action) ->
            item {
                SectionCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(label, style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = action) { Text("खोलें") }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tokens = LocalGoalArchiveTokens.current
    val settings by vm.settings.collectAsState()
    val activeTimer by vm.activeTimer.collectAsState()
    val activeRoutineTimer by vm.activeRoutineTimer.collectAsState()
    val s = settings ?: return

    var repoOwner by remember(s.githubRepoOwner) { mutableStateOf(s.githubRepoOwner) }
    var repoName by remember(s.githubRepoName) { mutableStateOf(s.githubRepoName) }
    var updateState by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val logoRes = if (tokens.isRoyalDark) R.drawable.goal_archive_logo_dark else R.drawable.goal_archive_logo_light

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    BackupManager.exportBackup(context, uri)
                }
                    .onSuccess { vm.notifyUser("बैकअप सफलतापूर्वक सहेजा गया (${it.fileHashes.size} फ़ाइलें)") }
                    .onFailure { vm.notifyUser("बैकअप त्रुटि: ${it.message}") }
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            if (activeTimer != null || activeRoutineTimer != null) vm.notifyUser("रीस्टोर से पहले कृपया सक्रिय टाइमर बंद करें।")
            else pendingRestoreUri = uri
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item { Text("सेटिंग और प्रोफ़ाइल", style = MaterialTheme.typography.headlineSmall) }

        // VIP Theme Switcher (Royal Dark / Royal Light / System Default)
        item {
            SectionCard {
                Text("थीम चुनें (VIP Theme System)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = s.themeMode == mode.key,
                            onClick = { scope.launch { vm.repo.updateSettings(s.copy(themeMode = mode.key)) } },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("फ़ॉन्ट आकार: ${"%.0f".format(s.fontScale * 100)}%", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = s.fontScale,
                    onValueChange = { scale -> scope.launch { vm.repo.updateSettings(s.copy(fontScale = scale)) } },
                    valueRange = 0.9f..1.35f
                )
            }
        }

        // Devotional Welcome Preference
        item {
            SectionCard {
                Text("डैशबोर्ड दर्शन छवि (Devotional Visual)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = s.preferredDeity == "AUTO",
                            onClick = { scope.launch { vm.repo.updateSettings(s.copy(preferredDeity = "AUTO")) } },
                            label = { Text("दिन अनुसार स्वतः") }
                        )
                    }
                    items(DevotionalDeity.entries) { d ->
                        FilterChip(
                            selected = s.preferredDeity == d.key,
                            onClick = { scope.launch { vm.repo.updateSettings(s.copy(preferredDeity = d.key)) } },
                            label = { Text(d.titleHi) }
                        )
                    }
                }
            }
        }

        // Reminder Settings
        item {
            SectionCard {
                Text("दैनिक अनुस्मारक (Reminders)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("OFF" to "बंद", "TWICE" to "2 बार", "THREE_TIMES" to "3 बार").forEach { (key, label) ->
                        FilterChip(
                            selected = s.reminderFrequency == key,
                            onClick = {
                                scope.launch {
                                    val updated = s.copy(reminderFrequency = key)
                                    vm.repo.updateSettings(updated)
                                    ReminderScheduler.scheduleAll(context, updated)
                                }
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // Backup & Restore
        item {
            SectionCard {
                Text("डेटा बैकअप व रीस्टोर", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("ऐप अनइंस्टॉल करने पर लोकल डेटा मिट सकता है। नियमित ZIP बैकअप सुरक्षित स्थान पर रखें।", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { backupLauncher.launch("GoalArchive_Backup_${LocalDate.now()}.zip") }) { Text("Backup Now") }
                    OutlinedButton(onClick = { restoreLauncher.launch(arrayOf("application/zip")) }) { Text("Restore Backup") }
                }
            }
        }

        // In-App Updater
        item {
            SectionCard {
                Text("ऐप अपडेट (GitHub Releases)", style = MaterialTheme.typography.titleMedium)
                Text("वर्तमान संस्करण: v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = repoOwner, onValueChange = { repoOwner = it }, label = { Text("GitHub Username / Owner") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = repoName, onValueChange = { repoName = it }, label = { Text("GitHub Repository Name") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        scope.launch {
                            vm.repo.updateSettings(s.copy(githubRepoOwner = repoOwner.trim(), githubRepoName = repoName.trim()))
                            vm.notifyUser("GitHub स्रोत सहेजा गया")
                        }
                    }) { Text("स्रोत सहेजें") }
                    Button(onClick = {
                        scope.launch { updateState = AppUpdateManager.checkGitHubRelease(repoOwner, repoName) }
                    }) { Text("Check Update") }
                }
                Spacer(Modifier.height(8.dp))
                when (val st = updateState) {
                    is UpdateCheckResult.NotConfigured -> Text("Update source not configured", color = MaterialTheme.colorScheme.error)
                    is UpdateCheckResult.UpToDate -> Text("आप नवीनतम संस्करण (${st.currentVersion}) का उपयोग कर रहे हैं।")
                    is UpdateCheckResult.Error -> Text(st.message, color = MaterialTheme.colorScheme.error)
                    is UpdateCheckResult.Available -> {
                        Text("नया संस्करण उपलब्ध: v${st.release.tagName}", color = MaterialTheme.colorScheme.primary)
                        Text(st.release.releaseNotes, style = MaterialTheme.typography.bodyMedium)
                        val url = st.release.apkDownloadUrl
                        if (url != null) {
                            Spacer(Modifier.height(6.dp))
                            Button(onClick = {
                                scope.launch {
                                    AppUpdateManager.downloadAndVerifyApk(context, url, st.release.expectedSha256) { p -> downloadProgress = p }
                                        .onSuccess { file ->
                                            downloadProgress = null
                                            AppUpdateManager.launchPackageInstaller(context, file)
                                        }
                                        .onFailure {
                                            downloadProgress = null
                                            vm.notifyUser("अपडेट विफल: ${it.message}")
                                        }
                                }
                            }) { Text("Download & Install Update") }
                        }
                    }
                    null -> {}
                }
                downloadProgress?.let { prog ->
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(progress = { prog }, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        // Formal About & Personal Brand Identity Card
        item {
            SectionCard {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = logoRes),
                        contentDescription = BrandIdentity.APP_NAME,
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = BrandIdentity.APP_NAME,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.accentGold,
                        letterSpacing = 1.6.sp
                    )
                    Text(BrandIdentity.APP_SUBTITLE, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(BrandIdentity.CREATED_FOR, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(BrandIdentity.FOUNDER_NAME, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    pendingRestoreUri?.let { restoreUri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text("बैकअप रीस्टोर की पुष्टि") },
            text = { Text("वर्तमान डेटा का सुरक्षा बैकअप लेने के बाद चुना गया बैकअप रीस्टोर किया जाएगा। क्या आप आगे बढ़ना चाहते हैं?") },
            confirmButton = {
                Button(onClick = {
                    val uri = restoreUri
                    pendingRestoreUri = null
                    scope.launch {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            BackupManager.restoreBackup(context, uri)
                        }
                            .onSuccess {
                                vm.reloadDatabaseFlows()
                                vm.notifyUser("✅ बैकअप रीस्टोर सफल! ऐप रीलोड हो रहा है...")
                                kotlinx.coroutines.delay(450L)
                                runCatching {
                                    val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                                    val component = launchIntent?.component
                                    if (component != null) {
                                        val restartIntent = android.content.Intent.makeRestartActivityTask(component)
                                        context.startActivity(restartIntent)
                                        Runtime.getRuntime().exit(0)
                                    }
                                }
                            }
                            .onFailure { vm.notifyUser("रीस्टोर विफल: ${it.message}") }
                    }
                }) { Text("हाँ, रीस्टोर करें") }
            },
            dismissButton = { TextButton(onClick = { pendingRestoreUri = null }) { Text("रद्द करें") } }
        )
    }
}
