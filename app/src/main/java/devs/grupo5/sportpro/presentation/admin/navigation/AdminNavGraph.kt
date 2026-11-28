package devs.grupo5.sportpro.presentation.admin.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import devs.grupo5.sportpro.data.model.UserRole
import devs.grupo5.sportpro.presentation.auth.AuthViewModel
import devs.grupo5.sportpro.presentation.admin.components.AdminBottomNavigationBar
import devs.grupo5.sportpro.presentation.admin.components.AdminTab
import devs.grupo5.sportpro.presentation.admin.dashboard.AdminDashboardViewModel
import devs.grupo5.sportpro.presentation.admin.dashboard.AdminHomeScreen
import devs.grupo5.sportpro.presentation.admin.moderation.ModerationDashboardScreen
import devs.grupo5.sportpro.presentation.admin.payments.PaymentAdminScreen
import devs.grupo5.sportpro.presentation.admin.theme.AdminBackground
import devs.grupo5.sportpro.presentation.admin.theme.SportProAdminTheme

object AdminRoutes {
    const val ADMIN_HOME = "admin_home"
    const val MODERATION_PANEL = "moderation_panel"
    const val PAYMENT_PANEL = "payment_panel"
}

private fun NavHostController.navigateToAdminTab(route: String) {
    navigate(route) {
        popUpTo(AdminRoutes.ADMIN_HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun AdminMainContainerScreen(
    authViewModel: AuthViewModel = viewModel(),
    onLogoutSuccess: () -> Unit = {},
    navController: NavHostController = rememberNavController()
) {
    val currentUser by authViewModel.currentUser.collectAsState()
    val dashboardViewModel: AdminDashboardViewModel = viewModel()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Auth guard for Admin
    LaunchedEffect(currentUser) {
        if (currentUser == null) {
            onLogoutSuccess()
        } else if (currentUser?.role != UserRole.ADMIN) {
            // Un usuario normal no puede estar aquí
            onLogoutSuccess()
        }
    }

    val adminName = listOf(currentUser?.firstName.orEmpty(), currentUser?.lastName.orEmpty())
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .ifBlank { currentUser?.email ?: "Administrador" }

    val currentTab = when (currentRoute) {
        AdminRoutes.MODERATION_PANEL -> AdminTab.MODERATION
        AdminRoutes.PAYMENT_PANEL -> AdminTab.PAYMENTS
        else -> AdminTab.OVERVIEW
    }

    SportProAdminTheme {
        Scaffold(
            containerColor = AdminBackground,
            bottomBar = {
                AdminBottomNavigationBar(
                    currentTab = currentTab,
                    onTabSelected = { tab -> navController.navigateToAdminTab(tab.route) }
                )
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = AdminRoutes.ADMIN_HOME,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(AdminRoutes.ADMIN_HOME) {
                    // Recargamos al volver a Inicio (la ruta puede restaurarse desde la pila).
                    LaunchedEffect(Unit) { dashboardViewModel.refresh() }
                    AdminHomeScreen(
                        adminName = adminName,
                        onLogoutClick = onLogoutSuccess,
                        onModerationClick = {
                            navController.navigateToAdminTab(AdminRoutes.MODERATION_PANEL)
                        },
                        onPaymentsClick = {
                            navController.navigateToAdminTab(AdminRoutes.PAYMENT_PANEL)
                        },
                        viewModel = dashboardViewModel
                    )
                }
                composable(AdminRoutes.MODERATION_PANEL) {
                    ModerationDashboardScreen(
                        onLogoutClick = onLogoutSuccess,
                        adminUid = currentUser?.uid.orEmpty(),
                        onPaymentsClick = {
                            navController.navigateToAdminTab(AdminRoutes.PAYMENT_PANEL)
                        }
                    )
                }
                composable(AdminRoutes.PAYMENT_PANEL) {
                    PaymentAdminScreen(
                        adminUid = currentUser?.uid.orEmpty(),
                        onBackClick = { navController.popBackStack() },
                        onPaymentUpdated = { dashboardViewModel.refresh() }
                    )
                }
            }
        }
    }
}
