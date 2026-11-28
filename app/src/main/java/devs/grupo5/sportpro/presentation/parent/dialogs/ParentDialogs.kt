package devs.grupo5.sportpro.presentation.parent.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import devs.grupo5.sportpro.data.model.ChildStats
import devs.grupo5.sportpro.data.model.GuardianProfile
import devs.grupo5.sportpro.data.model.LinkedChild
import devs.grupo5.sportpro.data.model.ParentPayment
import devs.grupo5.sportpro.data.model.ParentNotification
import devs.grupo5.sportpro.data.model.MINOR_MAX_AGE
import devs.grupo5.sportpro.data.model.ageInYears
import devs.grupo5.sportpro.data.model.formatPeruvianMobile
import devs.grupo5.sportpro.data.model.isValidMinorBirthDate
import devs.grupo5.sportpro.data.model.isValidPeruvianMobile
import devs.grupo5.sportpro.data.model.nationalPeruvianMobile
import devs.grupo5.sportpro.data.model.normalizeBirthDate
import devs.grupo5.sportpro.data.model.parseBirthDateOrNull
import devs.grupo5.sportpro.data.model.toDisplayBirthDate
import devs.grupo5.sportpro.data.repository.ChildLinkResult
import devs.grupo5.sportpro.presentation.parent.components.ParentMetricTile
import devs.grupo5.sportpro.presentation.parent.components.ParentStatusPill
import devs.grupo5.sportpro.presentation.parent.theme.ParentBorder
import devs.grupo5.sportpro.presentation.parent.theme.ParentGreenContainer
import devs.grupo5.sportpro.presentation.parent.theme.ParentNeonGreen
import devs.grupo5.sportpro.presentation.parent.theme.ParentStatusBrown
import devs.grupo5.sportpro.presentation.parent.theme.ParentSurface
import devs.grupo5.sportpro.presentation.parent.theme.ParentSurfaceVariant
import devs.grupo5.sportpro.presentation.parent.theme.ParentTextMuted
import devs.grupo5.sportpro.presentation.parent.theme.ParentTextPrimary
import devs.grupo5.sportpro.presentation.parent.theme.ParentTextSecondary
import devs.grupo5.sportpro.presentation.parent.theme.ParentWarning

private val childCategories = listOf("Primera", "Sub-15", "Sub-10")
private val childPositions = listOf("POR", "DEF", "MED", "DEL")

/**
 * Modal de registro / edición del menor vinculado a la cuenta del apoderado.
 */
