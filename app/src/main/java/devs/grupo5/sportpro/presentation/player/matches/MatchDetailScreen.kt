package devs.grupo5.sportpro.presentation.player.matches

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import devs.grupo5.sportpro.data.model.AiSummary
import devs.grupo5.sportpro.data.model.Match
import devs.grupo5.sportpro.data.model.MatchEvent
import devs.grupo5.sportpro.presentation.player.components.PlayerBottomNavigationBar
import devs.grupo5.sportpro.presentation.player.components.PlayerTab
import devs.grupo5.sportpro.presentation.player.theme.PlayerBackground
import devs.grupo5.sportpro.presentation.player.theme.PlayerBlue
import devs.grupo5.sportpro.presentation.player.theme.PlayerBlueBorder
import devs.grupo5.sportpro.presentation.player.theme.PlayerBlueLight
import devs.grupo5.sportpro.presentation.player.theme.PlayerBorder
import devs.grupo5.sportpro.presentation.player.theme.PlayerGreenContainer
import devs.grupo5.sportpro.presentation.player.theme.PlayerNeonGreen
import devs.grupo5.sportpro.presentation.player.theme.PlayerSurface
import devs.grupo5.sportpro.presentation.player.theme.PlayerTextMuted
import devs.grupo5.sportpro.presentation.player.theme.PlayerTextPrimary
import devs.grupo5.sportpro.presentation.player.theme.PlayerTextSecondary
import devs.grupo5.sportpro.presentation.player.theme.PlayerWarning
import devs.grupo5.sportpro.presentation.player.theme.SportProPlayerTheme

private data class EventTag(val label: String, val kind: TagKind)

private enum class TagKind { LOCAL, AWAY, PENDING }

@Composable
fun MatchDetailScreen(
    matchId: String = "",
    onBackClick: () -> Unit = {},
    onTabSelected: (PlayerTab) -> Unit = {},
    viewModel: PlayerMatchesViewModel = viewModel()
) {
    val matches by viewModel.matches.collectAsState()
    val teamName by viewModel.teamName.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    val match = matches.find { it.id == matchId }

    SportProPlayerTheme {
        Scaffold(
            containerColor = PlayerBackground,
            bottomBar = {
                PlayerBottomNavigationBar(
                    currentTab = PlayerTab.MATCHES,
                    onTabSelected = onTabSelected
                )
            }
        ) { innerPadding ->
            when {
                isLoading -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PlayerNeonGreen)
                }

                errorMessage != null -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = errorMessage ?: "No se pudo cargar el partido.",
                        color = PlayerTextMuted,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center
                    )
                }

                match == null -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Partido no encontrado.",
                        color = PlayerTextMuted,
                        fontSize = 15.sp
                    )
                }

                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        MatchDetailTopBar(status = match.status, onBackClick = onBackClick)
                    }

                    item {
                        ScoreboardCard(match = match, teamName = teamName)
                    }

                    item {
                        TimelineHeader()
                    }

                    if (match.events.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(PlayerSurface)
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Aún no hay eventos registrados para este partido.",
                                    color = PlayerTextMuted,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    } else {
                        val sortedEvents = match.events.sortedByDescending { it.minute }
                        items(
                            items = sortedEvents,
                            key = { it.id.ifBlank { "${it.minute}-${it.eventType}-${it.player}" } }
                        ) { event ->
                            TimelineEventRow(event = event, match = match)
                        }
                    }

                    match.aiSummary?.let { summary ->
                        item {
                            AiSummaryCard(summary = summary)
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchDetailTopBar(status: String, onBackClick: () -> Unit) {
    val title = when (status.lowercase()) {
        "en vivo" -> "Partido En Vivo"
        "finalizado" -> "Partido Finalizado"
        else -> "Detalle del Partido"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBackClick) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Volver",
                tint = PlayerTextPrimary
            )
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = PlayerTextPrimary
        )
        IconButton(onClick = {}) {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = "Acta del partido",
                tint = PlayerTextPrimary
            )
        }
    }
}

