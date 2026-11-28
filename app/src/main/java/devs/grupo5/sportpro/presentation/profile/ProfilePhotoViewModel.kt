package devs.grupo5.sportpro.presentation.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import devs.grupo5.sportpro.data.repository.AuthRepository
import devs.grupo5.sportpro.data.repository.FirebaseAuthRepository
import kotlinx.coroutines.launch

class ProfilePhotoViewModel(
    private val repository: AuthRepository = FirebaseAuthRepository.instance
) : ViewModel() {
    var isSaving by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    fun savePhoto(photoUrl: String) {
        viewModelScope.launch {
            isSaving = true
            errorMessage = null
            repository.updateProfilePhoto(photoUrl)
                .onFailure { errorMessage = it.message ?: "No se pudo guardar la foto" }
            isSaving = false
        }
    }

    fun clearError() {
        errorMessage = null
    }
}