@Composable
fun RegisterChildDialog(
    initialChild: LinkedChild? = null,
    onDismiss: () -> Unit = {},
    onSave: (LinkedChild) -> ChildLinkResult = { ChildLinkResult.Success }
) {
    var firstName by rememberSaveable { mutableStateOf(initialChild?.firstName.orEmpty()) }
    var lastName by rememberSaveable { mutableStateOf(initialChild?.lastName.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(initialChild?.category ?: "Sub-15") }
    var birthDate by rememberSaveable { mutableStateOf(initialChild?.birthDate?.toDisplayBirthDate().orEmpty()) }
    var jerseyNumber by rememberSaveable { mutableStateOf(initialChild?.jerseyNumber?.takeIf { it > 0 }?.toString().orEmpty()) }
    var position by rememberSaveable { mutableStateOf(initialChild?.position ?: "DEL") }
    var parentRelation by rememberSaveable { mutableStateOf(initialChild?.parentRelation.orEmpty()) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var showDuplicateError by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    val relations = listOf("Padre", "Madre", "Apoderado(a)")
    
    val isEditing = initialChild != null
    val isValid = firstName.isNotBlank() && lastName.isNotBlank() && parentRelation.isNotBlank() &&
        birthDate.isValidMinorBirthDate() && (jerseyNumber.toIntOrNull() ?: 0) in 1..99

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ParentSurface,
        titleContentColor = ParentTextPrimary,
        textContentColor = ParentTextSecondary,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = if (isEditing) "Editar jugador menor" else "Registrar jugador menor",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ParentDialogField(
                    label = "NOMBRE",
                    value = firstName,
                    onValueChange = { firstName = it },
                    placeholder = "Felipe",
                    isError = showErrors && firstName.isBlank()
                )
                ParentDialogField(
                    label = "APELLIDO",
                    value = lastName,
                    onValueChange = { lastName = it },
                    placeholder = "Muñoz",
                    isError = showErrors && lastName.isBlank()
                )

                Text(
                    text = "CATEGORÍA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = ParentNeonGreen
                )
                ParentOptionRow(
                    options = childCategories,
                    selected = category,
                    onSelected = { category = it }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        ParentDialogField(
                            label = "FECHA NAC.",
                            value = birthDate,
                            onValueChange = {},
                            placeholder = "18-05-2010",
                            readOnly = true,
                            isError = showErrors && !birthDate.isValidMinorBirthDate()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { showDatePicker = true }
                        )
                    }
                    ParentDialogField(
                        label = "N° CAMISETA",
                        value = jerseyNumber,
                        onValueChange = { jerseyNumber = it.filter(Char::isDigit).take(2) },
                        placeholder = "11",
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Number,
                        isError = showErrors && (jerseyNumber.toIntOrNull() ?: 0) !in 1..99
                    )
                }
                if (showErrors && !birthDate.isValidMinorBirthDate()) {
                    Text(
                        text = "La fecha de nacimiento debe corresponder a un menor de 0 a 17 años.",
                        color = ParentWarning,
                        fontSize = 11.sp
                    )
                }

                Text(
                    text = "POSICIÓN",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = ParentNeonGreen
                )
                ParentOptionRow(
                    options = childPositions,
                    selected = position,
                    onSelected = { position = it }
                )
                
                Text(
                    text = "TU RELACIÓN CON EL MENOR",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = ParentNeonGreen
                )
                ParentOptionRow(
                    options = relations,
                    selected = parentRelation,
                    onSelected = { parentRelation = it }
                )
                if (showErrors && parentRelation.isBlank()) {
                    Text("Debe especificar su relación con el menor", color = ParentWarning, fontSize = 11.sp)
                }
                if (showDuplicateError) {
                    Text(
                        text = "Este jugador ya está registrado con el mismo nombre y fecha de nacimiento.",
                        color = ParentWarning,
                        fontSize = 11.sp
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ParentGreenContainer)
                        .border(1.dp, ParentNeonGreen.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = ParentNeonGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Los datos del menor quedan protegidos y solo son visibles por el administrador y el apoderado responsable.",
                        fontSize = 11.sp,
                        color = ParentTextSecondary,
                        lineHeight = 16.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    showErrors = true
                    if (isValid) {
                        val child = (initialChild ?: LinkedChild(id = "lc_${System.currentTimeMillis()}")).copy(
                            firstName = firstName.trim(),
                            lastName = lastName.trim(),
                            category = category,
                            birthDate = birthDate.normalizeBirthDate(),
                            jerseyNumber = jerseyNumber.toIntOrNull() ?: 0,
                            position = position,
                            parentRelation = parentRelation
                        )
                        if (onSave(child) == ChildLinkResult.Duplicate) {
                            showDuplicateError = true
                        } else {
                            onDismiss()
                        }
                    }
                }
            ) {
                Text(
                    text = if (isEditing) "Guardar cambios" else "Registrar",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ParentNeonGreen
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancelar",
                    fontSize = 14.sp,
                    color = ParentTextMuted
                )
            }
        }
    )

    if (showDatePicker) {
        ParentDatePickerDialog(
            initialDateStr = birthDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { date ->
                birthDate = date
            }
        )
    }
}

/**
 * Modal de edición del perfil del apoderado (nombre, correo y forma de trato).
 */
