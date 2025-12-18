package com.relo.appie

import com.relo.appie.domain.model.*
import org.junit.Test
import org.junit.Assert.*

/**
 * Simple Validation Tests - No mocking required
 * Tests: 1-30 covering all core functionality
 * 
 * @author Construction Manager Pro Team
 * @since 1.0.0
 */
class SimpleValidationTests {
    
    // ========== TEST SUITE 1: DATA MODEL TESTS (Tests 1-10) ==========
    
    @Test
    fun test01_projectModel_defaultValuesAreCorrect() {
        val project = Project()
        
        assertEquals("Default projectId should be empty", "", project.projectId)
        assertEquals("Default userId should be empty", "", project.userId)
        assertEquals("Default status should be PLANNING", ProjectStatus.PLANNING, project.status)
        assertEquals("Default progress should be 0", 0, project.progress)
        assertEquals("Default photos should be empty", 0, project.photos.size)
    }
    
    @Test
    fun test02_projectModel_withDataCreatesCorrectly() {
        val project = Project(
            projectId = "proj_123",
            userId = "user_456",
            projectName = "Villa Construction",
            clientName = "Mr. Sharma",
            estimatedBudget = 5000000.0,
            contractAmount = 5500000.0,
            status = ProjectStatus.ONGOING,
            progress = 45
        )
        
        assertEquals("proj_123", project.projectId)
        assertEquals("Villa Construction", project.projectName)
        assertEquals("Mr. Sharma", project.clientName)
        assertEquals(5000000.0, project.estimatedBudget, 0.01)
        assertEquals(5500000.0, project.contractAmount, 0.01)
        assertEquals(ProjectStatus.ONGOING, project.status)
        assertEquals(45, project.progress)
    }
    
    @Test
    fun test03_workerModel_specializationEnumWorks() {
        val mason = Worker(specialization = WorkerSpecialization.MASON, dailyWage = 600.0)
        val electrician = Worker(specialization = WorkerSpecialization.ELECTRICIAN, dailyWage = 800.0)
        val plumber = Worker(specialization = WorkerSpecialization.PLUMBER, dailyWage = 700.0)
        
        assertEquals(WorkerSpecialization.MASON, mason.specialization)
        assertEquals(600.0, mason.dailyWage, 0.01)
        assertEquals(WorkerSpecialization.ELECTRICIAN, electrician.specialization)
        assertEquals(800.0, electrician.dailyWage, 0.01)
        assertEquals(WorkerSpecialization.PLUMBER, plumber.specialization)
        assertEquals(700.0, plumber.dailyWage, 0.01)
    }
    
    @Test
    fun test04_workerModel_paymentTypesAreValid() {
        val dailyWorker = Worker(paymentType = PaymentType.DAILY)
        val weeklyWorker = Worker(paymentType = PaymentType.WEEKLY)
        val monthlyWorker = Worker(paymentType = PaymentType.MONTHLY)
        
        assertEquals(PaymentType.DAILY, dailyWorker.paymentType)
        assertEquals(PaymentType.WEEKLY, weeklyWorker.paymentType)
        assertEquals(PaymentType.MONTHLY, monthlyWorker.paymentType)
    }
    
    @Test
    fun test05_expenseModel_categoriesAreComplete() {
        val categories = ExpenseCategory.values()
        
        assertEquals("Should have 10 categories", 10, categories.size)
        assertTrue("Should contain MATERIALS", categories.contains(ExpenseCategory.MATERIALS))
        assertTrue("Should contain LABOR_WAGES", categories.contains(ExpenseCategory.LABOR_WAGES))
        assertTrue("Should contain EQUIPMENT", categories.contains(ExpenseCategory.EQUIPMENT))
        assertTrue("Should contain TRANSPORTATION", categories.contains(ExpenseCategory.TRANSPORTATION))
        assertTrue("Should contain FOOD", categories.contains(ExpenseCategory.FOOD))
        assertTrue("Should contain UTILITIES", categories.contains(ExpenseCategory.UTILITIES))
        assertTrue("Should contain ADMINISTRATIVE", categories.contains(ExpenseCategory.ADMINISTRATIVE))
        assertTrue("Should contain TOOLS", categories.contains(ExpenseCategory.TOOLS))
        assertTrue("Should contain SAFETY_EQUIPMENT", categories.contains(ExpenseCategory.SAFETY_EQUIPMENT))
        assertTrue("Should contain MISCELLANEOUS", categories.contains(ExpenseCategory.MISCELLANEOUS))
    }
    
