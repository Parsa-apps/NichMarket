package com.parsaapps.nichmarket.ui.navigation

import android.content.Context
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.parsaapps.nichmarket.ui.screens.about.AboutScreen
import com.parsaapps.nichmarket.ui.screens.account.AccountScreen
import com.parsaapps.nichmarket.ui.screens.bookmarks.BookmarksScreen
import com.parsaapps.nichmarket.ui.screens.category.CategoryScreen
import com.parsaapps.nichmarket.ui.screens.exam.ExamScreen
import com.parsaapps.nichmarket.ui.screens.home.HomeScreen
import com.parsaapps.nichmarket.ui.screens.result.ResultScreen
import com.parsaapps.nichmarket.ui.screens.results.ResultsScreen
import com.parsaapps.nichmarket.ui.screens.review.ReviewScreen
import com.parsaapps.nichmarket.ui.screens.protools.ProToolsScreen
import com.parsaapps.nichmarket.ui.screens.settings.SettingsScreen

object Routes {
    const val HOME = "home"
    const val BOOKMARKS = "bookmarks"
    const val RESULTS = "results"
    const val REVIEW = "review"
    const val PRO_TOOLS = "pro_tools"
    const val ABOUT = "about"
    const val ACCOUNT = "account"
    const val SETTINGS = "settings"
    const val CATEGORY = "category/{catId}"
    const val EXAM = "exam/{packId}/{limit}"
    const val RESULT = "result/{resultId}"

    fun category(catId: String) = "category/$catId"
    fun exam(packId: String, limit: Int = 0) = "exam/$packId/$limit"
    fun result(resultId: String) = "result/$resultId"
}

private data class BottomItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun AppRoot(reduceMotion: Boolean = false, accountLoginRequest: Int = 0) {
    MainNavigation(reduceMotion = reduceMotion, accountLoginRequest = accountLoginRequest)
}

@Composable
private fun MainNavigation(reduceMotion: Boolean, accountLoginRequest: Int) {
    val navController: NavHostController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val bottomItems = listOf(
        BottomItem(Routes.HOME, "خانه", Icons.Filled.Home),
        BottomItem(Routes.BOOKMARKS, "علاقه‌مندی‌ها", Icons.Filled.Favorite),
        BottomItem(Routes.RESULTS, "کارنامه", Icons.Filled.List),
        BottomItem(Routes.ABOUT, "درباره", Icons.Filled.Info),
        BottomItem(Routes.ACCOUNT, "حساب", Icons.Filled.Person)
    )
    val showBottomBar = currentRoute in bottomItems.map { it.route }

    LaunchedEffect(accountLoginRequest, backStackEntry != null) {
        if (accountLoginRequest > 0 && backStackEntry != null && currentRoute != Routes.ACCOUNT) {
            navController.navigate(Routes.ACCOUNT) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = androidx.compose.ui.unit.Dp.Hairline) {
                    bottomItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding),
            enterTransition = { if (reduceMotion) EnterTransition.None else fadeIn(tween(180)) },
            exitTransition = { if (reduceMotion) ExitTransition.None else fadeOut(tween(140)) },
            popEnterTransition = { if (reduceMotion) EnterTransition.None else fadeIn(tween(180)) },
            popExitTransition = { if (reduceMotion) ExitTransition.None else fadeOut(tween(140)) }
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    onCategoryClick = { catId -> navController.navigate(Routes.category(catId)) },
                    onOpenResult = { resultId -> navController.navigate(Routes.result(resultId)) },
                    onResults = { navController.navigate(Routes.RESULTS) },
                    onBookmarks = { navController.navigate(Routes.BOOKMARKS) },
                    onResumeExam = { packId -> navController.navigate(Routes.exam(packId, -1)) },
                    onReview = { navController.navigate(Routes.REVIEW) },
                    onProTools = { navController.navigate(Routes.PRO_TOOLS) },
                    onSettings = { navController.navigate(Routes.SETTINGS) }
                )
            }
            composable(Routes.CATEGORY) { entry ->
                val catId = entry.arguments?.getString("catId").orEmpty()
                CategoryScreen(
                    catId = catId,
                    onBack = { navController.popBackStack() },
                    onStartExam = { packId, limit -> navController.navigate(Routes.exam(packId, limit)) }
                )
            }
            composable(Routes.EXAM) { entry ->
                val packId = entry.arguments?.getString("packId").orEmpty()
                val limit = entry.arguments?.getString("limit")?.toIntOrNull() ?: 0
                ExamScreen(
                    packId = packId,
                    limit = limit,
                    onExit = { navController.popBackStack() },
                    onFinished = { resultId ->
                        navController.navigate(Routes.result(resultId)) {
                            popUpTo(Routes.EXAM) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.RESULT) { entry ->
                val resultId = entry.arguments?.getString("resultId").orEmpty()
                ResultScreen(resultId = resultId, onBack = { navController.popBackStack() })
            }
            composable(Routes.RESULTS) {
                ResultsScreen(onOpenResult = { resultId -> navController.navigate(Routes.result(resultId)) })
            }
            composable(Routes.REVIEW) { ReviewScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.PRO_TOOLS) {
                ProToolsScreen(onBack = { navController.popBackStack() },
                    onStartExam = { id -> navController.navigate(Routes.exam(id, 0)) })
            }
            composable(Routes.BOOKMARKS) { BookmarksScreen() }
            composable(Routes.SETTINGS) { SettingsScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.ABOUT) { AboutScreen() }
            composable(Routes.ACCOUNT) { AccountScreen(accountLoginRequest = accountLoginRequest) }
        }
    }
}
