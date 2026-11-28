package devs.grupo5.sportpro.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import devs.grupo5.sportpro.data.model.AiSummary
import devs.grupo5.sportpro.data.model.Match
import devs.grupo5.sportpro.data.model.MatchEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

class FirebaseMatchRepository private constructor() : MatchRepository {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private val _matches = MutableStateFlow<List<Match>>(emptyList())
    override val matches: StateFlow<List<Match>> = _matches.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    override val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private var matchesListener: ListenerRegistration? = null

    init {
        auth.addAuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user != null) {
                startListening()
            } else {
                stopListening()
                _matches.value = emptyList()
            }
        }
    }

    private fun startListening() {
        matchesListener?.remove()
        // El calendario es de la academia completa, no solo del entrenador que inició sesión.
        matchesListener = firestore.collection("matches")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    _syncError.value = error.message
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    _syncError.value = null
                    _matches.value = snapshot.toMatchList()
                }
            }
    }

    private fun com.google.firebase.firestore.QuerySnapshot.toMatchList(): List<Match> =
        documents.mapNotNull { doc ->
            try {
                doc.toObject(Match::class.java)?.copy(id = doc.id)
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo leer el partido ${doc.id}", e)
                null
            }
        }

    private fun stopListening() {
        matchesListener?.remove()
        matchesListener = null
        _syncError.value = null
    }

    override fun getMatchById(id: String): Match? {
        return _matches.value.find { it.id == id }
    }

    override suspend fun addMatch(match: Match): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Usuario no autenticado"))

        return try {
            val docRef = firestore.collection("matches").document()

            // Validación de pre-requisitos de integridad
            val teamSnapshot = firestore.collection("teams").document(match.teamId).get().await()
            if (!teamSnapshot.exists()) {
                throw Exception("El equipo no existe")
            }
            if (teamSnapshot.getString("ownerUid") != uid) {
                throw Exception("No tienes permisos para usar este equipo")
            }

            val finalMatch = match.copy(
                id = docRef.id,
                ownerUid = uid
            )

            Log.d("MatchRepository", "Intentando guardar partido. ID=${finalMatch.id}, ownerUid=${finalMatch.ownerUid}, teamId=${finalMatch.teamId}, isHome=${finalMatch.isHome}, status=${finalMatch.status}")

            docRef.set(finalMatch).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateMatch(match: Match): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Usuario no autenticado"))

        return try {
            val docRef = firestore.collection("matches").document(match.id)
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                if (!snapshot.exists()) {
                    throw Exception("El partido no existe")
                }
                if (snapshot.getString("ownerUid") != uid) {
                    throw Exception("No tienes permisos para modificar este partido")
                }

                transaction.set(docRef, match)
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addMatchEvent(matchId: String, event: MatchEvent): Result<Match?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Usuario no autenticado"))

        return try {
            var updatedMatch: Match? = null
            val docRef = firestore.collection("matches").document(matchId)

            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                if (!snapshot.exists()) {
                    throw Exception("El partido no existe")
                }
                if (snapshot.getString("ownerUid") != uid) {
                    throw Exception("No tienes permisos para modificar este partido")
                }

                val currentMatch = snapshot.toObject(Match::class.java) ?: throw Exception("Datos inválidos")
                if (currentMatch.status == "Finalizado") {
                    throw Exception("El partido ya está finalizado. No admite más eventos.")
                }

                // Evitamos procesar eventos duplicados mediante un ID estable
                val newEvent = if (event.id.isEmpty()) event.copy(id = "e_${System.currentTimeMillis()}") else event
                if (currentMatch.events.any { it.id == newEvent.id }) {
                    updatedMatch = currentMatch
                    return@runTransaction
                }

                val updatedEvents = currentMatch.events + newEvent

                // Evaluar cambios en marcador de forma atómica
                var newHomeScore = currentMatch.homeScore ?: 0
                var newAwayScore = currentMatch.awayScore ?: 0

                if (newEvent.eventType.equals("Gol", ignoreCase = true)) {
                    if (newEvent.team == "Local" || (currentMatch.isHome && newEvent.team == "SportPro (Local)")) {
                        newHomeScore += 1
                    } else {
                        newAwayScore += 1
                    }
                }

                // Generamos la versión final atómica
                val nextMatchState = currentMatch.copy(
                    events = updatedEvents,
                    homeScore = newHomeScore,
                    awayScore = newAwayScore
                )

                transaction.update(docRef, mapOf(
                    "events" to nextMatchState.events,
                    "homeScore" to nextMatchState.homeScore,
                    "awayScore" to nextMatchState.awayScore
                ))

                updatedMatch = nextMatchState
            }.await()
            Result.success(updatedMatch)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateMatchScore(matchId: String, homeScore: Int, awayScore: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Usuario no autenticado"))
        return try {
            val docRef = firestore.collection("matches").document(matchId)
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                if (snapshot.exists() && snapshot.getString("ownerUid") == uid) {
                    transaction.update(docRef, mapOf(
                        "homeScore" to homeScore,
                        "awayScore" to awayScore
                    ))
                } else {
                    throw Exception("No autorizado")
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun startMatch(matchId: String): Result<Match?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Usuario no autenticado"))
        return try {
            var updated: Match? = null
            val docRef = firestore.collection("matches").document(matchId)
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                if (snapshot.exists() && snapshot.getString("ownerUid") == uid) {
                    val status = snapshot.getString("status")
                    if (status != "Programado") {
                        throw Exception("El partido no está programado.")
                    }
                    transaction.update(docRef, "status", "En vivo")
                    val currentMatch = snapshot.toObject(Match::class.java)
                    updated = currentMatch?.copy(status = "En vivo")
                } else {
                    throw Exception("No autorizado")
                }
            }.await()
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun toggleMatchPause(matchId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Usuario no autenticado"))
        return try {
            val docRef = firestore.collection("matches").document(matchId)
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                if (snapshot.exists() && snapshot.getString("ownerUid") == uid) {
                    val currentPause = snapshot.getBoolean("isPaused") ?: false
                    transaction.update(docRef, "isPaused", !currentPause)
                } else {
                    throw Exception("No autorizado")
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateMatchMinute(matchId: String, minute: Int): Result<Unit> {
        // PRECAUCIÓN DE SEGURIDAD: Llamadas masivas cada segundo/minuto pueden consumir la cuota
        val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Usuario no autenticado"))
        return try {
            val docRef = firestore.collection("matches").document(matchId)
            docRef.update("currentMinute", minute).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun finishMatch(matchId: String): Result<Match?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Usuario no autenticado"))
        return try {
            var updated: Match? = null
            val docRef = firestore.collection("matches").document(matchId)
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                if (snapshot.exists() && snapshot.getString("ownerUid") == uid) {
                    transaction.update(docRef, "status", "Finalizado")
                    val currentMatch = snapshot.toObject(Match::class.java)
                    updated = currentMatch?.copy(status = "Finalizado")
                } else {
                    throw Exception("No autorizado")
                }
            }.await()
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun generateAiSummary(matchId: String): Result<AiSummary> {
        // En esta etapa mantenemos la logica Mock ficticia pero adaptada a suspensión
        // para no romper la compatibilidad actual de generación de reporte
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
        val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Usuario no autenticado"))
        return try {
            val docRef = firestore.collection("matches").document(matchId)
            docRef.update("aiSummary", aiSummary).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun approveAiSummary(matchId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Usuario no autenticado"))
        return try {
            val docRef = firestore.collection("matches").document(matchId)
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                if (snapshot.exists() && snapshot.getString("ownerUid") == uid) {
                    val currentMatch = snapshot.toObject(Match::class.java)
                    if (currentMatch?.aiSummary != null) {
                        transaction.update(docRef, "aiSummary.isApproved", true)
                    }
                } else {
                    throw Exception("No autorizado")
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getPlayerMatchSnapshot(): Result<PlayerMatchSnapshot> {
        val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Usuario no autenticado"))
        return try {
            // 1) Resolver la ficha del jugador por cualquiera de las tres vínculos que usa la app.
            var playerId = try {
                firestore.collection("userPlayerLinks").document(uid).get().await().getString("playerId")
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo leer userPlayerLinks/$uid", e)
                null
            }

            if (playerId.isNullOrBlank()) {
                playerId = try {
                    firestore.collection("players")
                        .whereEqualTo("linkedAuthId", uid)
                        .limit(1)
                        .get()
                        .await()
                        .documents
                        .firstOrNull()
                        ?.id
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo buscar players por linkedAuthId", e)
                    null
                }
            }

            // 2) Resolver el equipo: ficha vinculada o el guardado en el propio perfil.
            var teamId = if (!playerId.isNullOrBlank()) {
                try {
                    firestore.collection("players").document(playerId).get().await().getString("teamId")
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo leer players/$playerId", e)
                    null
                }
            } else {
                null
            }

            if (teamId.isNullOrBlank()) {
                teamId = try {
                    firestore.collection("users").document(uid).get().await()
                        .data?.get("playerProfile").let { it as? Map<*, *> }?.get("teamId") as? String
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo leer playerProfile.teamId", e)
                    null
                }
            }

            var teamName = "Academia SportPro"
            var teamMatches = emptyList<Match>()

            if (!teamId.isNullOrBlank()) {
                teamName = try {
                    firestore.collection("teams").document(teamId).get().await()
                        .getString("name")?.takeIf { it.isNotBlank() } ?: teamName
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo leer teams/$teamId", e)
                    teamName
                }

                teamMatches = try {
                    firestore.collection("matches")
                        .whereEqualTo("teamId", teamId)
                        .get()
                        .await()
                        .toMatchList()
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudieron leer los partidos del equipo $teamId", e)
                    emptyList()
                }
            }

            // Si el equipo del usuario no tiene partidos (caso habitual en los datos actuales),
            // mostramos el calendario completo para que la sección no quede vacía.
            if (teamMatches.isEmpty()) {
                val allMatches = firestore.collection("matches").get().await().toMatchList()
                return Result.success(
                    PlayerMatchSnapshot(teamName = "Academia SportPro", matches = allMatches)
                )
            }

            Result.success(PlayerMatchSnapshot(teamName = teamName, matches = teamMatches))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "FirebaseMatchRepository"
        val instance: FirebaseMatchRepository by lazy { FirebaseMatchRepository() }
    }
}