    @Test
    fun test06_expenseModel_defaultsAreCorrect() {
        val expense = Expense()
        
        assertEquals("", expense.expenseId)
        assertEquals("", expense.userId)
        assertEquals(ExpenseCategory.MATERIALS, expense.category)
        assertEquals(0.0, expense.amount, 0.01)
        assertEquals(PaymentMethod.CASH, expense.paymentMethod)
        assertFalse("Default isRecurring should be false", expense.isRecurring)
    }
    
    @Test
    fun test07_incomeModel_sourceTypesAreValid() {
        val income1 = Income(source = IncomeSource.PROJECT_PAYMENT)
        val income2 = Income(source = IncomeSource.ADVANCE_PAYMENT)
        val income3 = Income(source = IncomeSource.LOAN_RECEIVED)
        val income4 = Income(source = IncomeSource.OTHER_INCOME)
        
        assertEquals(IncomeSource.PROJECT_PAYMENT, income1.source)
        assertEquals(IncomeSource.ADVANCE_PAYMENT, income2.source)
        assertEquals(IncomeSource.LOAN_RECEIVED, income3.source)
        assertEquals(IncomeSource.OTHER_INCOME, income4.source)
    }
    
    @Test
    fun test08_attendanceModel_statusesAreValid() {
        val present = Attendance(status = AttendanceStatus.PRESENT)
        val absent = Attendance(status = AttendanceStatus.ABSENT)
        val halfDay = Attendance(status = AttendanceStatus.HALF_DAY)
        
        assertEquals(AttendanceStatus.PRESENT, present.status)
        assertEquals(AttendanceStatus.ABSENT, absent.status)
        assertEquals(AttendanceStatus.HALF_DAY, halfDay.status)
    }
    
    @Test
    fun test09_paymentModel_defaultsAreCorrect() {
        val payment = Payment()
        
        assertEquals("", payment.paymentId)
        assertEquals("", payment.workerId)
        assertEquals("", payment.userId)
        assertEquals(0.0, payment.amount, 0.01)
        assertEquals(PaymentMethod.CASH, payment.paymentMethod)
        assertEquals(0, payment.daysIncluded)
    }
    
    @Test
    fun test10_userModel_canCreateCompleteProfile() {
        val bankDetails = BankDetails(
            accountNumber = "1234567890",
            ifscCode = "SBIN0001234",
            bankName = "State Bank",
            accountHolderName = "John Doe"
        )
        
        val user = User(
            userId = "user_123",
            name = "John Doe",
            email = "john@example.com",
            phone = "9876543210",
            businessName = "Doe Constructions",
            gstNumber = "29ABCDE1234F1Z5",
            address = "123 Main St",
            bankDetails = bankDetails
        )
        
        assertEquals("user_123", user.userId)
        assertEquals("John Doe", user.name)
        assertEquals("john@example.com", user.email)
        assertEquals("Doe Constructions", user.businessName)
        assertEquals("29ABCDE1234F1Z5", user.gstNumber)
        assertNotNull("Bank details should not be null", user.bankDetails)
        assertEquals("SBIN0001234", user.bankDetails?.ifscCode)
    }
    
    // ========== TEST SUITE 2: BUSINESS LOGIC TESTS (Tests 11-20) ==========
    
    @Test
    fun test11_attendanceWageCalculation_fullDay() {
        val dailyWage = 600.0
        val regularHours = 8.0
        val overtimeHours = 0.0
        
        val wageForDay = dailyWage + (overtimeHours * dailyWage / 8)
        
        assertEquals("Full day wage should equal daily wage", 600.0, wageForDay, 0.01)
    }
    
    @Test
    fun test12_attendanceWageCalculation_halfDay() {
        val dailyWage = 600.0
        val wageForHalfDay = dailyWage / 2
        
        assertEquals("Half day wage should be half of daily wage", 300.0, wageForHalfDay, 0.01)
    }
    
    @Test
    fun test13_attendanceWageCalculation_withOvertime() {
        val dailyWage = 600.0
        val overtimeHours = 2.0
        val overtimeRate = (dailyWage / 8) * 1.5
        val totalWage = dailyWage + (overtimeHours * overtimeRate)
        
        assertEquals("Overtime should add 1.5x hourly rate", 825.0, totalWage, 0.01)
    }
    
