package com.mangotini.warranty

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mangotini.warranty.notifications.NotificationHelper
import com.mangotini.warranty.photo.PhotoHandler
import com.mangotini.warranty.ui.about.AboutScreen
import com.mangotini.warranty.ui.about.WhatsNewScreen
import com.mangotini.warranty.ui.detail.DetailScreen
import com.mangotini.warranty.ui.edit.EditScreen
import com.mangotini.warranty.ui.home.HomeScreen
import com.mangotini.warranty.ui.settings.SettingsScreen
import com.mangotini.warranty.ui.theme.WarrantyKeeperTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val openItemId = MutableStateFlow<String?>(null)
    private lateinit var photoHandler: PhotoHandler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)
        photoHandler = AppGraph.container.photoHandlerFactory(this)
        openItemId.value = intent?.getStringExtra(NotificationHelper.EXTRA_ITEM_ID)

        setContent {
            WarrantyKeeperTheme {
                val navController = rememberNavController()
                val pendingItemId by openItemId.collectAsStateWithLifecycle()
                LaunchedEffect(pendingItemId) {
                    val id = pendingItemId
                    if (id != null) {
                        navController.navigate("detail/$id") { launchSingleTop = true }
                        openItemId.value = null
                    }
                }

                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeScreen(
                            onAdd = { navController.navigate("edit") },
                            onOpenItem = { id -> navController.navigate("detail/$id") },
                            onSettings = { navController.navigate("settings") }
                        )
                    }
                    composable("edit") {
                        EditScreen(
                            itemId = null,
                            photoHandler = photoHandler,
                            onDone = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = "edit/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.StringType })
                    ) { entry ->
                        EditScreen(
                            itemId = entry.arguments?.getString("id"),
                            photoHandler = photoHandler,
                            onDone = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = "detail/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.StringType })
                    ) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        DetailScreen(
                            itemId = id,
                            onBack = { navController.popBackStack() },
                            onEdit = { navController.navigate("edit/$id") }
                        )
                    }
                    composable("settings") {
                        SettingsScreen(
                            onBack = { navController.popBackStack() },
                            onAbout = { navController.navigate("about") }
                        )
                    }
                    composable("about") {
                        AboutScreen(
                            onBack = { navController.popBackStack() },
                            onWhatsNew = { navController.navigate("whatsnew") }
                        )
                    }
                    composable("whatsnew") {
                        WhatsNewScreen(onBack = { navController.popBackStack() })
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openItemId.value = intent.getStringExtra(NotificationHelper.EXTRA_ITEM_ID)
    }
}
