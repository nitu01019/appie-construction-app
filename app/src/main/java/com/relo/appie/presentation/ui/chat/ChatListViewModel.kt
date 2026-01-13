package com.relo.appie.presentation.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.domain.model.Worker
import com.relo.appie.domain.repository.WorkerRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChatListViewModel @Inject constructor(
    private val workerRepository: WorkerRepository,
    private val auth: com.google.firebase.auth.FirebaseAuth
) : ViewModel() {

    private val _uiState = MutableStateFlow<ChatListUiState>(ChatListUiState.Loading)
    val uiState: StateFlow<ChatListUiState> = _uiState.asStateFlow()

    init {
        loadWorkers()
    }

    fun loadWorkers() {
        val currentContractorId = auth.currentUser?.uid
        if (currentContractorId == null) {
            _uiState.value = ChatListUiState.Error("User not logged in")
            return
        }

        viewModelScope.launch {
            _uiState.value = ChatListUiState.Loading
            workerRepository.getAllWorkers(currentContractorId).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        val workers = result.data ?: emptyList()
                        _uiState.value = if (workers.isEmpty()) {
                            ChatListUiState.Empty
                        } else {
                            ChatListUiState.Success(workers)
                        }
                    }
                    is Resource.Error -> {
                        _uiState.value = ChatListUiState.Error(result.message ?: "Failed to load companions")
                    }
                    is Resource.Loading -> {
                        _uiState.value = ChatListUiState.Loading
                    }
                }
            }
        }
    }
}

sealed class ChatListUiState {
    object Loading : ChatListUiState()
    object Empty : ChatListUiState()
    data class Success(val workers: List<Worker>) : ChatListUiState()
    data class Error(val message: String) : ChatListUiState()
}
