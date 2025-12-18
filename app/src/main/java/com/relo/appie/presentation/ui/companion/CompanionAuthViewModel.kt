package com.relo.appie.presentation.ui.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.relo.appie.domain.model.UiState
import com.relo.appie.domain.model.Worker
import com.relo.appie.domain.repository.WorkerRepository
import com.relo.appie.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CompanionAuthViewModel @Inject constructor(
    private val workerRepository: WorkerRepository
) : ViewModel() {

    private val _loginState = MutableStateFlow<UiState<Worker>>(UiState.Empty)
    val loginState: StateFlow<UiState<Worker>> = _loginState.asStateFlow()
    
    // Step 1: Check if phone number exists
    private val _phoneCheckState = MutableStateFlow<UiState<Boolean>>(UiState.Empty)
    val phoneCheckState: StateFlow<UiState<Boolean>> = _phoneCheckState.asStateFlow()

    fun checkPhoneNumber(phone: String) {
        viewModelScope.launch {
            _phoneCheckState.value = UiState.Loading
            workerRepository.getWorkerByPhone(phone).collect { resource ->
                when (resource) {
                    is Resource.Success -> _phoneCheckState.value = UiState.Success(true)
                    is Resource.Error -> _phoneCheckState.value = UiState.Error(resource.message ?: "Number not found")
                    is Resource.Loading -> _phoneCheckState.value = UiState.Loading
                }
            }
        }
    }
    
    fun verifyOtp(phone: String, otp: String) {
        viewModelScope.launch {
            _loginState.value = UiState.Loading
            workerRepository.verifyOtp(phone, otp).collect { resource ->
                when (resource) {
                    is Resource.Success -> {
                        resource.data?.let {
                            _loginState.value = UiState.Success(it)
                        } ?: run {
                             _loginState.value = UiState.Error("Unknown error")
                        }
                    }
                    is Resource.Error -> {
                        _loginState.value = UiState.Error(resource.message ?: "Verification failed")
                    }
                    is Resource.Loading -> {
                         _loginState.value = UiState.Loading
                    }
                }
            }
        }
    }
    
    fun resetState() {
        _loginState.value = UiState.Empty
        _phoneCheckState.value = UiState.Empty
    }
}
