package com.relo.appie.testsprite

import com.relo.appie.domain.repository.AuthRepository
import com.relo.appie.presentation.ui.auth.AuthViewModel
import com.relo.appie.util.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.MockitoAnnotations
import org.junit.Before

/**
 * Login Flow Tests
 * Tests for login functionality with email/phone conversion
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LoginFlowTests {
    
    companion object {
        // SECURITY: Use constants for test credentials instead of hardcoded strings
        private const val TEST_PASSWORD = "TestP@ssw0rd123!"
        private const val TEST_PHONE = "9876543210"
        private const val TEST_EMAIL = "test@example.com"
    }
    
    private val testDispatcher = StandardTestDispatcher()
    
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

    @Mock
    private lateinit var appSessionManager: com.relo.appie.data.session.AppSessionManager
    
    private lateinit var viewModel: AuthViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        MockitoAnnotations.openMocks(this)
        
        // Setup default mock behavior for isLoggedIn (called in init)
        `when`(authRepository.isLoggedIn()).thenReturn(false)
        
        viewModel = AuthViewModel(
            authRepository,
            globalUserProfileStore,
            appPreloader,
            locationService,
            locationPersistenceService,
            appSessionManager
        )
    }
    
    @After
    fun tearDown() {
        Dispatchers.resetMain()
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
        advanceUntilIdle()

        verify(authRepository).loginWithEmail(expectedEmail, password)
    }
    
    @Test
    fun `login with email calls repo with email`() = runTest {
        val email = TEST_EMAIL
        val password = TEST_PASSWORD

        `when`(authRepository.loginWithEmail(anyString(), anyString()))
            .thenReturn(flowOf(Resource.Loading()))

        viewModel.login(email, password)
        advanceUntilIdle()

        verify(authRepository).loginWithEmail(email, password)
    }
}
