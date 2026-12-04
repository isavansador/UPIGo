package com.upigo.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarViewWeek
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class UpigoRoute(val route: String) {
    data object Login : UpigoRoute("auth/login")
    data object Register : UpigoRoute("auth/register")
    data object Dashboard : UpigoRoute("main/dashboard")
    data object Credential : UpigoRoute("main/credential")
    data object Schedule : UpigoRoute("main/schedule")
    data object Agenda : UpigoRoute("main/agenda")
    data object Academic : UpigoRoute("main/academic")
    data object Settings : UpigoRoute("main/settings")
    data object SchoolCalendar : UpigoRoute("main/school_calendar")
}

data class BottomNavItem(
    val route: UpigoRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

val UpigoBottomNavItems: List<BottomNavItem> = listOf(
    BottomNavItem(
        route = UpigoRoute.Dashboard,
        label = "Inicio",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    BottomNavItem(
        route = UpigoRoute.Credential,
        label = "Credencial",
        selectedIcon = Icons.Filled.Badge,
        unselectedIcon = Icons.Outlined.Badge
    ),
    BottomNavItem(
        route = UpigoRoute.Schedule,
        label = "Horario",
        selectedIcon = Icons.Filled.CalendarViewWeek,
        unselectedIcon = Icons.Outlined.CalendarViewWeek
    ),
    BottomNavItem(
        route = UpigoRoute.Agenda,
        label = "Agenda",
        selectedIcon = Icons.AutoMirrored.Filled.EventNote,
        unselectedIcon = Icons.AutoMirrored.Outlined.EventNote
    ),
    BottomNavItem(
        route = UpigoRoute.Academic,
        label = "Historial",
        selectedIcon = Icons.Filled.School,
        unselectedIcon = Icons.Outlined.School
    ),
    BottomNavItem(
        route = UpigoRoute.Settings,
        label = "Ajustes",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )
)
