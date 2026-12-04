package com.upigo.app.ui.navigation

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.upigo.app.core.hardware.CameraCaptureHelper
import com.upigo.app.core.hardware.PermissionUtils
import com.upigo.app.ui.screens.academic.AcademicScreen
import com.upigo.app.ui.screens.academic.AcademicViewModel
import com.upigo.app.ui.screens.agenda.AgendaScreen
import com.upigo.app.ui.screens.agenda.AgendaViewModel
import com.upigo.app.ui.screens.auth.AuthViewModel
import com.upigo.app.ui.screens.auth.LoginScreen
import com.upigo.app.ui.screens.auth.RegisterScreen
import com.upigo.app.ui.screens.calendar.SchoolCalendarScreen
import com.upigo.app.ui.screens.credential.CredentialScreen
import com.upigo.app.ui.screens.credential.CredentialViewModel
import com.upigo.app.ui.screens.dashboard.DashboardScreen
import com.upigo.app.ui.screens.dashboard.DashboardViewModel
import com.upigo.app.ui.screens.schedule.ScheduleScreen
import com.upigo.app.ui.screens.schedule.ScheduleViewModel
import com.upigo.app.ui.screens.settings.SettingsScreen
import com.upigo.app.ui.screens.settings.SettingsViewModel

@Composable
fun UpigoNavHost(
    isLoggedIn: Boolean,
    cameraCaptureHelper: CameraCaptureHelper,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    onReplayIntro: () -> Unit = {}
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route
    val context = LocalContext.current
    var hasPromptedNotificationPermission by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val mainRoutes = UpigoBottomNavItems.map { it.route.route }.toSet()
    val authRoutes = setOf(UpigoRoute.Login.route, UpigoRoute.Register.route)

    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) {
            if (
                !hasPromptedNotificationPermission &&
                PermissionUtils.requiresNotificationPermission() &&
                !PermissionUtils.isNotificationPermissionGranted(context)
            ) {
                hasPromptedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (isLoggedIn && currentRoute !in mainRoutes) {
            navController.navigate(UpigoRoute.Dashboard.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        } else if (!isLoggedIn && currentRoute != null && currentRoute !in authRoutes) {
            navController.navigate(UpigoRoute.Login.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val showBottomBar = isLoggedIn && currentRoute in mainRoutes

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        UpigoBottomNavItems.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.route == item.route.route
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                alwaysShowLabel = true
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (isLoggedIn) UpigoRoute.Dashboard.route else UpigoRoute.Login.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(UpigoRoute.Login.route) {
                val viewModel: AuthViewModel = hiltViewModel()
                LoginScreen(
                    viewModel = viewModel,
                    onNavigateToRegister = {
                        navController.navigate(UpigoRoute.Register.route) {
                            launchSingleTop = true
                        }
                    },
                    onReplayIntro = onReplayIntro
                )
            }

            composable(UpigoRoute.Register.route) {
                val viewModel: AuthViewModel = hiltViewModel()
                RegisterScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(UpigoRoute.Dashboard.route) {
                val viewModel: DashboardViewModel = hiltViewModel()
                DashboardScreen(
                    viewModel = viewModel,
                    onNavigateToCredential = { navController.navigateSingleTopTab(UpigoRoute.Credential.route) },
                    onNavigateToSchedule = { navController.navigateSingleTopTab(UpigoRoute.Schedule.route) },
                    onNavigateToAgenda = { navController.navigateSingleTopTab(UpigoRoute.Agenda.route) },
                    onNavigateToAcademic = { navController.navigateSingleTopTab(UpigoRoute.Academic.route) },
                    onNavigateToSchoolCalendar = {
                        navController.navigate(UpigoRoute.SchoolCalendar.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(UpigoRoute.Credential.route) {
                val viewModel: CredentialViewModel = hiltViewModel()
                CredentialScreen(
                    viewModel = viewModel,
                    cameraCaptureHelper = cameraCaptureHelper
                )
            }

            composable(UpigoRoute.Schedule.route) {
                val viewModel: ScheduleViewModel = hiltViewModel()
                ScheduleScreen(viewModel = viewModel)
            }

            composable(UpigoRoute.Agenda.route) {
                val viewModel: AgendaViewModel = hiltViewModel()
                AgendaScreen(
                    viewModel = viewModel,
                    cameraCaptureHelper = cameraCaptureHelper,
                    onOpenSchoolCalendar = {
                        navController.navigate(UpigoRoute.SchoolCalendar.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(UpigoRoute.Academic.route) {
                val viewModel: AcademicViewModel = hiltViewModel()
                AcademicScreen(viewModel = viewModel)
            }

            composable(UpigoRoute.Settings.route) {
                val viewModel: SettingsViewModel = hiltViewModel()
                SettingsScreen(
                    viewModel = viewModel,
                    onReplayIntro = onReplayIntro
                )
            }

            composable(UpigoRoute.SchoolCalendar.route) {
                SchoolCalendarScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}

private fun NavHostController.navigateSingleTopTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
