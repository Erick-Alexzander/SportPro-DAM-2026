package devs.grupo5.sportpro.data.repository

import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import devs.grupo5.sportpro.data.model.AdminAccount
import devs.grupo5.sportpro.data.model.UserProfile
import devs.grupo5.sportpro.data.model.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.atomic.AtomicBoolean

class FirebaseAuthRepository private constructor() : AuthRepository {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    override val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    // Evita que el AuthStateListener reaccione y cierre sesión prematuramente durante el registro
    private val isRegistering = AtomicBoolean(false)

    init {
        // Observe auth state changes and fetch profile from users/{uid}
        auth.addAuthStateListener { firebaseAuth ->
            val firebaseUser = firebaseAuth.currentUser
            if (firebaseUser != null) {
                if (isRegistering.get()) return@addAuthStateListener

                // La cuenta de demostración del admin no tiene documento en users/{uid}:
                // su perfil se deriva de la sesión de Firebase Auth.
                if (AdminAccount.isAdminEmail(firebaseUser.email)) {
                    if (auth.currentUser?.uid == firebaseUser.uid) {
                        _currentUser.value = AdminAccount.profile(firebaseUser.uid)
                    }
                    return@addAuthStateListener
                }

                fetchUserProfile(firebaseUser.uid) { profile ->
                    // Verificar que no cerró sesión o cambió de cuenta durante la consulta
                    if (auth.currentUser?.uid == firebaseUser.uid && !isRegistering.get()) {
                        if (profile != null) {
                            _currentUser.value = profile
                        } else {
                            // Perfil inexistente o inválido: invalidar sesión y expulsar
                            auth.signOut()
                            _currentUser.value = null
                        }
                    }
                }
            } else {
                _currentUser.value = null
            }
        }
    }

