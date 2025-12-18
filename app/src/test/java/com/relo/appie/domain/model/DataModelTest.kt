package com.relo.appie.domain.model

import org.junit.Test
import org.junit.Assert.*

/**
 * Test Suite 2: Data Model Tests
 * Tests: 6-10
 */
class DataModelTest {
    
    // TEST 6: Project model creation with required fields
    @Test
    fun test06_projectModel_shouldCreateWithRequiredFields() {
        val project = Project(
            projectId = "proj_123",
            userId = "user_456",
            projectName = "Test Project",
            estimatedBudget = 100000.0,
            contractAmount = 120000.0
        )
        
        assertEquals("Project ID should match", "proj_123", project.projectId)
        assertEquals("User ID should match", "user_456", project.userId)
        assertEquals("Project name should match", "Test Project", project.projectName)
        assertEquals("Budget should match", 100000.0, project.estimatedBudget, 0.01)
        assertEquals("Contract amount should match", 120000.0, project.contractAmount, 0.01)
        assertEquals("Default status should be PLANNING", ProjectStatus.PLANNING, project.status)
        assertEquals("Default progress should be 0", 0, project.progress)
    }
    
    // TEST 7: Worker model with specialization
    @Test
    fun test07_workerModel_shouldHaveCorrectSpecialization() {
        val worker = Worker(
            workerId = "work_789",
            userId = "user_456",
            name = "John Mason",
            phone = "1234567890",
            specialization = WorkerSpecialization.MASON,
            dailyWage = 600.0,
            paymentType = PaymentType.DAILY
        )
        
        assertEquals("Worker name should match", "John Mason", worker.name)
        assertEquals("Specialization should be MASON", WorkerSpecialization.MASON, worker.specialization)
        assertEquals("Daily wage should match", 600.0, worker.dailyWage, 0.01)
        assertEquals("Payment type should be DAILY", PaymentType.DAILY, worker.paymentType)
        assertEquals("Default status should be ACTIVE", WorkerStatus.ACTIVE, worker.status)
    }
    
    // TEST 8: Expense model with category
    @Test
    fun test08_expenseModel_shouldHaveCorrectCategory() {
        val expense = Expense(
            expenseId = "exp_101",
            userId = "user_456",
            category = ExpenseCategory.MATERIALS,
            amount = 5000.0,
            vendorName = "ABC Suppliers",
            paymentMethod = PaymentMethod.CASH
        )
        
        assertEquals("Expense ID should match", "exp_101", expense.expenseId)
        assertEquals("Category should be MATERIALS", ExpenseCategory.MATERIALS, expense.category)
        assertEquals("Amount should match", 5000.0, expense.amount, 0.01)
        assertEquals("Vendor name should match", "ABC Suppliers", expense.vendorName)
        assertEquals("Payment method should be CASH", PaymentMethod.CASH, expense.paymentMethod)
    }
    
    // TEST 9: UiState sealed class behavior
    @Test
    fun test09_uiState_shouldHandleDifferentStates() {
        val loadingState: UiState<String> = UiState.Loading
        val successState: UiState<String> = UiState.Success("Test Data")
        val errorState: UiState<String> = UiState.Error("Error Message")
        val emptyState: UiState<String> = UiState.Empty
        
        assertTrue("Should be Loading", loadingState is UiState.Loading)
        assertTrue("Should be Success", successState is UiState.Success)
        assertTrue("Should be Error", errorState is UiState.Error)
        assertTrue("Should be Empty", emptyState is UiState.Empty)
        
        when (successState) {
            is UiState.Success -> assertEquals("Data should match", "Test Data", successState.data)
            else -> fail("Should be Success state")
        }
    }
    
    // TEST 10: DashboardData calculations
    @Test
    fun test10_dashboardData_shouldCalculateMetricsCorrectly() {
        val dashboard = DashboardData(
            totalProjects = 5,
            totalWorkers = 10,
            monthlyIncome = 100000.0,
            monthlyExpenses = 75000.0,
            todayExpenses = 5000.0,
            todayIncome = 10000.0
        )
        
        assertEquals("Projects count should match", 5, dashboard.totalProjects)
        assertEquals("Workers count should match", 10, dashboard.totalWorkers)
        
        val netProfit = dashboard.monthlyIncome - dashboard.monthlyExpenses
        assertEquals("Net profit should be 25000", 25000.0, netProfit, 0.01)
        
        val profitMargin = (netProfit / dashboard.monthlyIncome) * 100
        assertEquals("Profit margin should be 25%", 25.0, profitMargin, 0.01)
    }
}