@Composable
private fun ScoreboardCard(match: Match, teamName: String) {
    val homeName = if (match.isHome) teamName else match.rival
    val awayName = if (match.isHome) match.rival else teamName
    val isLive = match.status.equals("En vivo", ignoreCase = true)
    val isFinished = match.status.equals("Finalizado", ignoreCase = true)
    val statusColor = if (isLive) PlayerNeonGreen else PlayerBlueLight
    val scoreText = if (match.homeScore != null && match.awayScore != null) {
        "${match.homeScore} - ${match.awayScore}"
    } else {
        "VS"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, PlayerNeonGreen.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = PlayerGreenContainer)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = match.status.uppercase(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = statusColor
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = when {
                        isLive -> "Min ${match.currentMinute}'"
                        isFinished -> "Final"
                        else -> match.time
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = PlayerTextPrimary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TeamColumn(
                    name = homeName,
                    role = "Local",
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = scoreText,
                    modifier = Modifier.padding(horizontal = 10.dp),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PlayerNeonGreen
                )

                TeamColumn(
                    name = awayName,
                    role = "Visitante",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = buildString {
                    if (isLive) append("Min ${match.currentMinute}' · ")
                    if (match.date.isNotBlank()) append("${match.date} · ")
                    if (match.time.isNotBlank()) append("${match.time} · ")
                    append(match.category)
                    if (match.stadium.isNotBlank()) append(" · ${match.stadium}")
                },
                modifier = Modifier.fillMaxWidth(),
                fontSize = 12.sp,
                color = PlayerTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TeamColumn(
    name: String,
    role: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = name,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = PlayerTextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "($role)",
            fontSize = 11.sp,
            color = PlayerTextSecondary
        )
    }
}

@Composable
private fun TimelineHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Cronología reciente",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = PlayerTextPrimary
        )
    }
}

@Composable
private fun TimelineEventRow(event: MatchEvent, match: Match) {
    val isHomeEvent = event.team.equals("Local", ignoreCase = true) == match.isHome
    val statusLabel = when {
        event.status.equals("Anulado", ignoreCase = true) -> "Anulado"
        event.status.equals("Corregido", ignoreCase = true) -> "Corregido"
        event.status.equals("Pendiente", ignoreCase = true) -> "Pendiente"
        else -> null
    }
    val subtitle = listOfNotNull(
        event.eventType.takeIf { it.isNotBlank() },
        event.detail.takeIf { it.isNotBlank() }
    ).joinToString(" · ")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, PlayerBorder, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = PlayerSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${event.minute}'",
                modifier = Modifier.width(40.dp),
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PlayerNeonGreen
            )

            Text(
                text = event.icon.ifBlank { "•" },
                fontSize = 18.sp
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.player.ifBlank { event.eventType },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = PlayerTextPrimary
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = PlayerTextMuted
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EventTagBadge(
                    tag = EventTag(
                        label = if (isHomeEvent) "Local" else "Vis.",
                        kind = if (isHomeEvent) TagKind.LOCAL else TagKind.AWAY
                    )
                )
                statusLabel?.let {
                    EventTagBadge(tag = EventTag(label = it, kind = TagKind.PENDING))
                }
            }
        }
    }
}

@Composable
private fun AiSummaryCard(summary: AiSummary) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, PlayerBorder, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = PlayerSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Resumen del partido",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = PlayerNeonGreen
            )

            if (summary.introduction.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = summary.introduction,
                    fontSize = 13.sp,
                    color = PlayerTextPrimary,
                    lineHeight = 19.sp
                )
            }

            if (summary.development.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = summary.development,
                    fontSize = 13.sp,
                    color = PlayerTextSecondary,
                    lineHeight = 19.sp
                )
            }

            if (summary.highlights.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = summary.highlights,
                    fontSize = 13.sp,
                    color = PlayerTextPrimary,
                    lineHeight = 19.sp
                )
            }
        }
    }
}

@Composable
private fun EventTagBadge(tag: EventTag) {
    val (background, border, textColor) = when (tag.kind) {
        TagKind.LOCAL -> Triple(
            PlayerGreenContainer,
            PlayerNeonGreen.copy(alpha = 0.5f),
            PlayerNeonGreen
        )

        TagKind.AWAY -> Triple(
            PlayerBlue,
            PlayerBlueBorder,
            PlayerBlueLight
        )

        TagKind.PENDING -> Triple(
            PlayerWarning.copy(alpha = 0.16f),
            PlayerWarning.copy(alpha = 0.5f),
            PlayerWarning
        )
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = tag.label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}
