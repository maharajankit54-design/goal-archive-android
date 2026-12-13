package com.goalarchive.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.goalarchive.app.data.db.GoalEntity
import com.goalarchive.app.ui.MainViewModel
import com.goalarchive.app.ui.components.EmptyStateCard
import com.goalarchive.app.ui.components.SectionCard
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun GoalsScreen(vm: MainViewModel) {
    val scope = rememberCoroutineScope()
    val goals by vm.activeGoals.collectAsState()
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = "नया लक्ष्य")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            item { Text("बड़े जीवन लक्ष्य", style = MaterialTheme.typography.headlineSmall) }
            if (goals.isEmpty()) {
                item {
                    EmptyStateCard("कोई लक्ष्य नहीं मिला", "अपने जीवन के बड़े लक्ष्य यहाँ जोड़ें और प्रगति ट्रैक करें।", "पहला लक्ष्य जोड़ें") { showAdd = true }
                }
            } else {
                items(goals) { goal ->
                    SectionCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(goal.title, style = MaterialTheme.typography.titleMedium)
                                if (goal.description.isNotBlank()) Text(goal.description, style = MaterialTheme.typography.bodyMedium)
                                Text("श्रेणी: ${goal.category} • प्रगति: ${goal.progressPercent}%", style = MaterialTheme.typography.labelMedium)
                            }
                            IconButton(onClick = { scope.launch { vm.repo.updateGoal(goal.copy(isArchived = true)) } }) {
                                Icon(Icons.Default.Archive, contentDescription = "Archive")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Slider(
                            value = goal.progressPercent.toFloat(),
                            onValueChange = { v -> scope.launch { vm.repo.updateGoal(goal.copy(progressPercent = v.toInt(), isCompleted = v.toInt() >= 100)) } },
                            valueRange = 0f..100f
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("व्यक्तिगत") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("नया जीवन लक्ष्य") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("लक्ष्य शीर्षक") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("विवरण") })
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("श्रेणी") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        scope.launch {
                            vm.repo.addGoal(GoalEntity(title = title.trim(), description = desc.trim(), category = category.trim(), startDate = LocalDate.now().toString()))
                            showAdd = false
                        }
                    }
                }) { Text("सहेजें") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("रद्द करें") } }
        )
    }
}
