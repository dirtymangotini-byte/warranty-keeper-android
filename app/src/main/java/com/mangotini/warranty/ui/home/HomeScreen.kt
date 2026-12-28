package com.mangotini.warranty.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mangotini.warranty.AppGraph
import com.mangotini.warranty.data.WarrantyItem
import com.mangotini.warranty.domain.ItemLists
import com.mangotini.warranty.domain.WarrantyMath
import com.mangotini.warranty.notifications.NotificationHelper
import com.mangotini.warranty.ui.simpleViewModelFactory
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onAdd: () -> Unit,
    onOpenItem: (String) -> Unit,
    onSettings: () -> Unit
) {
    val container = AppGraph.container
    val viewModel: HomeViewModel = viewModel(
        factory = simpleViewModelFactory {
            HomeViewModel(container.repository, container.settingsRepository, container.reminderScheduler)
        }
    )
    val items by viewModel.items.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tab by viewModel.tab.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var notificationsEnabled by remember {
        mutableStateOf(NotificationHelper.areNotificationsEnabled(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsEnabled = NotificationHelper.areNotificationsEnabled(context)
        if (granted) viewModel.reconcileReminders()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = NotificationHelper.areNotificationsEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val today = LocalDate.now()
    val active = ItemLists.inWarranty(items, today)
    val expired = ItemLists.expired(items, today)
    val endingSoon = ItemLists.endingSoonCount(items, today, settings.reminderLeadDays)
    val visible = if (tab == HomeTab.IN_WARRANTY) active else expired

    val showPermissionDialog = Build.VERSION.SDK_INT >= 33 &&
        !notificationsEnabled &&
        settings.remindersEnabled &&
        !settings.notificationPromptShown &&
        active.any { it.reminderSentAtEpochMillis == null }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.markNotificationPromptShown() },
            title = { Text("Turn on reminders?") },
            text = {
                Text("Warranty Keeper sends one reminder per item before its warranty ends. Allow notifications for this?")
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.markNotificationPromptShown()
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) { Text("Allow") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.markNotificationPromptShown() }) { Text("Not now") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Warranty Keeper") },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = "Add item")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = tab.ordinal) {
                Tab(
                    selected = tab == HomeTab.IN_WARRANTY,
                    onClick = { viewModel.selectTab(HomeTab.IN_WARRANTY) },
                    text = { Text("In warranty (${active.size})") }
                )
                Tab(
                    selected = tab == HomeTab.EXPIRED,
                    onClick = { viewModel.selectTab(HomeTab.EXPIRED) },
                    text = { Text("Expired (${expired.size})") }
                )
            }
            if (visible.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (tab == HomeTab.IN_WARRANTY) "No items yet" else "No expired items",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (tab == HomeTab.IN_WARRANTY) {
                                "Tap Add to keep a receipt, price and warranty end date in one place."
                            } else {
                                "Items show here after their warranty end date."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        val summary = if (tab == HomeTab.IN_WARRANTY) {
                            if (endingSoon == 0) {
                                "Nothing ends within ${settings.reminderLeadDays} days"
                            } else {
                                "$endingSoon ending within ${settings.reminderLeadDays} days"
                            }
                        } else {
                            "${expired.size} expired"
                        }
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    items(visible, key = { it.id }) { item ->
                        ItemRow(item = item, today = today, onClick = { onOpenItem(item.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemRow(item: WarrantyItem, today: LocalDate, onClick: () -> Unit) {
    val days = WarrantyMath.daysLeft(item.endDate, today)
    val active = days >= 0
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("itemRow"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Ends ${WarrantyMath.formatDate(item.endDate)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = WarrantyMath.statusText(days),
                style = MaterialTheme.typography.labelLarge,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                textAlign = TextAlign.End,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}
