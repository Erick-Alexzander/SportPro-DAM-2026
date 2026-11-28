package devs.grupo5.sportpro.presentation.admin.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import devs.grupo5.sportpro.data.model.ContentModerationStatus
import devs.grupo5.sportpro.data.model.PaymentStatus
import devs.grupo5.sportpro.data.model.ReportStatus
import devs.grupo5.sportpro.data.model.ReportTargetType
import devs.grupo5.sportpro.data.model.currentPaymentPeriod
import devs.grupo5.sportpro.data.repository.FirebasePaymentRepository
import devs.grupo5.sportpro.data.repository.MockReportRepository
import devs.grupo5.sportpro.data.repository.ReportRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

enum class AdminActivityKind { REPORT, MODERATION }

data class AdminActivity(
    val id: String,
    val title: String,
    val detail: String,
    val timestamp: Long,
    val kind: AdminActivityKind
)

data class AdminDashboardUiState(
    val pendingReports: Int = 0,
    val inReviewReports: Int = 0,
    val minorPriorityReports: Int = 0,
    val actionsLast7Days: Int = 0,
    val registeredPlayers: Int = 0,
    val registeredTrainers: Int = 0,
    val registeredParents: Int = 0,
    val playersCountLoaded: Boolean = false,
    val usersCountsLoaded: Boolean = false,
    val paidGuardians: Int = 0,
    val pendingPayments: Int = 0,
    val paymentPeriod: String = currentPaymentPeriod(),
    val recentActivity: List<AdminActivity> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

private data class ReportSnapshot(
    val pending: Int,
    val inReview: Int,
    val minorPriority: Int,
    val actionsLast7Days: Int,
    val recentActivity: List<AdminActivity>
)

/**
 * Estado del panel de control del administrador.
 *
 * Los reportes y las acciones de moderación se observan en tiempo real; los datos
 * de la academia (usuarios y mensualidades) se consultan una vez al abrir el panel.
 */
class AdminDashboardViewModel(
    private val reportRepository: ReportRepository = MockReportRepository.instance,
    private val paymentRepository: FirebasePaymentRepository = FirebasePaymentRepository.getInstance()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminDashboardUiState())
    val uiState: StateFlow<AdminDashboardUiState> = _uiState.asStateFlow()

    private val firestore = FirebaseFirestore.getInstance()

    init {
        viewModelScope.launch {
            combine(
                reportRepository.reports,
                reportRepository.moderationActions
            ) { reports, actions ->
                val weekAgoMillis = System.currentTimeMillis() - WEEK_IN_MILLIS

                val reportActivity = reports
                    .sortedByDescending { it.createdAt }
                    .take(2)
                    .map { report ->
                        AdminActivity(
                            id = "report_${report.id}",
                            title = "Reporte: ${report.reason.displayName}",
                            detail = if (report.minorProtectionFlag) {
                                "Protección de menores · ${targetLabel(report.targetType)}"
                            } else {
                                targetLabel(report.targetType)
                            },
                            timestamp = report.createdAt,
                            kind = AdminActivityKind.REPORT
                        )
                    }

                val actionActivity = actions
                    .sortedByDescending { it.date }
                    .take(3)
                    .map { action ->
                        val actionLabel = when (action.actionType) {
                            ContentModerationStatus.HIDDEN -> "Contenido ocultado"
                            ContentModerationStatus.BLOCKED -> "Contenido bloqueado"
                            ContentModerationStatus.VISIBLE -> "Contenido restaurado"
                        }
                        AdminActivity(
                            id = "action_${action.id}",
                            title = actionLabel,
                            detail = targetLabel(action.targetType),
                            timestamp = action.date,
                            kind = AdminActivityKind.MODERATION
                        )
                    }

                ReportSnapshot(
                    pending = reports.count { it.status == ReportStatus.PENDING },
                    inReview = reports.count { it.status == ReportStatus.IN_REVIEW },
                    minorPriority = reports.count {
                        it.minorProtectionFlag && it.status != ReportStatus.DISMISSED
                    },
                    actionsLast7Days = actions.count { it.date >= weekAgoMillis },
                    recentActivity = (reportActivity + actionActivity)
                        .sortedByDescending { it.timestamp }
                )
            }.collect { snapshot ->
                _uiState.update { state ->
                    state.copy(
                        pendingReports = snapshot.pending,
                        inReviewReports = snapshot.inReview,
                        minorPriorityReports = snapshot.minorPriority,
                        actionsLast7Days = snapshot.actionsLast7Days,
                        recentActivity = snapshot.recentActivity
                    )
                }
            }
        }

        loadAcademyData()
    }

    fun refresh() {
        loadAcademyData()
    }

    private fun loadAcademyData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            var players = 0
            var trainers = 0
            var parents = 0
            var playersLoaded = false
            var usersLoaded = false
            var error: String? = null

            try {
                // La plantilla de la academia vive en `players`; las cuentas de acceso,
                // cuando el menor las tiene, están en `users` con rol PLAYER.
                // Se cuentan las dos fuentes sin duplicar los jugadores vinculados.
                val playerDocs = firestore.collection("players").get().await().documents
                val linkedUids = playerDocs
                    .mapNotNull { it.getString("linkedAuthId") }
                    .filter { it.isNotBlank() }
                    .toSet()
                val playerAccountUids = firestore.collection("users")
                    .whereEqualTo("role", "PLAYER")
                    .get()
                    .await()
                    .documents
                    .map { it.id }
                players = playerDocs.size + playerAccountUids.count { it !in linkedUids }
                playersLoaded = true
            } catch (e: Exception) {
                error = e.message ?: "No se pudo cargar el número de jugadores"
            }

            try {
                trainers = countUsersWithRole("TRAINER")
                parents = countUsersWithRole("PARENT")
                usersLoaded = true
            } catch (e: Exception) {
                error = error ?: (e.message ?: "No se pudo cargar el número de apoderados")
            }

            var guardians = 0
            var paid = 0
            var pending = 0
            var period = currentPaymentPeriod()

            paymentRepository.getGuardians()
                .onSuccess { list ->
                    guardians = list.size
                    list.forEach { guardian ->
                        paymentRepository.getPayment(guardian.uid)
                            .onSuccess { payment ->
                                period = payment.period
                                if (payment.status == PaymentStatus.PAGADO) paid++ else pending++
                            }
                            .onFailure {
                                error = it.message ?: "No se pudo cargar una mensualidad"
                            }
                    }
                }
                .onFailure {
                    error = it.message ?: "No se pudo cargar el estado de pagos"
                }

            _uiState.update { state ->
                state.copy(
                    registeredPlayers = players,
                    registeredTrainers = trainers,
                    registeredParents = maxOf(guardians, parents),
                    playersCountLoaded = playersLoaded,
                    usersCountsLoaded = usersLoaded,
                    paidGuardians = paid,
                    pendingPayments = pending,
                    paymentPeriod = period,
                    isLoading = false,
                    errorMessage = error
                )
            }
        }
    }

    private suspend fun countUsersWithRole(role: String): Int =
        firestore.collection("users")
            .whereEqualTo("role", role)
            .get()
            .await()
            .size()

    private fun targetLabel(type: ReportTargetType): String = when (type) {
        ReportTargetType.PUBLICATION -> "Publicación"
        ReportTargetType.COMMENT -> "Comentario"
        ReportTargetType.TRYOUT -> "Convocatoria"
    }

    private companion object {
        const val WEEK_IN_MILLIS = 7L * 24 * 60 * 60 * 1000
    }
}
