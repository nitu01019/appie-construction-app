package com.relo.appie.presentation.ui.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.relo.appie.domain.model.Companion
import com.relo.appie.domain.model.CompanionStatus
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.repository.CompanionRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CompanionViewModel @Inject constructor(
    private val companionRepository: CompanionRepository,
    private val auth: FirebaseAuth
) : ViewModel() {

    private val _createState = MutableStateFlow<UiState<Companion>>(UiState.Empty)
    val createState: StateFlow<UiState<Companion>> = _createState.asStateFlow()
    
    private val _profileState = MutableStateFlow<UiState<Companion?>>(UiState.Loading)
    val profileState: StateFlow<UiState<Companion?>> = _profileState.asStateFlow()
    
    private val userId: String?
        get() = auth.currentUser?.uid
    
    init {
        checkExistingProfile()
    }
    
    fun checkExistingProfile() {
        viewModelScope.launch {
            val uid = userId ?: return@launch
            companionRepository.getCompanionByUserId(uid).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _profileState.value = UiState.Loading
                    is Resource.Success -> _profileState.value = UiState.Success(resource.data)
                    is Resource.Error -> _profileState.value = UiState.Error(resource.message ?: "Error")
                }
            }
        }
    }
    
    fun createProfile(
        name: String,
        phone: String,
        contractorId: String,
        identifier: String
    ) {
        viewModelScope.launch {
            val uid = userId ?: run {
                _createState.value = UiState.Error("Not authenticated")
                return@launch
            }
            
            val companion = Companion(
                userId = uid,
                contractorId = contractorId,
                name = name,
                phone = phone,
                identifier = identifier,
                status = CompanionStatus.ACTIVE
            )
            
            companionRepository.createCompanion(companion).collect { resource ->
                when (resource) {
                    is Resource.Loading -> _createState.value = UiState.Loading
                    is Resource.Success -> {
                        resource.data?.let { _createState.value = UiState.Success(it) }
                    }
                    is Resource.Error -> _createState.value = UiState.Error(resource.message ?: "Error")
                }
            }
        }
    }
    
    fun hasProfile(): Boolean {
        val state = _profileState.value
        return state is UiState.Success && state.data != null
    }
}