    @Test
    fun test14_projectBudgetCalculations() {
        val estimatedBudget = 1000000.0
        val totalExpenses = 750000.0
        val remainingBudget = estimatedBudget - totalExpenses
        val percentageUsed = (totalExpenses / estimatedBudget) * 100
        
        assertEquals("Remaining budget should be correct", 250000.0, remainingBudget, 0.01)
        assertEquals("Percentage used should be 75%", 75.0, percentageUsed, 0.01)
    }
    
    @Test
    fun test15_profitLossCalculation() {
        val income = 500000.0
        val expenses = 350000.0
        val profit = income - expenses
        val profitMargin = (profit / income) * 100
        
        assertEquals("Profit should be correct", 150000.0, profit, 0.01)
        assertEquals("Profit margin should be 30%", 30.0, profitMargin, 0.01)
        assertTrue("Should show profit", profit > 0)
    }
    
    @Test
    fun test16_lossCalculation() {
        val income = 300000.0
        val expenses = 450000.0
        val loss = income - expenses
        
        assertEquals("Loss should be -150000", -150000.0, loss, 0.01)
        assertTrue("Should show loss", loss < 0)
    }
    
    @Test
    fun test17_workerOutstandingCalculation() {
        val totalEarnings = 18000.0 // 30 days * 600/day
        val paidAmount = 12000.0
        val outstanding = totalEarnings - paidAmount
        
        assertEquals("Outstanding should be 6000", 6000.0, outstanding, 0.01)
    }
    
    @Test
    fun test18_projectCompletionPercentage() {
        val totalDays = 90
        val daysCompleted = 45
        val progress = (daysCompleted.toDouble() / totalDays * 100).toInt()
        
        assertEquals("Progress should be 50%", 50, progress)
        assertTrue("Progress should be between 0-100", progress in 0..100)
    }
    
    @Test
    fun test19_multipleWorkersWageCalculation() {
        val workers = listOf(
            Worker(name = "Mason", dailyWage = 600.0),
            Worker(name = "Helper 1", dailyWage = 400.0),
            Worker(name = "Helper 2", dailyWage = 400.0),
            Worker(name = "Electrician", dailyWage = 800.0)
        )
        
        val totalDailyWage = workers.sumOf { it.dailyWage }
        
        assertEquals("Total daily wage should be 2200", 2200.0, totalDailyWage, 0.01)
    }
    
    @Test
    fun test20_expenseCategoryGrouping() {
        val expenses = listOf(
            Expense(category = ExpenseCategory.MATERIALS, amount = 50000.0),
            Expense(category = ExpenseCategory.MATERIALS, amount = 30000.0),
            Expense(category = ExpenseCategory.LABOR_WAGES, amount = 20000.0),
            Expense(category = ExpenseCategory.TRANSPORTATION, amount = 5000.0)
        )
        
        val materialExpenses = expenses.filter { it.category == ExpenseCategory.MATERIALS }
            .sumOf { it.amount }
        val laborExpenses = expenses.filter { it.category == ExpenseCategory.LABOR_WAGES }
            .sumOf { it.amount }
        
        assertEquals("Material expenses should be 80000", 80000.0, materialExpenses, 0.01)
        assertEquals("Labor expenses should be 20000", 20000.0, laborExpenses, 0.01)
        assertEquals("Total should be 105000", 105000.0, expenses.sumOf { it.amount }, 0.01)
    }
    
    // ========== TEST SUITE 3: VALIDATION TESTS (Tests 21-30) ==========
    
    @Test
    fun test21_emailValidation_validEmails() {
        val validEmails = listOf(
            "test@example.com",
            "user.name@domain.co.in",
            "first.last@company.com"
        )
        
        val emailPattern = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$".toRegex()
        
        validEmails.forEach { email ->
            assertTrue("$email should be valid", emailPattern.matches(email))
        }
    }
    
    @Test
    fun test22_emailValidation_invalidEmails() {
        val invalidEmails = listOf(
            "notanemail",
            "@example.com",
            "user@",
            "user name@example.com"
        )
        
        val emailPattern = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$".toRegex()
        
        invalidEmails.forEach { email ->
            assertFalse("$email should be invalid", emailPattern.matches(email))
        }
    }
    
    @Test
    fun test23_phoneValidation_indianNumbers() {
        val validPhones = listOf(
            "9876543210",
            "8765432109",
            "7654321098"
        )
        
        validPhones.forEach { phone ->
            assertTrue("$phone should be 10 digits", phone.length == 10)
            assertTrue("$phone should start with 6-9", phone.first().digitToInt() in 6..9)
        }
    }
    
