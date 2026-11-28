package devs.grupo5.sportpro.presentation.player.matches

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import devs.grupo5.sportpro.data.model.Match
import devs.grupo5.sportpro.data.repository.FirebaseMatchRepository
import devs.grupo5.sportpro.data.repository.MatchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PlayerMatchesViewModel(
    private val matchRepository: MatchRepository = FirebaseMatchRepository.instance
) : ViewModel() {

    private val _matches = MutableStateFlow<List<Match>>(emptyList())
    val matches: StateFlow<List<Match>> = _matches.asStateFlow()

    private val _teamName = MutableStateFlow("SportPro")
    val teamName: StateFlow<String> = _teamName.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            matchRepository.getPlayerMatchSnapshot().fold(
                onSuccess = { snapshot ->
                    _teamName.value = snapshot.teamName
                    _matches.value = snapshot.matches.sortedByDescending { it.date }
                },
                onFailure = { error ->
                    _errorMessage.value = error.message ?: "No se pudieron cargar los partidos"
                }
            )
            _isLoading.value = false
        }
    }
}