@Composable
fun EditProfileDialog(
    profile: GuardianProfile,
    onDismiss: () -> Unit = {},
    onSave: (GuardianProfile) -> Unit = {}
) {
    var firstName by remember { mutableStateOf(profile.firstName) }
    var lastName by remember { mutableStateOf(profile.lastName) }
    var showErrors by remember { mutableStateOf(false) }

    val isValid = firstName.isNotBlank() && lastName.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ParentSurface,
        titleContentColor = ParentTextPrimary,
        textContentColor = ParentTextSecondary,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "Editar perfil",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ParentDialogField(
                    label = "NOMBRE",
                    value = firstName,
                    onValueChange = { firstName = it },
                    placeholder = "Mar?a",
                    isError = showErrors && firstName.isBlank()
                )
                ParentDialogField(
                    label = "APELLIDO",
                    value = lastName,
                    onValueChange = { lastName = it },
                    placeholder = "Gonz?lez",
                    isError = showErrors && lastName.isBlank()
                )
                ParentDialogField(
                    label = "CORREO ELECTR?NICO",
                    value = profile.email,
                    onValueChange = {},
                    placeholder = "correo@ejemplo.com",
                    keyboardType = KeyboardType.Email,
                    readOnly = true
                )
                Text(
                    text = "El correo no se puede modificar desde la app.",
                    fontSize = 11.sp,
                    color = ParentTextMuted
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    showErrors = true
                    if (isValid) {
                        onSave(
                            profile.copy(
                                firstName = firstName.trim(),
                                lastName = lastName.trim()
                            )
                        )
                    }
                }
            ) {
                Text(
                    text = "Guardar",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ParentNeonGreen
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancelar",
                    fontSize = 14.sp,
                    color = ParentTextMuted
                )
            }
        }
    )
}

/**
 * Modal genérico de información (detalle de evento, avisos de privacidad).
 */
@Composable
fun SimpleInfoDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit = {}
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ParentSurface,
        titleContentColor = ParentTextPrimary,
        textContentColor = ParentTextSecondary,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = message,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Entendido",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ParentNeonGreen
                )
            }
        }
    )
}

/**
 * Modal con los avisos recibidos por el apoderado.
 */
@Composable
fun NotificationsDialog(
    notifications: List<ParentNotification>,
    onDismiss: () -> Unit = {},
    onMarkAsRead: () -> Unit = {}
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ParentSurface,
        titleContentColor = ParentTextPrimary,
        textContentColor = ParentTextSecondary,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.NotificationsNone,
                    contentDescription = null,
                    tint = ParentNeonGreen,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Notificaciones",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (notifications.isEmpty()) {
                    Text(
                        text = "No tienes notificaciones por ahora.",
                        fontSize = 13.sp,
                        color = ParentTextMuted
                    )
                } else {
                    notifications.forEach { notification ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (notification.isRead) ParentSurfaceVariant
                                    else ParentGreenContainer
                                )
                                .border(
                                    1.dp,
                                    if (notification.isRead) ParentBorder
                                    else ParentNeonGreen.copy(alpha = 0.35f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (notification.isRead) ParentTextMuted else ParentNeonGreen
                                    )
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = notification.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ParentTextPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = notification.body,
                                    fontSize = 12.sp,
                                    color = ParentTextSecondary,
                                    lineHeight = 17.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = notification.relativeTimeLabel(),
                                    fontSize = 11.sp,
                                    color = ParentTextMuted
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onMarkAsRead) {
                Text(
                    text = "Marcar como leídas",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ParentNeonGreen
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cerrar",
                    fontSize = 14.sp,
                    color = ParentTextMuted
                )
            }
        }
    )
}

/**
 * Modal de estado de la mensualidad. SportPro no procesa pagos: solo registra el estado.
 */
@Composable
fun PaymentStatusDialog(
    payment: ParentPayment,
    onDismiss: () -> Unit = {},
    onUploadReceipt: () -> Unit = {}
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ParentSurface,
        titleContentColor = ParentTextPrimary,
        textContentColor = ParentTextSecondary,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CreditCard,
                    contentDescription = null,
                    tint = ParentNeonGreen,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Mensualidad ${payment.period}",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ParentStatusBrown)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Estado actual",
                        fontSize = 13.sp,
                        color = ParentTextSecondary
                    )
                    ParentStatusPill(status = payment.status)
                }

                Text(
                    text = "SportPro no procesa pagos · Solo registro de estado",
                    fontSize = 12.sp,
                    color = ParentTextMuted,
                    lineHeight = 17.sp
                )

                Text(
                    text = "El estado lo actualiza la academia. Si ya pagaste, registra tu comprobante " +
                        "para que puedan validarlo.",
                    fontSize = 12.sp,
                    color = ParentTextSecondary,
                    lineHeight = 17.sp
                )

                Button(
                    onClick = onUploadReceipt,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (payment.receiptRegistered) ParentGreenContainer else ParentSurfaceVariant,
                        contentColor = if (payment.receiptRegistered) ParentNeonGreen else ParentTextSecondary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (payment.receiptRegistered) "Comprobante enviado" else "Enviar comprobante",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cerrar",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ParentNeonGreen
                )
            }
        }
    )
}

