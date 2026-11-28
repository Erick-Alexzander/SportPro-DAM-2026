package devs.grupo5.sportpro.presentation.admin.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import devs.grupo5.sportpro.presentation.admin.theme.AdminBackground
import devs.grupo5.sportpro.presentation.admin.theme.AdminBlue
import devs.grupo5.sportpro.presentation.admin.theme.AdminBorder
import devs.grupo5.sportpro.presentation.admin.theme.AdminDanger
import devs.grupo5.sportpro.presentation.admin.theme.AdminGreen
import devs.grupo5.sportpro.presentation.admin.theme.AdminGreenContainer
import devs.grupo5.sportpro.presentation.admin.theme.AdminSurface
import devs.grupo5.sportpro.presentation.admin.theme.AdminSurfaceVariant
import devs.grupo5.sportpro.presentation.admin.theme.AdminTextMuted
import devs.grupo5.sportpro.presentation.admin.theme.AdminTextPrimary
import devs.grupo5.sportpro.presentation.admin.theme.AdminTextSecondary
import devs.grupo5.sportpro.presentation.admin.theme.AdminWarning
import devs.grupo5.sportpro.presentation.admin.theme.SportProAdminTheme

/**
 * Pantalla de inicio del administrador: resumen de la academia, accesos a los
 * paneles de moderación y pagos, y actividad reciente.
 */
@Composable
fun AdminHomeScreen(
    adminName: String = "Administrador",
    onLogoutClick: () -> Unit = {},
    onModerationClick: () -> Unit = {},
    onPaymentsClick: () -> Unit = {},
    viewModel: AdminDashboardViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    AdminHomeContent(
        uiState = uiState,
        adminName = adminName,
        onLogoutClick = onLogoutClick,
        onModerationClick = onModerationClick,
        onPaymentsClick = onPaymentsClick,
        onRefreshClick = { viewModel.refresh() }
    )
}

