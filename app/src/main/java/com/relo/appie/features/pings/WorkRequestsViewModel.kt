package com.relo.appie.features.pings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.WorkRequest
import com.relo.appie.util.Resource
import com.relo.appie.domain.model.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Step 6: ViewModel for Work Requests Screen
 * Manages ping subscription and accept/reject actions
 */
@HiltViewModel
class WorkRequestsViewModel @Inject constructor(
    private val pingListenerService: PingListenerService,
    private val auth: FirebaseAuth
) : ViewModel() {
    
    private val _pingsState = MutableStateFlow<UiState<List<WorkRequest>>>(UiState.Loading)
    val pingsState: StateFlow<UiState<List<WorkRequest>>> = _pingsState.asStateFlow()
    
    private val _actionState = MutableStateFlow<UiState<Unit>>(UiState.Empty)
    val actionState: StateFlow<UiState<Unit>> = _actionState.asStateFlow()
    
    init {
        subscribeToPings()
    }
    
    private fun subscribeToPings() {
        val contractorId = auth.currentUser?.uid ?: return
        
        viewModelScope.launch {
            pingListenerService.subscribeToPendingPings(contractorId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _pingsState.value = UiState.Loading
                    is Resource.Success -> _pingsState.value = UiState.Success(resource.data ?: emptyList())
                    is Resource.Error -> _pingsState.value = UiState.Error(resource.message ?: "Error")
                }
            }
        }
    }
    
    fun acceptPing(requestId: String, projectId: String) {
        viewModelScope.launch {
            pingListenerService.acceptPing(requestId, projectId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _actionState.value = UiState.Loading
                    is Resource.Success -> _actionState.value = UiState.Success(Unit)
                    is Resource.Error -> _actionState.value = UiState.Error(resource.message ?: "Failed")
                }
            }
        }
    }
    
    fun rejectPing(requestId: String) {
        viewModelScope.launch {
            pingListenerService.rejectPing(requestId).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _actionState.value = UiState.Loading
                    is Resource.Success -> _actionState.value = UiState.Success(Unit)
                    is Resource.Error -> _actionState.value = UiState.Error(resource.message ?: "Failed")
                }
            }
        }
    }
}