/**
 * Modal de resumen estadístico del menor (usado por el botón flotante).
 */
@Composable
fun ChildStatsDialog(
    child: LinkedChild?,
    onDismiss: () -> Unit = {}
) {
    val stats = child?.stats ?: ChildStats()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ParentSurface,
        titleContentColor = ParentTextPrimary,
        textContentColor = ParentTextSecondary,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = if (child != null) "Rendimiento · ${child.fullName}" else "Rendimiento",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (child == null) {
                    Text(
                        text = "Registra a tu hijo menor para visualizar sus métricas deportivas.",
                        fontSize = 13.sp,
                        color = ParentTextSecondary
                    )
                } else {
                    Text(
                        text = "${child.category} · #${child.jerseyNumber} · ${child.position}",
                        fontSize = 13.sp,
                        color = ParentTextMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ParentMetricTile(value = stats.goals.toString(), label = "Goles", modifier = Modifier.weight(1f))
                        ParentMetricTile(value = stats.assists.toString(), label = "Asist.", modifier = Modifier.weight(1f))
                        ParentMetricTile(value = stats.matchesPlayed.toString(), label = "PJ", modifier = Modifier.weight(1f))
                        ParentMetricTile(value = "${stats.attendancePercent}%", label = "Asist.%", modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cerrar",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ParentNeonGreen
                )
            }
        }
    )
}

/**
 * Modal de edición de los datos físicos protegidos del menor (edad, fecha de nacimiento,
 * talla y peso). Los cambios se reflejan en tiempo real en la tarjeta "Datos físicos protegidos".
 */
@Composable
fun ChildPhysicalDataDialog(
    child: LinkedChild,
    onDismiss: () -> Unit = {},
    onSave: (LinkedChild) -> Unit = {}
) {
    var birthDate by remember { mutableStateOf(child.birthDate.toDisplayBirthDate()) }
    var height by remember { mutableStateOf(child.heightCm.takeIf { it > 0 }?.toString().orEmpty()) }
    var weight by remember { mutableStateOf(child.weightKg.takeIf { it > 0 }?.toString().orEmpty()) }
    var showErrors by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    
    val computedAge = remember(birthDate) { birthDate.ageInYears() ?: 0 }

    val heightValue = height.toIntOrNull() ?: 0
    val weightValue = weight.toIntOrNull() ?: 0
    val isValid = heightValue in 80..250 &&
        weightValue in 20..200 &&
        birthDate.isValidMinorBirthDate()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ParentSurface,
        titleContentColor = ParentTextPrimary,
        textContentColor = ParentTextSecondary,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "Editar datos físicos",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ParentDialogField(
                        label = "EDAD (AUTO)",
                        value = if (computedAge > 0) computedAge.toString() else "-",
                        onValueChange = { },
                        placeholder = "-",
                        modifier = Modifier.weight(1f),
                        readOnly = true
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        ParentDialogField(
                            label = "FECHA NAC.",
                            value = birthDate,
                            onValueChange = {},
                            placeholder = "18-05-2010",
                            readOnly = true,
                            isError = showErrors && !birthDate.isValidMinorBirthDate()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { showDatePicker = true }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ParentDialogField(
                        label = "TALLA (CM)",
                        value = height,
                        onValueChange = { height = it.filter(Char::isDigit).take(3) },
                        placeholder = "162",
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Number,
                        isError = showErrors && heightValue !in 80..250
                    )
                    ParentDialogField(
                        label = "PESO (KG)",
                        value = weight,
                        onValueChange = { weight = it.filter(Char::isDigit).take(3) },
                        placeholder = "55",
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Number,
                        isError = showErrors && weightValue !in 20..200
                    )
                }

                Text(
                    text = "La fecha de nacimiento admite el formato dd-mm-aaaa o dd/mm/aaaa (Día-Mes-Año).",
                    fontSize = 11.sp,
                    color = ParentTextMuted
                )
                if (showErrors && !birthDate.isValidMinorBirthDate()) {
                    Text(
                        text = "La fecha de nacimiento debe corresponder a un menor de 0 a 17 años.",
                        color = ParentWarning,
                        fontSize = 11.sp
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ParentGreenContainer)
                        .border(1.dp, ParentNeonGreen.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = ParentNeonGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Estos datos son protegidos: solo el administrador de la academia y el apoderado responsable pueden consultarlos.",
                        fontSize = 11.sp,
                        color = ParentTextSecondary,
                        lineHeight = 16.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    showErrors = true
                    if (isValid) {
                        onSave(
                            child.copy(
                                age = computedAge,
                                birthDate = birthDate.normalizeBirthDate(),
                                heightCm = heightValue,
                                weightKg = weightValue
                            )
                        )
                    }
                }
            ) {
                Text(
                    text = "Guardar cambios",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ParentNeonGreen
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancelar",
                    fontSize = 14.sp,
                    color = ParentTextMuted
                )
            }
        }
    )

    if (showDatePicker) {
        ParentDatePickerDialog(
            initialDateStr = birthDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { date ->
                birthDate = date
            }
        )
    }
}

