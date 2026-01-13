package com.relo.appie.testsprite

import com.relo.appie.domain.repository.AuthRepository
import com.relo.appie.presentation.ui.auth.AuthViewModel
import com.relo.appie.util.Resource
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.MockitoAnnotations
import org.junit.Before

/**
 * Login Flow Tests
 * Tests for login functionality with email/phone conversion
 */
class LoginFlowTests {
    
    companion object {
        // SECURITY: Use constants for test credentials instead of hardcoded strings
        private const val TEST_PASSWORD = "TestP@ssw0rd123!"
        private const val TEST_PHONE = "9876543210"
        private const val TEST_EMAIL = "test@example.com"
    }
    @Mock
    private lateinit var authRepository: AuthRepository
    
    @Mock
    private lateinit var globalUserProfileStore: com.relo.appie.data.cache.GlobalUserProfileStore
    
    @Mock
    private lateinit var appPreloader: com.relo.appie.data.cache.AppPreloader

    @Mock
    private lateinit var locationService: com.relo.appie.features.contractor_location.LocationService

    @Mock
    private lateinit var locationPersistenceService: com.relo.appie.features.contractor_location.LocationPersistenceService
    
    private lateinit var viewModel: AuthViewModel

    @Before
    fun setup() {
        MockitoAnnotations.openMocks(this)
        viewModel = AuthViewModel(authRepository, globalUserProfileStore, appPreloader, locationService, locationPersistenceService)
    }

    @Test
    fun `login with plain phone number converts to dummy email and calls repo`() = runTest {
        val phone = TEST_PHONE
        val password = TEST_PASSWORD
        // Expected normalization: 9876543210 -> 9876543210@appie.local
        val expectedEmail = "${TEST_PHONE}@appie.local"
        
        `when`(authRepository.loginWithEmail(anyString(), anyString()))
            .thenReturn(flowOf(Resource.Loading()))

        viewModel.login(phone, password)

        verify(authRepository).loginWithEmail(expectedEmail, password)
    }
    
    @Test
    fun `login with email calls repo with email`() = runTest {
        val email = TEST_EMAIL
        val password = TEST_PASSWORD

        `when`(authRepository.loginWithEmail(anyString(), anyString()))
            .thenReturn(flowOf(Resource.Loading()))

        viewModel.login(email, password)

        verify(authRepository).loginWithEmail(email, password)
    }
}
