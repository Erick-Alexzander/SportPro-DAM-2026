package devs.grupo5.sportpro.data.repository

import devs.grupo5.sportpro.data.model.AiSummary
import devs.grupo5.sportpro.data.model.Match
import devs.grupo5.sportpro.data.model.MatchEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayerMatchSnapshot(
    val teamName: String = "SportPro",
    val matches: List<Match> = emptyList()
)

interface MatchRepository {
    val matches: StateFlow<List<Match>>
    val syncError: StateFlow<String?>
    fun getMatchById(id: String): Match?
    suspend fun addMatch(match: Match): Result<Unit>
    suspend fun updateMatch(match: Match): Result<Unit>
    suspend fun addMatchEvent(matchId: String, event: MatchEvent): Result<Match?>
    suspend fun updateMatchScore(matchId: String, homeScore: Int, awayScore: Int): Result<Unit>
    suspend fun startMatch(matchId: String): Result<Match?>
    suspend fun toggleMatchPause(matchId: String): Result<Unit>
    suspend fun updateMatchMinute(matchId: String, minute: Int): Result<Unit>
    suspend fun finishMatch(matchId: String): Result<Match?>
    suspend fun generateAiSummary(matchId: String): Result<AiSummary>
    suspend fun updateAiSummary(matchId: String, aiSummary: AiSummary): Result<Unit>
    suspend fun approveAiSummary(matchId: String): Result<Unit>
    suspend fun getPlayerMatchSnapshot(): Result<PlayerMatchSnapshot>
}

class MockMatchRepository private constructor() : MatchRepository {

    private val sampleEventsLive = listOf(
        MatchEvent(
            id = "e1",
            matchId = "m1",
            minute = 8,
            eventType = "Gol",
            icon = "⚽",
            player = "Rival #10",
            team = "Visitante",
            status = "Local",
            detail = "Gol de tiro libre"
        ),
        MatchEvent(
            id = "e2",
            matchId = "m1",
            minute = 22,
            eventType = "Gol",
            icon = "⚽",
            player = "Carlos Mendoza",
            team = "Local",
            status = "Corregido",
            detail = "Revisión VAR confirmada"
        ),
        MatchEvent(
            id = "e3",
            matchId = "m1",
            minute = 35,
            eventType = "T. Amarilla",
            icon = "🟨",
            player = "Sebastián Torres",
            team = "Local",
            status = "Local",
            detail = "Falta táctica"
        ),
        MatchEvent(
            id = "e4",
            matchId = "m1",
            minute = 55,
            eventType = "Gol",
            icon = "⚽",
            player = "Felipe Muñoz",
            team = "Local",
            status = "Local",
            detail = "Remate cruzado al ángulo"
        ),
        MatchEvent(
            id = "e5",
            matchId = "m1",
            minute = 62,
            eventType = "Cambio",
            icon = "🔄",
            player = "Diego Herrera",
            team = "Local",
            status = "Local",
            detail = "Sale: Diego Herrera / Entra: Gabriel Ruíz"
        )
    )

    private val sampleEventsFinished = listOf(
        MatchEvent(
            id = "e10",
            matchId = "m4",
            minute = 8,
            eventType = "Gol",
            icon = "⚽",
            player = "Rival #10",
            team = "Local",
            status = "Local",
            detail = "Aprovecha rebote en el área"
        ),
        MatchEvent(
            id = "e11",
            matchId = "m4",
            minute = 22,
            eventType = "Gol",
            icon = "⚽",
            player = "Carlos Mendoza",
            team = "Visitante",
            status = "Corregido",
            detail = "Anotación otorgada tras revisión"
        ),
        MatchEvent(
            id = "e12",
            matchId = "m4",
            minute = 55,
            eventType = "Gol",
            icon = "⚽",
            player = "Felipe Muñoz",
            team = "Visitante",
            status = "Visitante",
            detail = "Cabezazo tras córner"
        ),
        MatchEvent(
            id = "e13",
            matchId = "m4",
            minute = 78,
            eventType = "Gol",
            icon = "⚽",
            player = "Carlos Mendoza",
            team = "Visitante",
            status = "Visitante",
            detail = "Contraataque letal"
        ),
        MatchEvent(
            id = "e14",
            matchId = "m4",
            minute = 82,
            eventType = "T. Roja",
            icon = "🟥",
            player = "Rival #4",
            team = "Local",
            status = "Anulado",
            detail = "Tarjeta anulada por posición adelantada previa"
        )
    )