/**
 * Modal de edición del contacto protegido del menor (teléfono principal y contacto de emergencia).
 */
@Composable
fun ChildContactDialog(
    child: LinkedChild,
    onDismiss: () -> Unit = {},
    onSave: (LinkedChild) -> Unit = {}
) {
    // Normaliza números guardados con o sin código de país para mostrarlos como 9 dígitos.
    var phone by remember { mutableStateOf(child.phone.nationalPeruvianMobile()) }
    var emergencyPhone by remember { mutableStateOf(child.emergencyPhone.nationalPeruvianMobile()) }
    var showErrors by remember { mutableStateOf(false) }

    val isValid = phone.isValidPeruvianMobile() && emergencyPhone.isValidPeruvianMobile()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ParentSurface,
        titleContentColor = ParentTextPrimary,
        textContentColor = ParentTextSecondary,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "Editar contacto",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ParentDialogField(
                    label = "TELÉFONO",
                    value = phone,
                    onValueChange = { newValue -> phone = newValue.filter(Char::isDigit).take(9) },
                    placeholder = "987654321",
                    keyboardType = KeyboardType.Phone,
                    prefix = { Text("+51 ", color = ParentTextMuted) },
                    isError = showErrors && !phone.isValidPeruvianMobile()
                )
                if (showErrors && !phone.isValidPeruvianMobile()) {
                    Text("Debe ingresar exactamente 9 dígitos y empezar con 9", color = ParentWarning, fontSize = 11.sp)
                }

                ParentDialogField(
                    label = "CONTACTO DE EMERGENCIA",
                    value = emergencyPhone,
                    onValueChange = { newValue -> emergencyPhone = newValue.filter(Char::isDigit).take(9) },
                    placeholder = "987654321",
                    keyboardType = KeyboardType.Phone,
                    prefix = { Text("+51 ", color = ParentTextMuted) },
                    isError = showErrors && !emergencyPhone.isValidPeruvianMobile()
                )
                if (showErrors && !emergencyPhone.isValidPeruvianMobile()) {
                    Text("Debe ingresar exactamente 9 dígitos y empezar con 9", color = ParentWarning, fontSize = 11.sp)
                }

                Text(
                    text = "Desde el panel puedes llamar a estos números o copiarlos con un toque.",
                    fontSize = 11.sp,
                    color = ParentTextMuted
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    showErrors = true
                    if (isValid) {
                        onSave(
                            child.copy(
                                phone = phone.formatPeruvianMobile(),
                                emergencyPhone = emergencyPhone.formatPeruvianMobile()
                            )
                        )
                    }
                }
            ) {
                Text(
                    text = "Guardar cambios",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ParentNeonGreen
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancelar",
                    fontSize = 14.sp,
                    color = ParentTextMuted
                )
            }
        }
    )
}