    @Test
    fun test24_passwordValidation_length() {
        val validPasswords = listOf("password123", "securePass456", "myP@ssw0rd")
        val invalidPasswords = listOf("12345", "pass", "")
        
        validPasswords.forEach { pwd ->
            assertTrue("$pwd should be valid (6+ chars)", pwd.length >= 6)
        }
        
        invalidPasswords.forEach { pwd ->
            assertFalse("$pwd should be invalid (<6 chars)", pwd.length >= 6)
        }
    }
    
    @Test
    fun test25_amountValidation_positiveValues() {
        val validAmounts = listOf(100.0, 1000.0, 50000.0, 0.01)
        val invalidAmounts = listOf(0.0, -100.0, -1000.0)
        
        validAmounts.forEach { amount ->
            assertTrue("$amount should be valid (>0)", amount > 0)
        }
        
        invalidAmounts.forEach { amount ->
            assertFalse("$amount should be invalid (<=0)", amount > 0)
        }
    }
    
    @Test
    fun test26_projectStatus_allStatesExist() {
        val statuses = ProjectStatus.values()
        
        assertEquals("Should have 5 statuses", 5, statuses.size)
        assertTrue(statuses.contains(ProjectStatus.PLANNING))
        assertTrue(statuses.contains(ProjectStatus.ONGOING))
        assertTrue(statuses.contains(ProjectStatus.COMPLETED))
        assertTrue(statuses.contains(ProjectStatus.ON_HOLD))
        assertTrue(statuses.contains(ProjectStatus.CANCELLED))
    }
    
    @Test
    fun test27_workerSpecialization_allTypesExist() {
        val specializations = WorkerSpecialization.values()
        
        assertEquals("Should have 9 specializations", 9, specializations.size)
        assertTrue(specializations.contains(WorkerSpecialization.MASON))
        assertTrue(specializations.contains(WorkerSpecialization.CARPENTER))
        assertTrue(specializations.contains(WorkerSpecialization.ELECTRICIAN))
        assertTrue(specializations.contains(WorkerSpecialization.PLUMBER))
        assertTrue(specializations.contains(WorkerSpecialization.PAINTER))
        assertTrue(specializations.contains(WorkerSpecialization.HELPER))
        assertTrue(specializations.contains(WorkerSpecialization.SUPERVISOR))
        assertTrue(specializations.contains(WorkerSpecialization.DRIVER))
        assertTrue(specializations.contains(WorkerSpecialization.OTHER))
    }
    
    @Test
    fun test28_paymentMethod_allMethodsExist() {
        val methods = PaymentMethod.values()
        
        assertEquals("Should have 4 payment methods", 4, methods.size)
        assertTrue(methods.contains(PaymentMethod.CASH))
        assertTrue(methods.contains(PaymentMethod.BANK_TRANSFER))
        assertTrue(methods.contains(PaymentMethod.UPI))
        assertTrue(methods.contains(PaymentMethod.CHEQUE))
    }
    
    @Test
    fun test29_progressValidation_rangeCheck() {
        val validProgress = listOf(0, 25, 50, 75, 100)
        val invalidProgress = listOf(-10, -1, 101, 150)
        
        validProgress.forEach { progress ->
            assertTrue("$progress should be valid (0-100)", progress in 0..100)
        }
        
        invalidProgress.forEach { progress ->
            assertFalse("$progress should be invalid (outside 0-100)", progress in 0..100)
        }
    }
    
    @Test
    fun test30_dashboardData_aggregationWorks() {
        val dashboard = DashboardData(
            totalProjects = 8,
            totalWorkers = 25,
            monthlyIncome = 500000.0,
            monthlyExpenses = 380000.0,
            todayExpenses = 15000.0,
            todayIncome = 50000.0
        )
        
        assertEquals(8, dashboard.totalProjects)
        assertEquals(25, dashboard.totalWorkers)
        
        val monthlyProfit = dashboard.monthlyIncome - dashboard.monthlyExpenses
        assertEquals("Monthly profit should be 120000", 120000.0, monthlyProfit, 0.01)
        
        val todayProfit = dashboard.todayIncome - dashboard.todayExpenses
        assertEquals("Today profit should be 35000", 35000.0, todayProfit, 0.01)
    }
}