    private fun fetchUserProfile(uid: String, onResult: (UserProfile?) -> Unit) {
        firestore.collection("users").document(uid).get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    // Validación Estricta: Verificar existencia explícita del rol en Firestore
                    val roleStr = document.getString("role")
                    val hasValidRole = roleStr != null && runCatching { UserRole.valueOf(roleStr) }.isSuccess
                    
                    if (!hasValidRole) {
                        onResult(null)
                        return@addOnSuccessListener
                    }

                    val profile = document.toObject(UserProfile::class.java)
                    // Validar correspondencia estricta de UID
                    if (profile != null && profile.uid == uid) {
                        onResult(profile)
                    } else {
                        onResult(null)
                    }
                } else {
                    onResult(null)
                }
            }
            .addOnFailureListener {
                onResult(null)
            }
    }

    // Retorna false para evitar Email Enumeration Protection. 
    // La validación real ocurre en el registro interceptando FirebaseAuthUserCollisionException.
    override val isEmailRegistered: (String) -> Boolean = { _ -> false }

    override suspend fun login(email: String, password: String): Result<UserProfile> {
        return try {
            val normalizedEmail = email.trim().lowercase()
            val authResult = if (AdminAccount.isAdminEmail(normalizedEmail)) {
                signInOrCreateAdminAccount(normalizedEmail, password)
            } else {
                auth.signInWithEmailAndPassword(normalizedEmail, password).await()
            }
            val firebaseUser = authResult.user
            if (firebaseUser != null) {
                if (AdminAccount.isAdminEmail(firebaseUser.email)) {
                    val adminProfile = AdminAccount.profile(firebaseUser.uid)
                    _currentUser.value = adminProfile
                    return Result.success(adminProfile)
                }

                val doc = firestore.collection("users").document(firebaseUser.uid).get().await()
                if (doc.exists()) {
                    // Validación estricta de rol
                    val roleStr = doc.getString("role")
                    val hasValidRole = roleStr != null && runCatching { UserRole.valueOf(roleStr) }.isSuccess
                    
                    if (!hasValidRole) {
                        auth.signOut()
                        _currentUser.value = null
                        return Result.failure(Exception("El perfil de usuario carece de un rol válido."))
                    }

                    val profile = doc.toObject(UserProfile::class.java)
                    if (profile != null && profile.uid == firebaseUser.uid) {
                        _currentUser.value = profile
                        Result.success(profile)
                    } else {
                        auth.signOut()
                        _currentUser.value = null
                        Result.failure(Exception("El perfil de usuario es inválido o está corrupto."))
                    }
                } else {
                    auth.signOut()
                    _currentUser.value = null
                    Result.failure(Exception("No se encontró el perfil de usuario en la base de datos."))
                }
            } else {
                Result.failure(Exception("No se pudo autenticar al usuario."))
            }
        } catch (e: Exception) {
            Log.e("FirebaseAuthRepo", "Error en inicio de sesión para: $email", e)
            // Si la lectura en Firestore falla por red, limpiamos si hay sesión residual
            if (auth.currentUser != null) {
                auth.signOut()
                _currentUser.value = null
            }
            val errorMsg = when (e) {
                is FirebaseAuthInvalidUserException -> "No existe una cuenta registrada con este correo electrónico."
                is FirebaseAuthInvalidCredentialsException -> "Credenciales incorrectas. Verifica tu correo y contraseña."
                is FirebaseNetworkException -> "Error de conexión. Comprueba tu acceso a Internet e inténtalo nuevamente."
                else -> e.message ?: "Credenciales incorrectas o error de autenticación."
            }
            Result.failure(Exception(errorMsg))
        }
    }

    /**
     * Crea la cuenta de demostración del administrador la primera vez que se usa
     * y, en accesos posteriores, inicia sesión con ella normalmente.
     */
    private suspend fun signInOrCreateAdminAccount(
        email: String,
        password: String
    ): AuthResult = try {
        auth.signInWithEmailAndPassword(email, password).await()
    } catch (e: FirebaseAuthException) {
        if (password != AdminAccount.PASSWORD) throw e
        try {
            auth.createUserWithEmailAndPassword(email, password).await()
        } catch (collision: FirebaseAuthUserCollisionException) {
            // La cuenta ya existía pero la contraseña no coincide: devolvemos el error real.
            auth.signInWithEmailAndPassword(email, password).await()
        }
    }

    override suspend fun register(
        firstName: String,
        lastName: String,
        email: String,
        password: String,
        role: UserRole,
        birthDate: String?
    ): Result<UserProfile> {
        if (role == UserRole.ADMIN) {
            return Result.failure(Exception("No tienes permisos para registrar una cuenta de Administrador."))
        }

        val normalizedEmail = email.lowercase().trim()
        if (AdminAccount.isAdminEmail(normalizedEmail)) {
            return Result.failure(Exception("Este correo está reservado para la administración."))
        }
        var firebaseUser: FirebaseUser? = null
        
        isRegistering.set(true)
        try {
            val authResult = auth.createUserWithEmailAndPassword(normalizedEmail, password).await()
            firebaseUser = authResult.user
            if (firebaseUser != null) {
                val userProfile = UserProfile(
                    uid = firebaseUser.uid,
                    firstName = firstName.trim(),
                    lastName = lastName.trim(),
                    email = normalizedEmail,
                    role = role,
                    birthDate = birthDate
                )
                // Save profile to Firestore collection "users/{uid}"
                // No enviar playerProfile para roles no-PLAYER: las reglas lo rechazan.
                val data = hashMapOf<String, Any?>(
                    "uid" to userProfile.uid,
                    "firstName" to userProfile.firstName,
                    "lastName" to userProfile.lastName,
                    "email" to userProfile.email,
                    "role" to userProfile.role.name,
                    "birthDate" to userProfile.birthDate
                )
                if (role == UserRole.PLAYER) {
                    data["playerProfile"] = userProfile.playerProfile
                }
                firestore.collection("users").document(firebaseUser.uid).set(data).await()
                _currentUser.value = userProfile
                return Result.success(userProfile)
            } else {
                return Result.failure(Exception("Error al crear la cuenta de usuario."))
            }
        } catch (e: Exception) {
            Log.e("FirebaseAuthRepo", "Error en registro de cuenta para: $normalizedEmail", e)
            var rollbackWarning = ""
            // Rollback: if user was created in Auth but Firestore write failed, delete the auth user
            if (firebaseUser != null) {
                try {
                    firebaseUser.delete().await()
                } catch (_: Exception) {
                    rollbackWarning = " (Aviso: La cuenta de correo fue creada pero quedó huérfana y requerirá soporte técnico para eliminarse)."
                }
            }
            
            val errorMsg = when (e) {
                is FirebaseAuthUserCollisionException -> "Este correo electrónico ya está registrado."
                is FirebaseAuthWeakPasswordException -> "La contraseña es demasiado débil. Usa al menos 8 caracteres."
                is FirebaseAuthInvalidCredentialsException -> "El formato del correo electrónico es inválido."
                is FirebaseNetworkException -> "Error de conexión. Comprueba tu acceso a Internet e inténtalo nuevamente."
                else -> e.message ?: "Error al registrar la cuenta."
            }
            return Result.failure(Exception(errorMsg + rollbackWarning))
        } finally {
            isRegistering.set(false)
        }
    }

    override suspend fun updateProfile(profile: UserProfile): Result<UserProfile> {
        val currentUid = auth.currentUser?.uid
            ?: return Result.failure(Exception("No hay una sesión activa para actualizar el perfil"))
        if (profile.uid != currentUid) {
            return Result.failure(Exception("No puedes modificar el perfil de otro usuario"))
        }

        return try {
            firestore.collection("users").document(currentUid).set(profile).await()
            _currentUser.value = profile
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "No se pudo guardar el perfil"))
        }
    }

    override suspend fun updateProfilePhoto(photoUrl: String?): Result<UserProfile> {
        val current = auth.currentUser
            ?: return Result.failure(Exception("No hay una sesión activa para actualizar la foto"))

        return try {
            // La cuenta de demostración del admin no tiene documento en users/{uid}.
            if (AdminAccount.isAdminEmail(current.email)) {
                val updated = (_currentUser.value ?: AdminAccount.profile(current.uid))
                    .copy(photoUrl = photoUrl)
                _currentUser.value = updated
                return Result.success(updated)
            }

            firestore.collection("users").document(current.uid)
                .update("photoUrl", photoUrl)
                .await()

            val baseProfile = _currentUser.value
                ?: firestore.collection("users").document(current.uid).get().await()
                    .toObject(UserProfile::class.java)?.copy(uid = current.uid)
                ?: return Result.failure(Exception("No se pudo cargar el perfil actual"))

            val updated = baseProfile.copy(photoUrl = photoUrl)
            _currentUser.value = updated
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "No se pudo guardar la foto de perfil"))
        }
    }

    override suspend fun getUserProfile(uid: String): Result<UserProfile> {
        if (uid.isBlank()) {
            return Result.failure(Exception("Identificador de usuario inválido"))
        }
        return try {
            val doc = firestore.collection("users").document(uid).get().await()
            if (!doc.exists()) {
                return Result.failure(Exception("El perfil no existe"))
            }
            val profile = doc.toObject(UserProfile::class.java)
                ?: return Result.failure(Exception("No se pudo leer el perfil"))
            Result.success(profile.copy(uid = uid))
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "No se pudo cargar el perfil"))
        }
    }

    override fun logout() {
        auth.signOut()
        _currentUser.value = null
    }

    companion object {
        val instance: FirebaseAuthRepository by lazy { FirebaseAuthRepository() }
    }
}