@Composable
fun CreateChildAccessDialog(
    child: LinkedChild,
    onDismiss: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showErrors by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val isValid = email.isNotBlank() && email.contains("@") && password.length >= 6 && password == confirmPassword

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        containerColor = ParentSurface,
        titleContentColor = ParentTextPrimary,
        textContentColor = ParentTextSecondary,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "Crear acceso: ${child.firstName}",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "El acceso estará vinculado a tu cuenta. El menor podrá entrar al módulo Jugador con estas credenciales, pero las restricciones de privacidad se mantendrán.",
                    fontSize = 12.sp,
                    color = ParentTextSecondary,
                    lineHeight = 16.sp
                )

                ParentDialogField(
                    label = "CORREO ELECTRÓNICO",
                    value = email,
                    onValueChange = { email = it; statusMessage = null },
                    placeholder = "jugador@ejemplo.com",
                    keyboardType = KeyboardType.Email,
                    isError = showErrors && (!email.contains("@") || email.isBlank())
                )

                ParentDialogField(
                    label = "CONTRASEÑA",
                    value = password,
                    onValueChange = { password = it; statusMessage = null },
                    placeholder = "Mínimo 6 caracteres",
                    keyboardType = KeyboardType.Password,
                    isError = showErrors && password.length < 6
                )

                ParentDialogField(
                    label = "CONFIRMAR CONTRASEÑA",
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; statusMessage = null },
                    placeholder = "Repite la contraseña",
                    keyboardType = KeyboardType.Password,
                    isError = showErrors && (confirmPassword != password || confirmPassword.isBlank())
                )

                if (statusMessage != null) {
                    val tone = if (isSuccess) ParentNeonGreen else ParentWarning
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(tone.copy(alpha = 0.1f))
                            .border(1.dp, tone.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = tone, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = statusMessage!!,
                            color = tone,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isLoading && !isSuccess,
                onClick = {
                    showErrors = true
                    if (!isValid) return@TextButton
                    isLoading = true
                    statusMessage = null
                    isSuccess = false
                    scope.launch {
                        val secondaryName = "childAccount_${System.currentTimeMillis()}"
                        var secondaryApp: FirebaseApp? = null
                        try {
                            val defaultApp = FirebaseApp.getInstance()
                            secondaryApp = FirebaseApp.initializeApp(
                                defaultApp.applicationContext,
                                defaultApp.options,
                                secondaryName
                            )
                            val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
                            val secondaryFirestore = FirebaseFirestore.getInstance(secondaryApp)

                            val trimmedEmail = email.trim().lowercase()
                            val authResult = secondaryAuth.createUserWithEmailAndPassword(trimmedEmail, password).await()
                            val childUid = authResult.user?.uid ?: throw IllegalStateException("No se pudo obtener el UID del menor.")

                            val fullName = child.fullName.trim()
                            val parts = fullName.split(Regex("\\s+")).filter { it.isNotBlank() }
                            val firstName = parts.firstOrNull() ?: child.firstName
                            val lastName = parts.drop(1).joinToString(" ").ifBlank { "SportPro" }

                            secondaryFirestore.collection("users").document(childUid).set(
                                hashMapOf(
                                    "uid" to childUid,
                                    "email" to trimmedEmail,
                                    "firstName" to firstName,
                                    "lastName" to lastName,
                                    "role" to "PLAYER",
                                    "birthDate" to child.birthDate,
                                    "playerProfile" to hashMapOf(
                                        "teamName" to "",
                                        "position" to child.position,
                                        "jerseyNumber" to child.jerseyNumber
                                    )
                                )
                            ).await()

                            FirebaseFirestore.getInstance().collection("players").document(child.id)
                                .update("linkedAuthId", childUid)
                                .await()

                            isSuccess = true
                            statusMessage = "Acceso creado correctamente. El menor ya puede iniciar sesión con este correo."
                        } catch (e: Exception) {
                            statusMessage = e.message ?: "No se pudo crear el acceso."
                        } finally {
                            try {
                                secondaryApp?.let { app ->
                                    FirebaseAuth.getInstance(app).signOut()
                                    app.delete()
                                }
                            } catch (_: Exception) {
                            }
                            isLoading = false
                        }
                    }
                }
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ParentNeonGreen
                    )
                } else {
                    Text(
                        text = if (isSuccess) "Creado" else "Crear acceso",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSuccess) ParentTextMuted else ParentNeonGreen
                    )
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isLoading, onClick = onDismiss) {
                Text(
                    text = if (isSuccess) "Cerrar" else "Cancelar",
                    fontSize = 14.sp,
                    color = ParentTextMuted
                )
            }
        }
    )
}