    private val initialSummaryFinished = AiSummary(
        introduction = "¡Buenas tardes, amigos del deporte! Desde el Estadio Bicentenario, Atlético Nacional y SportPro regalaron un encuentro de categoría Primera que terminó con el marcador 1 - 3. Un duelo que mantuvo a todos al borde del asiento.",
        development = "¡Qué partido, señoras y señores! Repasamos las acciones más calientes del encuentro, de la más reciente a la más antigua: A los 82', el árbitro no dudó y expulsó a Rival #4, de Atlético Nacional, con tarjeta roja (Tarjeta anulada por posición adelantada previa). La jugada quedó anulada por el árbitro. ¡Gol! Al minuto 78, Carlos Mendoza, de SportPro, hizo estallar la tribuna con una anotación (Contraataque letal). ¡Gol! Al minuto 55, Felipe Muñoz, de SportPro, hizo estallar la tribuna con una anotación. ¡Gol! Al minuto 22, Carlos Mendoza, de SportPro, hizo estallar la tribuna con una anotación. La acción fue corregida en la planilla. ¡Gol! Al minuto 8, Rival #10, de Atlético Nacional, hizo estallar la tribuna con una anotación (Gol de tiro libre). El árbitro repartió tarjetas a Rival #4. Hubo 1 acción(es) anulada(s) que quedaron en la polémica.",
        highlights = "• 78' ¡Gol de Carlos Mendoza! Locura total en la tribuna de SportPro.\n• 55' ¡Gol de Felipe Muñoz! Locura total en la tribuna de SportPro.\n• 22' ¡Gol de Carlos Mendoza! Locura total en la tribuna de SportPro.\n• 8' ¡Gol de Rival #10! Locura total en la tribuna de Atlético Nacional.\n• 82' El árbitro anuló la acción de Rival #4 (T. Roja): la polémica se hizo sentir.",
        analysisNote = "Este resumen fue generado exclusivamente con los eventos registrados durante el partido.",
        isApproved = false
    )

    private val initialMatches = listOf(
        Match(
            id = "m1",
            teamId = "t1",
            rival = "Club Deportivo Norte",
            date = "Hoy",
            time = "20:00",
            stadium = "Estadio Municipal",
            category = "Primera",
            status = "En vivo",
            isHome = true,
            homeScore = 2,
            awayScore = 1,
            currentMinute = 68,
            isPaused = false,
            events = sampleEventsLive
        ),
        Match(
            id = "m2",
            teamId = "t2",
            rival = "Academia Los Andes",
            date = "Sábado, 11:00",
            time = "11:00",
            stadium = "Cancha Central SportPro",
            category = "Sub-15",
            status = "Programado",
            isHome = true
        ),
        Match(
            id = "m3",
            teamId = "t3",
            rival = "Deportivo Juventud",
            date = "Domingo, 10:00",
            time = "10:00",
            stadium = "Complejo Deportivo Sur",
            category = "Sub-10",
            status = "Programado",
            isHome = false
        ),
        Match(
            id = "m4",
            teamId = "t1",
            rival = "Atlético Nacional",
            date = "24 Feb 2025",
            time = "19:00",
            stadium = "Estadio Bicentenario",
            category = "Primera",
            status = "Finalizado",
            isHome = false,
            homeScore = 1,
            awayScore = 3,
            currentMinute = 90,
            events = sampleEventsFinished,
            aiSummary = initialSummaryFinished
        )
    )

    private val _matches = MutableStateFlow(initialMatches)
    override val matches: StateFlow<List<Match>> = _matches.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    override val syncError: StateFlow<String?> = _syncError.asStateFlow()

    override fun getMatchById(id: String): Match? {
        return _matches.value.find { it.id == id }
    }

    override suspend fun addMatch(match: Match): Result<Unit> {
        val newMatch = if (match.id.isEmpty()) {
            match.copy(id = "m_${System.currentTimeMillis()}")
        } else {
            match
        }
        _matches.value = _matches.value + newMatch
        return Result.success(Unit)
    }

    override suspend fun updateMatch(match: Match): Result<Unit> {
        _matches.value = _matches.value.map {
            if (it.id == match.id) match else it
        }
        return Result.success(Unit)
    }

    override suspend fun addMatchEvent(matchId: String, event: MatchEvent): Result<Match?> {
        var updatedMatch: Match? = null
        _matches.value = _matches.value.map { match ->
            if (match.id == matchId) {
                val newEvent = if (event.id.isEmpty()) event.copy(id = "e_${System.currentTimeMillis()}") else event
                val updatedEvents = match.events + newEvent
                
                // Update score if event is Gol
                var newHomeScore = match.homeScore ?: 0
                var newAwayScore = match.awayScore ?: 0
                if (event.eventType.equals("Gol", ignoreCase = true)) {
                    if (event.team == "Local" || (match.isHome && event.team == "SportPro (Local)")) {
                        newHomeScore += 1
                    } else {
                        newAwayScore += 1
                    }
                }

                val m = match.copy(
                    events = updatedEvents,
                    homeScore = newHomeScore,
                    awayScore = newAwayScore
                )
                updatedMatch = m
                m
            } else match
        }
        return Result.success(updatedMatch)
    }

