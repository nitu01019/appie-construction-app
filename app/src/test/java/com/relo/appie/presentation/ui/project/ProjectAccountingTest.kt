package com.relo.appie.presentation.ui.project

import com.relo.appie.domain.model.Expense
import com.relo.appie.domain.model.Project
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * ProjectAccountingTest - Verifies math logic for expenses and budget
 * Corresponds to TC-01 to TC-04 in Verification Test Plan
 */
class ProjectAccountingTest {

    @Test
    fun `TC-01 Add Single Expense - Reduces remaining budget`() {
        // Setup
        val project = Project(estimatedBudget = 50000.0)
        val expenses = listOf(
            Expense(amount = 1000.0)
        )

        // Logic (Derived from ProjectViewModel)
        val totalExpenses = expenses.sumOf { it.amount }
        val remainingBudget = project.estimatedBudget - totalExpenses

        // Verify
        assertEquals(1000.0, totalExpenses, 0.01)
        assertEquals(49000.0, remainingBudget, 0.01)
    }

    @Test
    fun `TC-02 Add Multiple Expenses - Aggregates correctly`() {
        val project = Project(estimatedBudget = 50000.0)
        val expenses = listOf(
            Expense(amount = 1000.0),
            Expense(amount = 4000.0)
        )

        val totalExpenses = expenses.sumOf { it.amount }
        val remainingBudget = project.estimatedBudget - totalExpenses

        assertEquals(5000.0, totalExpenses, 0.01)
        assertEquals(45000.0, remainingBudget, 0.01)
    }

    @Test
    fun `TC-03 Add Companion Wages - Treated as expense`() {
        val project = Project(estimatedBudget = 50000.0)
        val expenses = listOf(
            Expense(amount = 5000.0), // Material
            Expense(amount = 8000.0, companionId = "companion_123") // Wage
        )

        val totalExpenses = expenses.sumOf { it.amount }
        val remainingBudget = project.estimatedBudget - totalExpenses

        assertEquals(13000.0, totalExpenses, 0.01)
        assertEquals(37000.0, remainingBudget, 0.01)
    }

    @Test
    fun `TC-04 Expenses Exceed Budget - Shows Loss`() {
        val project = Project(estimatedBudget = 50000.0)
        val expenses = listOf(
            Expense(amount = 30000.0),
            Expense(amount = 25000.0)
        )

        val totalExpenses = expenses.sumOf { it.amount }
        val remainingBudget = project.estimatedBudget - totalExpenses

        assertEquals(55000.0, totalExpenses, 0.01)
        assertEquals(-5000.0, remainingBudget, 0.01)
    }
}
