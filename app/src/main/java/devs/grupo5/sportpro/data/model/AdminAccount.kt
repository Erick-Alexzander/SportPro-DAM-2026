package devs.grupo5.sportpro.data.model

/**
 * Cuenta de demostración para el panel de administración.
 *
 * No se ofrece en el registro: solo se puede usar desde la pantalla de inicio
 * de sesión. El perfil se resuelve en la app (no depende de un documento
 * `users/{uid}` con rol ADMIN, que las reglas actuales no permiten crear).
 *
 * NOTA: las credenciales están en el cliente únicamente para fines de prueba.
 * En producción deben sustituirse por Custom Claims de Firebase y un backend
 * que gestione las cuentas de administración.
 */
object AdminAccount {
    const val EMAIL = "admin@sportpro.app"
    const val PASSWORD = "SportPro2026!"

    fun isAdminEmail(email: String?): Boolean =
        email?.trim()?.lowercase() == EMAIL

    fun profile(uid: String): UserProfile = UserProfile(
        uid = uid,
        firstName = "Admin",
        lastName = "SportPro",
        email = EMAIL,
        role = UserRole.ADMIN
    )
}