    override suspend fun updateMatchScore(matchId: String, homeScore: Int, awayScore: Int): Result<Unit> {
        _matches.value = _matches.value.map { match ->
            if (match.id == matchId) match.copy(homeScore = homeScore, awayScore = awayScore) else match
        }
        return Result.success(Unit)
    }

    override suspend fun startMatch(matchId: String): Result<Match?> {
        var updated: Match? = null
        _matches.value = _matches.value.map { match ->
            if (match.id == matchId) {
                val m = match.copy(status = "En vivo")
                updated = m
                m
            } else match
        }
        return Result.success(updated)
    }

    override suspend fun toggleMatchPause(matchId: String): Result<Unit> {
        _matches.value = _matches.value.map { match ->
            if (match.id == matchId) match.copy(isPaused = !match.isPaused) else match
        }
        return Result.success(Unit)
    }

    override suspend fun updateMatchMinute(matchId: String, minute: Int): Result<Unit> {
        _matches.value = _matches.value.map { match ->
            if (match.id == matchId) match.copy(currentMinute = minute) else match
        }
        return Result.success(Unit)
    }

    override suspend fun finishMatch(matchId: String): Result<Match?> {
        var updated: Match? = null
        _matches.value = _matches.value.map { match ->
            if (match.id == matchId) {
                val m = match.copy(status = "Finalizado")
                updated = m
                m
            } else match
        }
        return Result.success(updated)
    }