@Composable
private fun AdminHomeContent(
    uiState: AdminDashboardUiState,
    adminName: String,
    onLogoutClick: () -> Unit,
    onModerationClick: () -> Unit,
    onPaymentsClick: () -> Unit,
    onRefreshClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AdminBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            AdminHomeHeader(
                adminName = adminName,
                trainers = if (uiState.usersCountsLoaded) uiState.registeredTrainers else null,
                onLogoutClick = onLogoutClick,
                onRefreshClick = onRefreshClick
            )
        }

        if (uiState.minorPriorityReports > 0) {
            item {
                MinorProtectionBanner(
                    count = uiState.minorPriorityReports,
                    onClick = onModerationClick
                )
            }
        }

        uiState.errorMessage?.let { message ->
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, AdminWarning.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                    colors = CardDefaults.cardColors(containerColor = AdminSurface)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = AdminWarning,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Algunos datos no están disponibles: $message",
                            color = AdminTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        item { SectionTitle("Resumen de la academia") }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminMetricCard(
                    value = if (uiState.isLoading) "…" else uiState.pendingReports.toString(),
                    label = "Reportes pendientes",
                    icon = Icons.Default.ReportProblem,
                    accent = if (uiState.pendingReports > 0) AdminWarning else AdminGreen,
                    modifier = Modifier.weight(1f)
                )
                AdminMetricCard(
                    value = if (uiState.isLoading) "…" else uiState.inReviewReports.toString(),
                    label = "En revisión",
                    icon = Icons.Default.Visibility,
                    accent = AdminBlue,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminMetricCard(
                    value = if (uiState.isLoading) "…" else uiState.pendingPayments.toString(),
                    label = "Pagos por verificar",
                    icon = Icons.Default.CreditCard,
                    accent = AdminWarning,
                    modifier = Modifier.weight(1f)
                )
                AdminMetricCard(
                    value = if (uiState.isLoading) "…" else uiState.paidGuardians.toString(),
                    label = "Pagos al día",
                    icon = Icons.Default.CheckCircle,
                    accent = AdminGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminMetricCard(
                    value = countValue(uiState.registeredPlayers, uiState.playersCountLoaded, uiState.isLoading),
                    label = "Jugadores",
                    icon = Icons.Default.SportsSoccer,
                    accent = AdminGreen,
                    modifier = Modifier.weight(1f)
                )
                AdminMetricCard(
                    value = countValue(uiState.registeredParents, uiState.usersCountsLoaded, uiState.isLoading),
                    label = "Apoderados",
                    icon = Icons.Default.Groups,
                    accent = AdminBlue,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item { SectionTitle("Accesos rápidos") }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminQuickAccessCard(
                    title = "Moderación",
                    description = "Revisa reportes y protege a los menores",
                    badge = if (uiState.pendingReports > 0) uiState.pendingReports.toString() else null,
                    icon = Icons.Default.Shield,
                    accent = AdminGreen,
                    onClick = onModerationClick,
                    modifier = Modifier.weight(1f)
                )
                AdminQuickAccessCard(
                    title = "Pagos",
                    description = "Mensualidad ${uiState.paymentPeriod}",
                    badge = if (uiState.pendingPayments > 0) uiState.pendingPayments.toString() else null,
                    icon = Icons.Default.CreditCard,
                    accent = AdminBlue,
                    onClick = onPaymentsClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item { SectionTitle("Actividad reciente") }

        if (uiState.recentActivity.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, AdminBorder, RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = AdminSurface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = AdminTextMuted,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.padding(top = 8.dp))
                        Text(
                            text = "Todavía no hay actividad reciente",
                            color = AdminTextSecondary,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "Las acciones de moderación aparecerán aquí.",
                            color = AdminTextMuted,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(uiState.recentActivity, key = { it.id }) { activity ->
                AdminActivityCard(activity = activity)
            }
        }

        item {
            Text(
                text = "SportPro · Academia de fútbol · ${uiState.actionsLast7Days} acciones de moderación esta semana",
                color = AdminTextMuted,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun AdminHomeHeader(
    adminName: String,
    trainers: Int?,
    onLogoutClick: () -> Unit,
    onRefreshClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, AdminBorder, RoundedCornerShape(18.dp)),
        colors = CardDefaults.cardColors(containerColor = AdminSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(AdminGreenContainer)
                    .border(1.dp, AdminGreen, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "AD",
                    color = AdminGreen,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SportPro Admin",
                    color = AdminGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Hola, $adminName",
                    color = AdminTextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (trainers != null && trainers > 0) {
                        "$trainers entrenadores en la academia"
                    } else {
                        "Panel de control de la academia"
                    },
                    color = AdminTextMuted,
                    fontSize = 11.sp
                )
            }
            IconButton(onClick = onRefreshClick) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Actualizar datos",
                    tint = AdminTextSecondary
                )
            }
            IconButton(onClick = onLogoutClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = "Cerrar sesión",
                    tint = AdminTextSecondary
                )
            }
        }
    }
}

@Composable
private fun MinorProtectionBanner(count: Int, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, AdminDanger.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = AdminDanger.copy(alpha = 0.09f))
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = AdminDanger,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Prioridad: protección de menores",
                    color = AdminDanger,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$count reporte(s) requieren atención inmediata",
                    color = AdminTextSecondary,
                    fontSize = 11.sp
                )
            }
            TextButton(
                onClick = onClick,
                colors = ButtonDefaults.textButtonColors(contentColor = AdminDanger)
            ) {
                Text("Revisar", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        color = AdminTextPrimary,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun AdminMetricCard(
    value: String,
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, AdminBorder, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = AdminSurface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    color = AdminTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.padding(top = 10.dp))
            Text(
                text = value,
                color = accent,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun AdminQuickAccessCard(
    title: String,
    description: String,
    badge: String?,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .heightIn(min = 118.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, AdminBorder, RoundedCornerShape(16.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = AdminSurface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AdminSurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    color = AdminTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (badge != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = badge,
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = description,
                color = AdminTextMuted,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminActivityCard(activity: AdminActivity) {
    val accent = if (activity.kind == AdminActivityKind.MODERATION) AdminBlue else AdminWarning
    val icon = if (activity.kind == AdminActivityKind.MODERATION) Icons.Default.Block else Icons.Default.ReportProblem

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, AdminBorder, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = AdminSurface)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activity.title,
                    color = AdminTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activity.detail,
                    color = AdminTextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = relativeTime(activity.timestamp),
                color = AdminTextMuted,
                fontSize = 10.sp
            )
        }
    }
}

private fun countValue(value: Int, loaded: Boolean, isLoading: Boolean): String = when {
    isLoading -> "…"
    !loaded -> "—"
    else -> value.toString()
}

private fun relativeTime(timestamp: Long): String {
    val minutes = (System.currentTimeMillis() - timestamp) / 60_000
    return when {
        minutes < 1 -> "Ahora"
        minutes < 60 -> "Hace ${minutes} min"
        minutes < 1_440 -> "Hace ${minutes / 60} h"
        else -> "Hace ${minutes / 1_440} d"
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D1117)
@Composable
private fun AdminHomeScreenPreview() {
    SportProAdminTheme {
        AdminHomeContent(
            uiState = AdminDashboardUiState(
                pendingReports = 5,
                inReviewReports = 2,
                minorPriorityReports = 1,
                actionsLast7Days = 9,
                registeredPlayers = 124,
                registeredTrainers = 6,
                registeredParents = 48,
                playersCountLoaded = true,
                usersCountsLoaded = true,
                paidGuardians = 41,
                pendingPayments = 7,
                recentActivity = listOf(
                    AdminActivity(
                        id = "1",
                        title = "Reporte: Acoso o insultos",
                        detail = "Publicación",
                        timestamp = System.currentTimeMillis() - 25 * 60_000,
                        kind = AdminActivityKind.REPORT
                    ),
                    AdminActivity(
                        id = "2",
                        title = "Contenido bloqueado",
                        detail = "Comentario",
                        timestamp = System.currentTimeMillis() - 3 * 60 * 60_000,
                        kind = AdminActivityKind.MODERATION
                    )
                ),
                isLoading = false
            ),
            adminName = "Ana Torres",
            onLogoutClick = {},
            onModerationClick = {},
            onPaymentsClick = {},
            onRefreshClick = {}
        )
    }
}