@Composable
private fun ParentDialogField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
    prefix: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    readOnly: Boolean = false
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
            color = ParentNeonGreen
        )
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError = isError,
            prefix = prefix,
            trailingIcon = trailingIcon,
            readOnly = readOnly,
            placeholder = {
                Text(text = placeholder, fontSize = 13.sp, color = ParentTextMuted)
            },
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = if (keyboardType == KeyboardType.Password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = ParentTextPrimary,
                unfocusedTextColor = ParentTextPrimary,
                focusedBorderColor = ParentNeonGreen,
                unfocusedBorderColor = ParentBorder,
                focusedContainerColor = ParentSurfaceVariant,
                unfocusedContainerColor = ParentSurfaceVariant,
                cursorColor = ParentNeonGreen,
                errorBorderColor = ParentWarning
            )
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ParentDatePickerDialog(
    initialDateStr: String,
    onDismiss: () -> Unit,
    onDateSelected: (String) -> Unit
) {
    val hoy = remember { java.time.LocalDate.now() }
    val limiteFecha = remember(hoy) {
        hoy.atTime(java.time.LocalTime.MAX).toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
    }
    // Un menor tiene entre 0 y 17 años: la fecha mínima es la que cumple 18 años hoy.
    val fechaMinima = remember(hoy) {
        hoy.minusYears(MINOR_MAX_AGE.toLong()).plusDays(1)
    }
    val limiteFechaMinima = remember(fechaMinima) {
        fechaMinima.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    val initialDate = initialDateStr.parseBirthDateOrNull()

    val datePickerState = androidx.compose.material3.rememberDatePickerState(
        initialSelectedDateMillis = initialDate
            ?.atStartOfDay(java.time.ZoneOffset.UTC)
            ?.toInstant()
            ?.toEpochMilli(),
        selectableDates = remember(limiteFecha, limiteFechaMinima) {
            object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    utcTimeMillis in limiteFechaMinima..limiteFecha

                override fun isSelectableYear(year: Int) =
                    year in fechaMinima.year..hoy.year
            }
        }
    )

    androidx.compose.material3.DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val date = java.time.Instant.ofEpochMilli(millis)
                            .atZone(java.time.ZoneOffset.UTC)
                            .toLocalDate()
                        onDateSelected(date.toDisplayBirthDate())
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.textButtonColors(contentColor = ParentNeonGreen)
            ) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = ParentTextSecondary)
            ) {
                Text("Cancelar")
            }
        },
        colors = androidx.compose.material3.DatePickerDefaults.colors(
            containerColor = ParentSurface
        )
    ) {
        androidx.compose.material3.DatePicker(
            state = datePickerState,
            colors = androidx.compose.material3.DatePickerDefaults.colors(
                containerColor = ParentSurface,
                titleContentColor = Color.White,
                headlineContentColor = Color.White,
                weekdayContentColor = ParentTextSecondary,
                dayContentColor = Color.White,
                todayContentColor = ParentNeonGreen,
                todayDateBorderColor = ParentNeonGreen,
                selectedDayContainerColor = ParentNeonGreen,
                selectedDayContentColor = Color.Black
            )
        )
    }
}

@Composable
private fun ParentOptionRow(
    options: List<String>,
    selected: String,
    onSelected: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) ParentGreenContainer else ParentSurfaceVariant)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) ParentNeonGreen else ParentBorder,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelected(option) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = option,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) ParentNeonGreen else ParentTextSecondary
                )
            }
        }
    }
}
