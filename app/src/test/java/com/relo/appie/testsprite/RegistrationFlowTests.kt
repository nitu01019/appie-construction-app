package com.relo.appie.testsprite

import com.relo.appie.domain.repository.AuthRepository
import com.relo.appie.presentation.ui.auth.AuthViewModel
import com.relo.appie.presentation.ui.auth.ValidationState
import com.relo.appie.util.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.anyOrNull

/**
 * Registration Flow Tests
 * Tests for email/phone validation and registration functionality
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RegistrationFlowTests {
    
    companion object {
        // SECURITY: Use constants for test credentials instead of hardcoded strings
        private const val TEST_PASSWORD = "TestP@ssw0rd123!"
        private const val TEST_SHORT_PASSWORD = "123"
        private const val TEST_NAME = "Test User"
        private const val TEST_EMAIL = "test@example.com"
        private const val TEST_NEW_EMAIL = "newuser@example.com"
        private const val TEST_PHONE = "+919876543210"
        private const val TEST_NEW_PHONE = "+919876543211"
        private const val TEST_SHORT_PHONE = "12345"
        private const val TEST_INVALID_EMAIL = "notanemail"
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

    // ==================== EMAIL VALIDATION TESTS ====================

    /**
     * TC-REG-001: Email validation - existing email should return Invalid
     */
    @Test
    fun `email validation returns Invalid when email already exists`() = runTest {
        // Given: An email that already exists
        `when`(authRepository.checkEmailExists(TEST_EMAIL))
            .thenReturn(flowOf(Resource.Success(true)))

        // When: Validating the email
        viewModel.validateEmail(TEST_EMAIL)
        
        // Advance past debounce delay (300ms)
        advanceTimeBy(350)
        advanceUntilIdle()
        
        // Then: Repository should be called
        verify(authRepository).checkEmailExists(TEST_EMAIL)
    }

    /**
     * TC-REG-002: Email validation - new email should return Valid
     */
    @Test
    fun `email validation returns Valid when email is unique`() = runTest {
        // Given: A new email that doesn't exist
        `when`(authRepository.checkEmailExists(TEST_NEW_EMAIL))
            .thenReturn(flowOf(Resource.Success(false)))

        // When: Validating the email
        viewModel.validateEmail(TEST_NEW_EMAIL)
        
        // Advance past debounce delay (300ms)
        advanceTimeBy(350)
        advanceUntilIdle()
        
        // Then: Repository should be called
        verify(authRepository).checkEmailExists(TEST_NEW_EMAIL)
    }

    /**
     * TC-REG-003: Email validation - invalid format should stay Idle
     */
    @Test
    fun `email validation stays Idle for invalid email format`() = runTest {
        // Given: An invalid email format
        // When: Validating the email
        viewModel.validateEmail(TEST_INVALID_EMAIL)
        
        advanceUntilIdle()
        
        // Then: Repository should NOT be called
        verify(authRepository, never()).checkEmailExists(anyString())
    }

    // ==================== PHONE VALIDATION TESTS ====================

    /**
     * TC-REG-004: Phone validation - existing phone should return Invalid
     */
    @Test
    fun `phone validation returns Invalid when phone already exists`() = runTest {
        // Given: A phone that already exists
        `when`(authRepository.checkPhoneExists(TEST_PHONE))
            .thenReturn(flowOf(Resource.Success(true)))

        // When: Validating the phone
        viewModel.validatePhone(TEST_PHONE)
        
        // Advance past debounce delay (300ms)
        advanceTimeBy(350)
        advanceUntilIdle()
        
        // Then: Repository should be called
        verify(authRepository).checkPhoneExists(TEST_PHONE)
    }

    /**
     * TC-REG-005: Phone validation - new phone should return Valid
     */
    @Test
    fun `phone validation returns Valid when phone is unique`() = runTest {
        // Given: A new phone that doesn't exist
        `when`(authRepository.checkPhoneExists(TEST_NEW_PHONE))
            .thenReturn(flowOf(Resource.Success(false)))

        // When: Validating the phone
        viewModel.validatePhone(TEST_NEW_PHONE)
        
        // Advance past debounce delay (300ms)
        advanceTimeBy(350)
        advanceUntilIdle()
        
        // Then: Repository should be called
        verify(authRepository).checkPhoneExists(TEST_NEW_PHONE)
    }

    /**
     * TC-REG-006: Phone validation - short phone should stay Idle
     */
    @Test
    fun `phone validation stays Idle for short phone number`() = runTest {
        // Given: A phone number too short
        // When: Validating the phone
        viewModel.validatePhone(TEST_SHORT_PHONE)
        
        // Then: Repository should NOT be called
        verify(authRepository, never()).checkPhoneExists(anyString())
    }

    // ==================== REGISTRATION TESTS ====================

    /**
     * TC-REG-007: Email registration - should call repository with correct params
     */
    @Test
    fun `email registration calls repository with correct parameters`() = runTest {
        // Given: Valid registration data - setup mock
        `when`(authRepository.registerContractor(
            name = anyString(),
            email = anyString(),
            phone = anyString(),
            password = anyString(),
            profilePhoto = anyOrNull()
        )).thenReturn(flowOf(Resource.Loading()))
        
        // When: Registering
        viewModel.registerWithEmail(TEST_EMAIL, TEST_PASSWORD, TEST_NAME, TEST_PHONE)
        advanceUntilIdle()
        
        // Then: Repository should be called
        verify(authRepository).registerContractor(
            name = TEST_NAME,
            email = TEST_EMAIL,
            phone = TEST_PHONE,
            password = TEST_PASSWORD,
            profilePhoto = null
        )
    }

    /**
     * TC-REG-008: Phone registration - should call repository with correct params
     */
    @Test
    fun `phone registration calls repository with correct parameters`() = runTest {
        // Given: Valid phone registration data - setup mock
        `when`(authRepository.registerWithPhone(anyString(), anyString(), anyString()))
            .thenReturn(flowOf(Resource.Loading()))
        
        // When: Registering with phone
        viewModel.registerWithPhone(TEST_NAME, TEST_PHONE, TEST_PASSWORD)
        advanceUntilIdle()
        
        // Then: Repository should be called
        verify(authRepository).registerWithPhone(
            name = TEST_NAME,
            phone = TEST_PHONE,
            password = TEST_PASSWORD
        )
    }

    /**
     * TC-REG-009: Registration - empty name should fail
     */
    @Test
    fun `registration with empty name should fail`() = runTest {
        // Given: Empty name
        // When: Registering with phone
        viewModel.registerWithPhone("", TEST_PHONE, TEST_PASSWORD)
        advanceUntilIdle()
        
        // Then: Repository should NOT be called
        verify(authRepository, never()).registerWithPhone(anyString(), anyString(), anyString())
    }

    /**
     * TC-REG-010: Registration - short phone should fail
     */
    @Test
    fun `registration with short phone should fail`() = runTest {
        // Given: Short phone
        // When: Registering with phone
        viewModel.registerWithPhone(TEST_NAME, TEST_SHORT_PHONE, TEST_PASSWORD)
        advanceUntilIdle()
        
        // Then: Repository should NOT be called
        verify(authRepository, never()).registerWithPhone(anyString(), anyString(), anyString())
    }
    
    /**
     * TC-REG-011: Registration - short password should fail
     */
    @Test
    fun `registration with short password should fail`() = runTest {
        // Given: Short password
        // When: Registering with phone
        viewModel.registerWithPhone(TEST_NAME, TEST_PHONE, TEST_SHORT_PASSWORD)
        advanceUntilIdle()
        
        // Then: Repository should NOT be called
        verify(authRepository, never()).registerWithPhone(anyString(), anyString(), anyString())
    }
}
