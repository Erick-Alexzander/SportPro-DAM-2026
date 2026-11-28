package devs.grupo5.sportpro.presentation.admin.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import devs.grupo5.sportpro.presentation.admin.navigation.AdminRoutes
import devs.grupo5.sportpro.presentation.admin.theme.AdminBorder
import devs.grupo5.sportpro.presentation.admin.theme.AdminGreen
import devs.grupo5.sportpro.presentation.admin.theme.AdminSurface
import devs.grupo5.sportpro.presentation.admin.theme.AdminTextMuted

enum class AdminTab(val title: String, val icon: ImageVector, val route: String) {
    OVERVIEW("Inicio", Icons.Default.Home, AdminRoutes.ADMIN_HOME),
    MODERATION("Moderación", Icons.Default.Shield, AdminRoutes.MODERATION_PANEL),
    PAYMENTS("Pagos", Icons.Default.CreditCard, AdminRoutes.PAYMENT_PANEL)
}

@Composable
fun AdminBottomNavigationBar(
    currentTab: AdminTab,
    onTabSelected: (AdminTab) -> Unit
) {
    NavigationBar(
        containerColor = AdminSurface,
        tonalElevation = 8.dp
    ) {
        AdminTab.entries.forEach { tab ->
            val isSelected = currentTab == tab
            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabSelected(tab) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.title
                    )
                },
                label = {
                    Text(
                        text = tab.title,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = AdminGreen,
                    selectedTextColor = AdminGreen,
                    indicatorColor = AdminBorder,
                    unselectedIconColor = AdminTextMuted,
                    unselectedTextColor = AdminTextMuted
                )
            )
        }
    }
}