    override suspend fun generateAiSummary(matchId: String): Result<AiSummary> {
        val match = getMatchById(matchId)
        val homeTeam = if (match?.isHome == true) "SportPro" else match?.rival ?: "Local"
        val awayTeam = if (match?.isHome == true) match.rival else "SportPro"
        val scoreText = "${match?.homeScore ?: 0} - ${match?.awayScore ?: 0}"
        val stadiumText = match?.stadium?.takeIf { it.isNotBlank() } ?: "el escenario del encuentro"

        if (match == null || match.events.isEmpty()) {
            val emptySummary = AiSummary(
                introduction = "¡Buenas tardes, amigos del deporte! Desde $stadiumText, $homeTeam y $awayTeam se midieron en un partido de categoría ${match?.category ?: "Primera"} que terminó con el marcador $scoreText.",
                development = "El encuentro no dejó incidencias registradas en la planilla: no hubo goles ni acciones de peligro que contar, aunque ambos equipos dejaron todo sobre el césped.",
                highlights = "• Sin incidencias registradas en la planilla.",
                analysisNote = "Este resumen fue generado exclusivamente con los eventos registrados durante el partido.",
                isApproved = false
            )
            updateAiSummary(matchId, emptySummary)
            return Result.success(emptySummary)
        }

        val eventsDesc = match.events.sortedByDescending { it.minute }
        val validEvents = eventsDesc.filter { !it.status.equals("Anulado", ignoreCase = true) }
        val goals = validEvents.filter { it.eventType.equals("Gol", ignoreCase = true) }
        val cards = validEvents.filter { it.eventType.contains("T.", ignoreCase = true) || it.eventType.contains("Tarjeta", ignoreCase = true) }
        val subs = validEvents.filter { it.eventType.equals("Cambio", ignoreCase = true) }
        val annulledEvents = eventsDesc.filter { it.status.equals("Anulado", ignoreCase = true) }

        fun teamName(team: String): String = when {
            team.equals("Local", ignoreCase = true) -> homeTeam
            team.equals("Visitante", ignoreCase = true) -> awayTeam
            else -> team
        }

        fun narrateEvent(ev: MatchEvent): String {
            val player = ev.player.ifBlank { "un jugador" }
            val team = teamName(ev.team)
            val detail = if (ev.detail.isNotBlank()) " (${ev.detail})" else ""
            val status = when {
                ev.status.equals("Anulado", ignoreCase = true) -> " La jugada quedó anulada por el árbitro."
                ev.status.equals("Corregido", ignoreCase = true) -> " La acción fue corregida en la planilla."
                else -> ""
            }
            val narration = when {
                ev.eventType.equals("Gol", ignoreCase = true) ->
                    "¡Gol! Al minuto ${ev.minute}, $player, de $team, hizo estallar la tribuna con una anotación$detail."
                ev.eventType.contains("Roja", ignoreCase = true) ->
                    "A los ${ev.minute}', el árbitro no dudó y expulsó a $player, de $team, con tarjeta roja$detail."
                ev.eventType.contains("Amarilla", ignoreCase = true) || ev.eventType.contains("T.", ignoreCase = true) ->
                    "A los ${ev.minute}', $player, de $team, vio la tarjeta amarilla tras una infracción$detail."
                ev.eventType.equals("Cambio", ignoreCase = true) ->
                    "A los ${ev.minute}', el banquillo movió ficha: ingresó $player para $team$detail."
                ev.eventType.equals("Penal", ignoreCase = true) ->
                    "A los ${ev.minute}', se sancionó penal a favor de $team, con $player como protagonista$detail."
                ev.eventType.equals("Córner", ignoreCase = true) ->
                    "A los ${ev.minute}', $team generó peligro con un tiro de esquina$detail."
                ev.eventType.equals("Fuera de juego", ignoreCase = true) ->
                    "A los ${ev.minute}', el juez de línea levantó la bandera y anuló la jugada por fuera de juego de $team$detail."
                ev.eventType.equals("Falta", ignoreCase = true) ->
                    "A los ${ev.minute}', el árbitro cobró falta contra $player, de $team$detail."
                else ->
                    "A los ${ev.minute}', $player, de $team, protagonizó una acción de ${ev.eventType.lowercase()}$detail."
            }
            return narration + status
        }

        val eventsNarration = eventsDesc.joinToString(" ") { narrateEvent(it) }

        val developmentText = buildString {
            append("¡Qué partido, señoras y señores! Repasamos las acciones más calientes del encuentro, de la más reciente a la más antigua: ")
            append(eventsNarration)
            if (goals.isEmpty()) {
                append(" No hubo goles, pero sí mucha intensidad y entrega en cada jugada.")
            }
            if (cards.isNotEmpty()) {
                append(" El árbitro repartió tarjetas a ${cards.joinToString(", ") { it.player.ifBlank { "un jugador" } }}.")
            }
            if (subs.isNotEmpty()) {
                append(" Los entrenadores movieron sus banquillos con ${subs.size} cambio(s).")
            }
            if (annulledEvents.isNotEmpty()) {
                append(" Hubo ${annulledEvents.size} acción(es) anulada(s) que quedaron en la polémica.")
            }
        }

        val highlightsList = mutableListOf<String>()
        goals.forEach { g ->
            highlightsList.add("• ${g.minute}' ¡Gol de ${g.player.ifBlank { "un jugador" }}! Locura total en la tribuna de ${teamName(g.team)}.")
        }
        cards.forEach { c ->
            highlightsList.add("• ${c.minute}' ${c.eventType} para ${c.player.ifBlank { "un jugador" }}, de ${teamName(c.team)}: momento caliente del partido.")
        }
        annulledEvents.forEach { a ->
            highlightsList.add("• ${a.minute}' El árbitro anuló la acción de ${a.player.ifBlank { "un jugador" }} (${a.eventType}): la polémica se hizo sentir.")
        }
        if (highlightsList.isEmpty()) {
            highlightsList.add("• Partido sin incidencias destacadas, pero con mucha garra sobre el césped.")
        }

        val generated = AiSummary(
            introduction = "¡Buenas tardes, amigos del deporte! Desde $stadiumText, $homeTeam y $awayTeam regalaron un encuentro de categoría ${match.category} que terminó con el marcador $scoreText. Un duelo que mantuvo a todos al borde del asiento.",
            development = developmentText,
            highlights = highlightsList.joinToString("\n"),
            analysisNote = "Este resumen fue generado exclusivamente con los eventos registrados durante el partido.",
            isApproved = false
        )

        updateAiSummary(matchId, generated)
        return Result.success(generated)
    }

    override suspend fun updateAiSummary(matchId: String, aiSummary: AiSummary): Result<Unit> {
        _matches.value = _matches.value.map { match ->
            if (match.id == matchId) match.copy(aiSummary = aiSummary) else match
        }
        return Result.success(Unit)
    }

    override suspend fun approveAiSummary(matchId: String): Result<Unit> {
        _matches.value = _matches.value.map { match ->
            if (match.id == matchId) {
                val currentSummary = match.aiSummary ?: generateAiSummary(matchId).getOrNull()
                if (currentSummary != null) {
                    match.copy(aiSummary = currentSummary.copy(isApproved = true))
                } else match
            } else match
        }
        return Result.success(Unit)
    }

    override suspend fun getPlayerMatchSnapshot(): Result<PlayerMatchSnapshot> {
        return Result.success(
            PlayerMatchSnapshot(
                teamName = "SportPro",
                matches = _matches.value
            )
        )
    }

    companion object {
        val instance: MockMatchRepository by lazy { MockMatchRepository() }
    }
}
