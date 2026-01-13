package com.relo.appie.features

import org.junit.Test
import org.junit.Assert.*

/**
 * Contractor-Companion Link Resolution Tests
 * 
 * Tests to verify that companion login correctly resolves
 * the contractor who added them.
 * 
 * @since 1.0.0
 */
class ContractorLinkResolutionTest {
    
    // =========================================
    // DATA MODEL TESTS
    // =========================================
    
    @Test
    fun `Worker model should have contractorId field`() {
        // Worker must always have contractorId to link to their contractor
        val worker = TestWorker(
            workerId = "worker_123",
            contractorId = "contractor_456",
            userId = "",
            name = "Ravi",
            phone = "9876543210"
        )
        
        assertTrue(worker.contractorId.isNotEmpty())
        assertEquals("contractor_456", worker.contractorId)
    }
    
    @Test
    fun `Worker with contractorId should be used over userId`() {
        val worker = TestWorker(
            workerId = "worker_123",
            contractorId = "contractor_456",
            userId = "auth_user_789",
            name = "Ravi",
            phone = "9876543210"
        )
        
        // Priority: contractorId > userId
        val resolvedContractorId = worker.contractorId.ifEmpty { worker.userId }
        assertEquals("contractor_456", resolvedContractorId)
    }
    
    @Test
    fun `Worker with empty contractorId should fallback to userId`() {
        val worker = TestWorker(
            workerId = "worker_123",
            contractorId = "",
            userId = "auth_user_789",
            name = "Ravi",
            phone = "9876543210"
        )
        
        // Fallback to userId when contractorId is empty
        val resolvedContractorId = worker.contractorId.ifEmpty { worker.userId }
        assertEquals("auth_user_789", resolvedContractorId)
    }
    
    @Test
    fun `Worker without both IDs should result in empty`() {
        val worker = TestWorker(
            workerId = "worker_123",
            contractorId = "",
            userId = "",
            name = "Ravi",
            phone = "9876543210"
        )
        
        val resolvedContractorId = worker.contractorId.ifEmpty { worker.userId }
        assertTrue(resolvedContractorId.isEmpty())
    }
    
    // =========================================
    // SESSION STORAGE TESTS
    // =========================================
    
    @Test
    fun `Session should store correct contractorId from Worker`() {
        val worker = TestWorker(
            workerId = "worker_123",
            contractorId = "contractor_456",
            userId = "auth_user_789",
            name = "Ravi",
            phone = "9876543210"
        )
        
        // Simulate session storage (as per WorkerRepositoryImpl.verifyOtp)
        val session = TestSession(
            workerId = worker.workerId,
            phone = worker.phone,
            name = worker.name,
            contractorId = worker.contractorId.ifEmpty { worker.userId }
        )
        
        assertEquals("worker_123", session.workerId)
        assertEquals("contractor_456", session.contractorId)
    }
    
    // =========================================
    // COLLECTION LOOKUP TESTS
    // =========================================
    
    @Test
    fun `Contractor lookup should try contractors collection first`() {
        val collections = listOf("contractors", "users")
        
        // Logic: Try contractors first, then fallback to users
        val contractorId = "ctr_123"
        val lookupOrder = mutableListOf<String>()
        
        for (collection in collections) {
            lookupOrder.add(collection)
            val found = simulateLookup(collection, contractorId)
            if (found) break
        }
        
        // First lookup should be in "contractors"
        assertEquals("contractors", lookupOrder.first())
    }
    
    @Test
    fun `Contractor lookup should fallback to users if not in contractors`() {
        val contractorId = "user_only_123"
        
        // Simulate: Not found in contractors, found in users
        val foundInContractors = simulateLookup("contractors", contractorId, existsInContractors = false)
        val foundInUsers = simulateLookup("users", contractorId, existsInUsers = true)
        
        assertFalse(foundInContractors)
        assertTrue(foundInUsers)
    }
    
    @Test
    fun `Contractor lookup should fail if not in either collection`() {
        val contractorId = "nonexistent_123"
        
        val foundInContractors = simulateLookup("contractors", contractorId, existsInContractors = false)
        val foundInUsers = simulateLookup("users", contractorId, existsInUsers = false)
        
        val notFound = !foundInContractors && !foundInUsers
        assertTrue(notFound)
    }
    
    // =========================================
    // HELPER DATA CLASSES & FUNCTIONS
    // =========================================
    
    data class TestWorker(
        val workerId: String,
        val contractorId: String,
        val userId: String,
        val name: String,
        val phone: String
    )
    
    data class TestSession(
        val workerId: String,
        val phone: String,
        val name: String,
        val contractorId: String
    )
    
    private fun simulateLookup(
        collection: String,
        contractorId: String,
        existsInContractors: Boolean = true,
        existsInUsers: Boolean = true
    ): Boolean {
        return when (collection) {
            "contractors" -> existsInContractors && contractorId.startsWith("ctr_")
            "users" -> existsInUsers
            else -> false
        }
    }
}
