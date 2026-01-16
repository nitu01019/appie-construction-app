package com.relo.appie.data.service

import com.relo.appie.domain.model.DailyWorkerCount
import com.relo.appie.domain.model.MonthlyWorkerSummary
import org.junit.Assert.*
import org.junit.Test

/**
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * DAILY WORKER COUNT TESTS
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 * 
 * Unit tests for DailyWorkerCount model and calculations.
 * 
 * ═══════════════════════════════════════════════════════════════════════════════════════════════════
 */
class DailyWorkerCountTest {
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // CALCULATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `calculateTotals should compute correct total workers`() {
        // Given
        val count = DailyWorkerCount(
            maleWorkerCount = 5,
            femaleWorkerCount = 3,
            masonCount = 2
        )
        
        // When
        val calculated = count.calculateTotals()
        
        // Then
        assertEquals("Total workers should be 10", 10, calculated.totalWorkers)
    }
    
    @Test
    fun `calculateTotals should compute correct male worker total wage`() {
        // Given
        val count = DailyWorkerCount(
            maleWorkerCount = 5,
            maleWorkerDailyWage = 500.0
        )
        
        // When
        val calculated = count.calculateTotals()
        
        // Then
        assertEquals("Male total wage should be 2500", 2500.0, calculated.maleWorkerTotalWage, 0.01)
    }
    
    @Test
    fun `calculateTotals should compute correct female worker total wage`() {
        // Given
        val count = DailyWorkerCount(
            femaleWorkerCount = 3,
            femaleWorkerDailyWage = 400.0
        )
        
        // When
        val calculated = count.calculateTotals()
        
        // Then
        assertEquals("Female total wage should be 1200", 1200.0, calculated.femaleWorkerTotalWage, 0.01)
    }
    
    @Test
    fun `calculateTotals should compute correct mason total wage`() {
        // Given
        val count = DailyWorkerCount(
            masonCount = 2,
            masonDailyWage = 800.0
        )
        
        // When
        val calculated = count.calculateTotals()
        
        // Then
        assertEquals("Mason total wage should be 1600", 1600.0, calculated.masonTotalWage, 0.01)
    }
    
    @Test
    fun `calculateTotals should compute correct grand total wage`() {
        // Given
        val count = DailyWorkerCount(
            maleWorkerCount = 5,
            maleWorkerDailyWage = 500.0,
            femaleWorkerCount = 3,
            femaleWorkerDailyWage = 400.0,
            masonCount = 2,
            masonDailyWage = 800.0
        )
        
        // When
        val calculated = count.calculateTotals()
        
        // Then: 2500 + 1200 + 1600 = 5300
        assertEquals("Total wage should be 5300", 5300.0, calculated.totalWageForDay, 0.01)
    }
    
    @Test
    fun `calculateTotals with zero counts should return zeros`() {
        // Given
        val count = DailyWorkerCount()
        
        // When
        val calculated = count.calculateTotals()
        
        // Then
        assertEquals("Total workers should be 0", 0, calculated.totalWorkers)
        assertEquals("Total wage should be 0", 0.0, calculated.totalWageForDay, 0.01)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // VALIDATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `isValid should return true when at least one worker exists`() {
        // Given
        val count = DailyWorkerCount(maleWorkerCount = 1)
        
        // When/Then
        assertTrue("Should be valid with 1 worker", count.calculateTotals().isValid())
    }
    
    @Test
    fun `isValid should return false when no workers`() {
        // Given
        val count = DailyWorkerCount()
        
        // When/Then
        assertFalse("Should be invalid with 0 workers", count.isValid())
    }
    
    @Test
    fun `isValid should return true with only female workers`() {
        // Given
        val count = DailyWorkerCount(femaleWorkerCount = 2)
        
        // When/Then
        assertTrue("Should be valid with female workers only", count.calculateTotals().isValid())
    }
    
    @Test
    fun `isValid should return true with only masons`() {
        // Given
        val count = DailyWorkerCount(masonCount = 1)
        
        // When/Then
        assertTrue("Should be valid with masons only", count.calculateTotals().isValid())
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // NOTIFICATION SUMMARY TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `getNotificationSummary should format all categories`() {
        // Given
        val count = DailyWorkerCount(
            maleWorkerCount = 5,
            femaleWorkerCount = 3,
            masonCount = 2
        ).calculateTotals()
        
        // When
        val summary = count.getNotificationSummary()
        
        // Then
        assertTrue("Should contain Male", summary.contains("5 Male"))
        assertTrue("Should contain Female", summary.contains("3 Female"))
        assertTrue("Should contain Mason", summary.contains("2 Mason"))
    }
    
    @Test
    fun `getNotificationSummary should skip zero counts`() {
        // Given
        val count = DailyWorkerCount(
            maleWorkerCount = 5,
            femaleWorkerCount = 0,
            masonCount = 2
        ).calculateTotals()
        
        // When
        val summary = count.getNotificationSummary()
        
        // Then
        assertTrue("Should contain Male", summary.contains("5 Male"))
        assertFalse("Should not contain Female", summary.contains("Female"))
        assertTrue("Should contain Mason", summary.contains("2 Mason"))
    }
    
    @Test
    fun `getWageSummary should format with rupee symbol`() {
        // Given
        val count = DailyWorkerCount(
            maleWorkerCount = 10,
            maleWorkerDailyWage = 500.0
        ).calculateTotals()
        
        // When
        val summary = count.getWageSummary()
        
        // Then
        assertEquals("Should format as ₹5000", "₹5000", summary)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // COMPANION OBJECT TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `createEmpty should generate correct ID`() {
        // Given
        val projectId = "proj_123"
        val companionId = "comp_456"
        val dateString = "2024-01-15"
        
        // When
        val count = DailyWorkerCount.createEmpty(
            projectId = projectId,
            projectName = "Test Project",
            companionId = companionId,
            companionName = "Test Companion",
            managerId = "manager_789",
            dateString = dateString
        )
        
        // Then
        assertEquals("ID should be formatted correctly", 
            "proj_123_2024-01-15_comp_456", count.id)
    }
    
    @Test
    fun `createEmpty should set all provided fields`() {
        // When
        val count = DailyWorkerCount.createEmpty(
            projectId = "proj_123",
            projectName = "Alpha Project",
            companionId = "comp_456",
            companionName = "John Doe",
            managerId = "manager_789",
            dateString = "2024-01-15"
        )
        
        // Then
        assertEquals("Project ID", "proj_123", count.projectId)
        assertEquals("Project name", "Alpha Project", count.projectName)
        assertEquals("Companion ID", "comp_456", count.companionId)
        assertEquals("Companion name", "John Doe", count.companionName)
        assertEquals("Manager ID", "manager_789", count.managerId)
        assertEquals("Date string", "2024-01-15", count.dateString)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // EDGE CASE TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `calculateTotals with large numbers should not overflow`() {
        // Given
        val count = DailyWorkerCount(
            maleWorkerCount = 1000,
            maleWorkerDailyWage = 10000.0,
            femaleWorkerCount = 1000,
            femaleWorkerDailyWage = 10000.0,
            masonCount = 1000,
            masonDailyWage = 10000.0
        )
        
        // When
        val calculated = count.calculateTotals()
        
        // Then: Each category = 10,000,000, total = 30,000,000
        assertEquals("Total should be 30 million", 30000000.0, calculated.totalWageForDay, 0.01)
        assertEquals("Total workers should be 3000", 3000, calculated.totalWorkers)
    }
    
    @Test
    fun `calculateTotals with decimal wages should be precise`() {
        // Given
        val count = DailyWorkerCount(
            maleWorkerCount = 3,
            maleWorkerDailyWage = 499.50
        )
        
        // When
        val calculated = count.calculateTotals()
        
        // Then: 3 × 499.50 = 1498.50
        assertEquals("Should handle decimals", 1498.50, calculated.maleWorkerTotalWage, 0.01)
    }
    
    @Test
    fun `empty notification summary should show no workers`() {
        // Given
        val count = DailyWorkerCount()
        
        // When
        val summary = count.getNotificationSummary()
        
        // Then
        assertTrue("Empty should return empty or default", 
            summary.isEmpty() || summary == "No workers")
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    // MONTHLY SUMMARY TESTS
    // ═══════════════════════════════════════════════════════════════════════════════════════════════
    
    @Test
    fun `MonthlyWorkerSummary should aggregate correctly`() {
        // Given: Simulated aggregation
        val totalMaleDays = 150
        val totalFemaleDays = 100
        val totalMasonDays = 50
        val totalMaleWages = 75000.0
        val totalFemaleWages = 40000.0
        val totalMasonWages = 40000.0
        
        val summary = MonthlyWorkerSummary(
            projectId = "proj_123",
            month = 1,
            year = 2024,
            totalMaleWorkerDays = totalMaleDays,
            totalFemaleWorkerDays = totalFemaleDays,
            totalMasonDays = totalMasonDays,
            totalMaleWages = totalMaleWages,
            totalFemaleWages = totalFemaleWages,
            totalMasonWages = totalMasonWages,
            grandTotalWorkerDays = totalMaleDays + totalFemaleDays + totalMasonDays,
            grandTotalWages = totalMaleWages + totalFemaleWages + totalMasonWages
        )
        
        // Then
        assertEquals("Grand total workers", 300, summary.grandTotalWorkerDays)
        assertEquals("Grand total wages", 155000.0, summary.grandTotalWages, 0.01)
    }
    
    @Test
    fun `MonthlyWorkerSummary with empty breakdown should have zero totals`() {
        // Given
        val summary = MonthlyWorkerSummary(
            projectId = "proj_123",
            month = 1,
            year = 2024
        )
        
        // Then
        assertEquals("Zero workers", 0, summary.grandTotalWorkerDays)
        assertEquals("Zero wages", 0.0, summary.grandTotalWages, 0.01)
        assertTrue("Empty breakdown", summary.dailyBreakdown.isEmpty())
    }
}
