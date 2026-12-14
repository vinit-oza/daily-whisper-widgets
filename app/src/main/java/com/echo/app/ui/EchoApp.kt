package com.echo.app.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.echo.app.R
import com.echo.app.container
import com.echo.app.data.AppSettings
import com.echo.app.ui.components.BarItem
import com.echo.app.ui.components.GlassBottomBar
import com.echo.app.ui.screens.AiScreen
import com.echo.app.ui.screens.LibraryScreen
import com.echo.app.ui.screens.OnboardingScreen
import com.echo.app.ui.screens.ReliableScreen
import com.echo.app.ui.screens.ReminderDetailScreen
import com.echo.app.ui.screens.RemindersScreen
import com.echo.app.ui.screens.SettingsScreen
import com.echo.app.ui.screens.TodayScreen
import com.echo.app.ui.theme.EchoColors
import com.echo.app.ui.theme.rememberAnimationsEnabled

object Route {
    const val Today = "today"
    const val Library = "library"
    const val Reminders = "reminders"
    const val Ai = "ai"
    const val Settings = "settings"
    const val Reliable = "reliable"
    const val Onboarding = "onboarding"
    const val Detail = "reminder/{id}"
}

private val TabRoutes = listOf(Route.Today, Route.Library, Route.Ai, Route.Reminders)

@Composable
fun EchoApp(externalRoute: String? = null, onRouteConsumed: () -> Unit = {}) {
    val ctx = LocalContext.current
    val settings by ctx.container.settings.flow.collectAsState(initial = null as AppSettings?)
    val s = settings ?: run { Box(Modifier.fillMaxSize().background(EchoColors.Black)); return }
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val animate = rememberAnimationsEnabled()
    var openQuote by remember { mutableStateOf<Long?>(null) }
    var newReminder by remember { mutableStateOf(false) }

    val items = listOf(
        BarItem(stringResource(R.string.tab_today), Icons.Filled.Home),
        BarItem(stringResource(R.string.tab_library), Icons.AutoMirrored.Filled.List),
        BarItem("AI", Icons.Filled.Star),
        BarItem(stringResource(R.string.tab_reminders), Icons.Filled.Notifications),
    )
    fun goTab(r: String) = nav.navigate(r) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true; restoreState = true
    }

    // Once a day, quietly add a few new quotes if the person has set up AI.
    LaunchedEffect(s.firstRunDone) {
        if (s.firstRunDone) runCatching { com.echo.app.ai.FreshQuotes.topUp(ctx) }
    }

    // Deep links from notifications and widgets: "today", "quote/ID", "reminder/ID", "reminder/new".
    LaunchedEffect(externalRoute, s.firstRunDone) {
        val r = externalRoute ?: return@LaunchedEffect
        if (!s.firstRunDone) return@LaunchedEffect
        when {
            r == "today" -> goTab(Route.Today)
            r == "ai" -> goTab(Route.Ai)
            r.startsWith("quote/") -> { openQuote = r.removePrefix("quote/").toLongOrNull(); goTab(Route.Library) }
            r == "reminder/new" -> { newReminder = true; goTab(Route.Reminders) }
            r.startsWith("reminder/") -> r.removePrefix("reminder/").toLongOrNull()?.let { nav.navigate("reminder/$it") }
        }
        onRouteConsumed()
    }

    val enter: () -> EnterTransition = { if (animate) fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.98f) else EnterTransition.None }
    val exit: () -> ExitTransition = { if (animate) fadeOut(tween(180)) else ExitTransition.None }

    Box(Modifier.fillMaxSize().background(EchoColors.Black)) {
        NavHost(
            navController = nav,
            startDestination = if (s.firstRunDone) Route.Today else Route.Onboarding,
            enterTransition = { enter() }, exitTransition = { exit() },
            popEnterTransition = { enter() }, popExitTransition = { exit() },
        ) {
            composable(Route.Onboarding) {
                OnboardingScreen(onDone = { nav.navigate(Route.Today) { popUpTo(Route.Onboarding) { inclusive = true } } })
            }
            composable(Route.Today) { TodayScreen(onOpenSettings = { nav.navigate(Route.Settings) }) }
            composable(Route.Library) { LibraryScreen(openQuoteId = openQuote, onConsumed = { openQuote = null }) }
            composable(Route.Ai) { AiScreen(onOpenSettings = { nav.navigate(Route.Settings) }) }
            composable(Route.Reminders) {
                RemindersScreen(
                    onOpen = { nav.navigate("reminder/$it") },
                    onReliable = { nav.navigate(Route.Reliable) },
                    startNew = newReminder, onNewConsumed = { newReminder = false },
                )
            }
            composable(Route.Settings) { SettingsScreen(onBack = { nav.popBackStack() }, onReliable = { nav.navigate(Route.Reliable) }) }
            composable(Route.Reliable) { ReliableScreen(onBack = { nav.popBackStack() }) }
            composable(Route.Detail, arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                ReminderDetailScreen(e.arguments?.getLong("id") ?: -1L, onBack = { nav.popBackStack() })
            }
        }

        if (route in TabRoutes) {
            GlassBottomBar(
                items = items,
                selectedIndex = TabRoutes.indexOf(route).coerceAtLeast(0),
                onSelect = { goTab(TabRoutes[it]) },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}
