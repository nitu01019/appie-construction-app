@file:Suppress("UNUSED_VARIABLE", "RedundantExplicitType")
package com.relo.appie.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Environment
import com.relo.appie.domain.model.Project
import com.relo.appie.domain.model.ProjectSummary
import com.relo.appie.domain.model.ProjectStatus
import com.relo.appie.domain.model.Expense
import com.relo.appie.domain.model.Income
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

/**
 * PDF Generator for Project Expense Reports
 * Uses Android's native PdfDocument API
 */
object PdfGenerator {

    private const val PAGE_WIDTH = 595  // A4 width in points
    private const val PAGE_HEIGHT = 842 // A4 height in points
    private const val MARGIN = 40f
    
    /**
     * Generate PDF report for a completed project
     * @return File path of the generated PDF, or null if failed
     */
    fun generateProjectReport(
        @Suppress("UNUSED_PARAMETER") context: Context,
        summary: ProjectSummary,
        expenses: List<Expense>
    ): File? {
        return try {
            val document = PdfDocument()
            var currentY = MARGIN
            var pageNumber = 1
            
            // Create first page
            var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            var page = document.startPage(pageInfo)
            var canvas = page.canvas
            
            // Paints
            val titlePaint = Paint().apply {
                color = Color.parseColor("#1E3A5F")
                textSize = 24f
                isFakeBoldText = true
            }
            
            val headerPaint = Paint().apply {
                color = Color.parseColor("#2196F3")
                textSize = 16f
                isFakeBoldText = true
            }
            
            val textPaint = Paint().apply {
                color = Color.BLACK
                textSize = 12f
            }
            
            val valuePaint = Paint().apply {
                color = Color.BLACK
                textSize = 12f
                isFakeBoldText = true
            }
            
            val profitPaint = Paint().apply {
                color = Color.parseColor("#4CAF50")
                textSize = 14f
                isFakeBoldText = true
            }
            
            val lossPaint = Paint().apply {
                color = Color.parseColor("#F44336")
                textSize = 14f
                isFakeBoldText = true
            }
            
            // Title
            canvas.drawText("PROJECT COMPLETION REPORT", MARGIN, currentY + 24, titlePaint)
            currentY += 50
            
            // Project Name
            canvas.drawText("Project: ${summary.projectName}", MARGIN, currentY, headerPaint)
            currentY += 30
            
            // Date Generated
            val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            canvas.drawText("Generated: ${dateFormat.format(Date())}", MARGIN, currentY, textPaint)
            currentY += 40
            
            // Divider Line
            val linePaint = Paint().apply { color = Color.LTGRAY; strokeWidth = 1f }
            canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, linePaint)
            currentY += 20
            
            // Duration Section
            canvas.drawText("PROJECT DURATION", MARGIN, currentY, headerPaint)
            currentY += 25
            drawRow(canvas, "Start Date:", summary.startDate, MARGIN, currentY, textPaint, valuePaint)
            currentY += 20
            drawRow(canvas, "End Date:", summary.endDate, MARGIN, currentY, textPaint, valuePaint)
            currentY += 20
            drawRow(canvas, "Duration:", summary.duration, MARGIN, currentY, textPaint, valuePaint)
            currentY += 35
            
            // Financial Summary Section
            canvas.drawText("FINANCIAL SUMMARY", MARGIN, currentY, headerPaint)
            currentY += 25
            drawRow(canvas, "Estimated Budget:", "₹${formatAmount(summary.estimatedBudget)}", MARGIN, currentY, textPaint, valuePaint)
            currentY += 20
            drawRow(canvas, "Material Costs:", "₹${formatAmount(summary.materialCosts)}", MARGIN, currentY, textPaint, valuePaint)
            currentY += 20
            drawRow(canvas, "Labour Wages:", "₹${formatAmount(summary.companionWages)}", MARGIN, currentY, textPaint, valuePaint)
            currentY += 20
            drawRow(canvas, "Total Expenses:", "₹${formatAmount(summary.totalExpenses)}", MARGIN, currentY, textPaint, valuePaint)
            currentY += 30
            
            // Profit/Loss
            val plLabel = if (summary.isProfit) "PROFIT:" else "LOSS:"
            val plPaint = if (summary.isProfit) profitPaint else lossPaint
            canvas.drawText(plLabel, MARGIN, currentY, plPaint)
            canvas.drawText("₹${formatAmount(summary.profitOrLoss)}", MARGIN + 200, currentY, plPaint)
            currentY += 40
            
            // Divider
            canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, linePaint)
            currentY += 20
            
            // Expense Details Section
            canvas.drawText("EXPENSE DETAILS (${expenses.size} items)", MARGIN, currentY, headerPaint)
            currentY += 25
            
            // Table Header
            canvas.drawText("Category", MARGIN, currentY, valuePaint)
            canvas.drawText("Description", MARGIN + 120, currentY, valuePaint)
            canvas.drawText("Amount", MARGIN + 350, currentY, valuePaint)
            currentY += 5
            canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, linePaint)
            currentY += 15
            
            // Expense Rows
            for (expense in expenses) {
                if (currentY > PAGE_HEIGHT - 60) {
                    // Need new page
                    document.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                    page = document.startPage(pageInfo)
                    canvas = page.canvas
                    currentY = MARGIN
                }
                
                canvas.drawText(expense.category.name, MARGIN, currentY, textPaint)
                val desc = if (expense.description.length > 25) 
                    expense.description.take(25) + "..." 
                else 
                    expense.description
                canvas.drawText(desc, MARGIN + 120, currentY, textPaint)
                canvas.drawText("₹${formatAmount(expense.amount)}", MARGIN + 350, currentY, valuePaint)
                currentY += 18
            }
            
            // Finish last page
            document.finishPage(page)
            
            // Save to Downloads folder
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val fileName = "Appie_${summary.projectName.replace(" ", "_")}_${System.currentTimeMillis()}.pdf"
            val file = File(downloadsDir, fileName)
            
            FileOutputStream(file).use { outputStream ->
                document.writeTo(outputStream)
            }
            
            document.close()
            file
            
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    private fun drawRow(
        canvas: Canvas,
        label: String,
        value: String,
        x: Float,
        y: Float,
        labelPaint: Paint,
        valuePaint: Paint
    ) {
        canvas.drawText(label, x, y, labelPaint)
        canvas.drawText(value, x + 200, y, valuePaint)
    }
    
    private fun formatAmount(amount: Double): String {
        return when {
            amount >= 10000000 -> "%.2f Cr".format(amount / 10000000)
            amount >= 100000 -> "%.2f L".format(amount / 100000)
            amount >= 1000 -> "%.1f K".format(amount / 1000)
            else -> "%.0f".format(amount)
        }
    }
    
    private fun formatAmountFull(amount: Double): String {
        return String.format(Locale.getDefault(), "%,.0f", amount)
    }
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // COMPREHENSIVE PROJECT DETAIL PDF REPORT
    // ═══════════════════════════════════════════════════════════════════════════════
    
    /**
     * Generate comprehensive OFFICIAL PDF report for a project with all financial details
     * Includes: Official Declaration, Budget, Cash Received (day-wise), Expenses (day-wise), Summary
     * @param managerName Name of the manager certifying this report
     * @param isComplete Whether the project is completed or ongoing
     * @return File path of the generated PDF, or null if failed
     */
    fun generateProjectDetailReport(
        @Suppress("UNUSED_PARAMETER") context: Context,
        project: Project,
        incomes: List<Income>,
        expenses: List<Expense>,
        managerName: String = "",
        isComplete: Boolean = false
    ): File? {
        return try {
            val document = PdfDocument()
            var currentY = MARGIN
            var pageNumber = 1
            
            // Create first page
            var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            var page = document.startPage(pageInfo)
            var canvas = page.canvas
            
            // ═══════════════════════════════════════════════════════════════
            // PAINTS - Clean, minimal, professional
            // ═══════════════════════════════════════════════════════════════
            val titlePaint = Paint().apply {
                color = Color.BLACK
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            
            val sectionHeaderPaint = Paint().apply {
                color = Color.BLACK
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            
            val textPaint = Paint().apply {
                color = Color.parseColor("#333333")
                textSize = 10f
            }
            
            val boldTextPaint = Paint().apply {
                color = Color.BLACK
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            
            val smallTextPaint = Paint().apply {
                color = Color.parseColor("#666666")
                textSize = 9f
            }
            
            val amountPaint = Paint().apply {
                color = Color.BLACK
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            
            val grayTextPaint = Paint().apply {
                color = Color.parseColor("#666666")
                textSize = 9f
            }
            
            val linePaint = Paint().apply { color = Color.parseColor("#CCCCCC"); strokeWidth = 0.5f }
            val thickLinePaint = Paint().apply { color = Color.BLACK; strokeWidth = 1f }
            val grayBgPaint = Paint().apply { color = Color.parseColor("#F8F8F8") }
            
            // Date formatters
            val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
            val fullDateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            
            // Calculate totals
            val totalBudget = project.estimatedBudget
            val totalIncome = incomes.sumOf { it.amount }
            val totalExpenses = expenses.sumOf { it.amount }
            val cashBalance = totalIncome - totalExpenses
            val budgetRemaining = totalBudget - totalExpenses
            
            // Group by date
            val incomesByDate = incomes.groupBy { income ->
                income.date?.let { Date(it.seconds * 1000) }?.let { dateFormat.format(it) } ?: "Unknown"
            }.toSortedMap()
            
            val expensesByDate = expenses.groupBy { expense ->
                expense.date?.let { Date(it.seconds * 1000) }?.let { dateFormat.format(it) } ?: "Unknown"
            }.toSortedMap()
            
            // Column positions defined inline for each table
            
            // ═══════════════════════════════════════════════════════════════
            // PAGE 1: HEADER
            // ═══════════════════════════════════════════════════════════════
            
            // Company/App name
            canvas.drawText("APPIE - Construction Management", MARGIN, currentY, grayTextPaint)
            currentY += 20
            
            // Title
            val reportTitle = if (isComplete) "PROJECT COMPLETION REPORT" else "PROJECT FINANCIAL REPORT"
            canvas.drawText(reportTitle, MARGIN, currentY, titlePaint)
            currentY += 25
            
            // Thick line under title
            canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, thickLinePaint)
            currentY += 15
            
            // Project details row
            canvas.drawText("Project:", MARGIN, currentY, boldTextPaint)
            canvas.drawText(project.projectName, MARGIN + 60, currentY, textPaint)
            canvas.drawText("Status:", MARGIN + 300, currentY, boldTextPaint)
            canvas.drawText(if (isComplete) "COMPLETED" else "IN PROGRESS", MARGIN + 345, currentY, textPaint)
            currentY += 14
            
            if (project.location.isNotBlank()) {
                canvas.drawText("Location:", MARGIN, currentY, boldTextPaint)
                canvas.drawText(project.location, MARGIN + 60, currentY, textPaint)
            }
            canvas.drawText("Date:", MARGIN + 300, currentY, boldTextPaint)
            canvas.drawText(dateFormat.format(Date()), MARGIN + 345, currentY, textPaint)
            currentY += 20
            
            // ═══════════════════════════════════════════════════════════════
            // MANAGER DECLARATION (if provided)
            // ═══════════════════════════════════════════════════════════════
            if (managerName.isNotBlank()) {
                canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, linePaint)
                currentY += 12
                
                val declarationText = if (isComplete) {
                    "I, $managerName, hereby certify that all financial records in this report are accurate and the project has been completed."
                } else {
                    "I, $managerName, hereby declare that the financial records below reflect work completed till date."
                }
                canvas.drawText(declarationText, MARGIN, currentY, smallTextPaint)
                currentY += 12
                
                canvas.drawText("Certified by: $managerName", MARGIN, currentY, boldTextPaint)
                currentY += 15
            }
            
            // Divider
            canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, thickLinePaint)
            currentY += 15
            
            // ═══════════════════════════════════════════════════════════════
            // FINANCIAL SUMMARY
            // ═══════════════════════════════════════════════════════════════
            
            canvas.drawText("FINANCIAL SUMMARY", MARGIN, currentY, sectionHeaderPaint)
            currentY += 18
            canvas.drawLine(MARGIN, currentY, MARGIN + 120, currentY, thickLinePaint)
            currentY += 12
            
            // Summary table with proper alignment
            val summaryLabelX = MARGIN
            val summaryValueX = MARGIN + 200
            
            canvas.drawText("Estimated Budget", summaryLabelX, currentY, textPaint)
            canvas.drawText("₹${formatAmountFull(totalBudget)}", summaryValueX, currentY, boldTextPaint)
            currentY += 14
            
            canvas.drawText("Total Cash Received", summaryLabelX, currentY, textPaint)
            canvas.drawText("₹${formatAmountFull(totalIncome)}", summaryValueX, currentY, boldTextPaint)
            currentY += 14
            
            canvas.drawText("Total Expenses", summaryLabelX, currentY, textPaint)
            canvas.drawText("₹${formatAmountFull(totalExpenses)}", summaryValueX, currentY, boldTextPaint)
            currentY += 5
            
            canvas.drawLine(summaryLabelX, currentY, summaryValueX + 100, currentY, linePaint)
            currentY += 12
            
            canvas.drawText("Cash Balance (Received - Spent)", summaryLabelX, currentY, boldTextPaint)
            canvas.drawText("₹${formatAmountFull(cashBalance)}", summaryValueX, currentY, boldTextPaint)
            currentY += 14
            
            canvas.drawText("Budget Remaining (Budget - Spent)", summaryLabelX, currentY, boldTextPaint)
            canvas.drawText("₹${formatAmountFull(budgetRemaining)}", summaryValueX, currentY, boldTextPaint)
            currentY += 25
            
            // ═══════════════════════════════════════════════════════════════
            // CASH RECEIVED SECTION (Day-wise)
            // ═══════════════════════════════════════════════════════════════
            canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, thickLinePaint)
            currentY += 15
            
            canvas.drawText("CASH RECEIVED", MARGIN, currentY, sectionHeaderPaint)
            canvas.drawText("(${incomes.size} entries)", MARGIN + 110, currentY, grayTextPaint)
            currentY += 5
            canvas.drawLine(MARGIN, currentY, MARGIN + 100, currentY, thickLinePaint)
            currentY += 12
            
            if (incomes.isEmpty()) {
                canvas.drawText("No cash received yet", MARGIN, currentY, grayTextPaint)
                currentY += 25
            } else {
                // Table header - cleaner layout with proper spacing
                canvas.drawRect(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY + 18, grayBgPaint)
                currentY += 14
                canvas.drawText("No.", MARGIN + 5, currentY, boldTextPaint)
                canvas.drawText("Date", MARGIN + 30, currentY, boldTextPaint)
                canvas.drawText("Day", MARGIN + 100, currentY, boldTextPaint)
                canvas.drawText("Time", MARGIN + 140, currentY, boldTextPaint)
                canvas.drawText("Source", MARGIN + 210, currentY, boldTextPaint)
                canvas.drawText("From", MARGIN + 280, currentY, boldTextPaint)
                canvas.drawText("Amount", PAGE_WIDTH - MARGIN - 5, currentY, amountPaint)
                currentY += 12
                canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, thickLinePaint)
                currentY += 18
                
                val timeFormat = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
                
                var serialNo = 1
                for ((_, dateIncomes) in incomesByDate) {
                    for (income in dateIncomes) {
                        // Check for page overflow - need space for row + line
                        if (currentY > PAGE_HEIGHT - 80) {
                            document.finishPage(page)
                            pageNumber++
                            pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                            page = document.startPage(pageInfo)
                            canvas = page.canvas
                            currentY = MARGIN + 20
                            
                            // Redraw header on new page
                            canvas.drawText("CASH RECEIVED (continued)", MARGIN, currentY, sectionHeaderPaint)
                            currentY += 20
                        }
                        
                        // Format date, day and time
                        val incomeDateTime = income.date?.let { Date(it.seconds * 1000) }
                        val incomeDateStr = incomeDateTime?.let { dateFormat.format(it) } ?: "-"
                        val incomeDayStr = incomeDateTime?.let { dayFormat.format(it) } ?: "-"
                        val incomeTimeStr = incomeDateTime?.let { timeFormat.format(it).uppercase() } ?: "-"
                        
                        canvas.drawText("$serialNo", MARGIN + 5, currentY, textPaint)
                        canvas.drawText(incomeDateStr, MARGIN + 30, currentY, textPaint)
                        canvas.drawText(incomeDayStr, MARGIN + 100, currentY, textPaint)
                        canvas.drawText(incomeTimeStr, MARGIN + 140, currentY, smallTextPaint)
                        val sourceText = when (income.source.name) {
                            "PROJECT_PAYMENT" -> "Payment"
                            "ADVANCE_PAYMENT" -> "Advance"
                            "LOAN_RECEIVED" -> "Loan"
                            else -> "Other"
                        }
                        canvas.drawText(sourceText, MARGIN + 210, currentY, textPaint)
                        canvas.drawText(income.clientName.take(10), MARGIN + 280, currentY, textPaint)
                        canvas.drawText("₹${formatAmountFull(income.amount)}", PAGE_WIDTH - MARGIN - 5, currentY, amountPaint)
                        
                        currentY += 18
                        canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, linePaint)
                        currentY += 6
                        serialNo++
                    }
                }
                
                // Total row with proper spacing
                currentY += 8
                canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, thickLinePaint)
                currentY += 15
                canvas.drawText("TOTAL", MARGIN + 280, currentY, boldTextPaint)
                canvas.drawText("₹${formatAmountFull(totalIncome)}", PAGE_WIDTH - MARGIN - 5, currentY, amountPaint)
                currentY += 25
            }
            
            // ═══════════════════════════════════════════════════════════════
            // EXPENSES SECTION (Day-wise)
            // ═══════════════════════════════════════════════════════════════
            
            // Check for new page
            if (currentY > PAGE_HEIGHT - 150) {
                document.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                page = document.startPage(pageInfo)
                canvas = page.canvas
                currentY = MARGIN
            }
            
            canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, thickLinePaint)
            currentY += 15
            
            canvas.drawText("EXPENSES", MARGIN, currentY, sectionHeaderPaint)
            canvas.drawText("(${expenses.size} entries)", MARGIN + 70, currentY, grayTextPaint)
            currentY += 5
            canvas.drawLine(MARGIN, currentY, MARGIN + 60, currentY, thickLinePaint)
            currentY += 12
            
            if (expenses.isEmpty()) {
                canvas.drawText("No expenses recorded yet", MARGIN, currentY, grayTextPaint)
                currentY += 25
            } else {
                // Table header - cleaner layout with proper spacing
                canvas.drawRect(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY + 18, grayBgPaint)
                currentY += 14
                canvas.drawText("No.", MARGIN + 5, currentY, boldTextPaint)
                canvas.drawText("Date", MARGIN + 30, currentY, boldTextPaint)
                canvas.drawText("Day", MARGIN + 100, currentY, boldTextPaint)
                canvas.drawText("Time", MARGIN + 140, currentY, boldTextPaint)
                canvas.drawText("Category", MARGIN + 210, currentY, boldTextPaint)
                canvas.drawText("Details", MARGIN + 300, currentY, boldTextPaint)
                canvas.drawText("Amount", PAGE_WIDTH - MARGIN - 5, currentY, amountPaint)
                currentY += 12
                canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, thickLinePaint)
                currentY += 18
                
                val expTimeFormat = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
                
                var serialNo = 1
                for ((_, dateExpenses) in expensesByDate) {
                    for (expense in dateExpenses) {
                        // Check for page overflow - need space for row + line
                        if (currentY > PAGE_HEIGHT - 80) {
                            document.finishPage(page)
                            pageNumber++
                            pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                            page = document.startPage(pageInfo)
                            canvas = page.canvas
                            currentY = MARGIN + 20
                            
                            // Redraw header on new page
                            canvas.drawText("EXPENSES (continued)", MARGIN, currentY, sectionHeaderPaint)
                            currentY += 20
                        }
                        
                        // Format date, day and time
                        val expenseDateTime = expense.date?.let { Date(it.seconds * 1000) }
                        val expenseDateStr = expenseDateTime?.let { dateFormat.format(it) } ?: "-"
                        val expenseDayStr = expenseDateTime?.let { dayFormat.format(it) } ?: "-"
                        val expenseTimeStr = expenseDateTime?.let { expTimeFormat.format(it).uppercase() } ?: "-"
                        
                        // Format category nicely
                        val categoryText = expense.category.name.replace("_", " ").lowercase()
                            .replaceFirstChar { it.uppercase() }.take(10)
                        
                        canvas.drawText("$serialNo", MARGIN + 5, currentY, textPaint)
                        canvas.drawText(expenseDateStr, MARGIN + 30, currentY, textPaint)
                        canvas.drawText(expenseDayStr, MARGIN + 100, currentY, textPaint)
                        canvas.drawText(expenseTimeStr, MARGIN + 140, currentY, smallTextPaint)
                        canvas.drawText(categoryText, MARGIN + 210, currentY, textPaint)
                        canvas.drawText(expense.description.take(12), MARGIN + 300, currentY, textPaint)
                        canvas.drawText("₹${formatAmountFull(expense.amount)}", PAGE_WIDTH - MARGIN - 5, currentY, amountPaint)
                        
                        currentY += 18
                        canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, linePaint)
                        currentY += 6
                        serialNo++
                    }
                }
                
                // Total row with proper spacing
                currentY += 8
                canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, thickLinePaint)
                currentY += 15
                canvas.drawText("TOTAL", MARGIN + 300, currentY, boldTextPaint)
                canvas.drawText("₹${formatAmountFull(totalExpenses)}", PAGE_WIDTH - MARGIN - 5, currentY, amountPaint)
                currentY += 25
            }
            
            // ═══════════════════════════════════════════════════════════════
            // FINAL SUMMARY SECTION
            // ═══════════════════════════════════════════════════════════════
            
            // Check for new page
            if (currentY > PAGE_HEIGHT - 100) {
                document.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                page = document.startPage(pageInfo)
                canvas = page.canvas
                currentY = MARGIN
            }
            
            canvas.drawLine(MARGIN, currentY, PAGE_WIDTH - MARGIN, currentY, thickLinePaint)
            currentY += 15
            
            canvas.drawText("SUMMARY", MARGIN, currentY, sectionHeaderPaint)
            currentY += 5
            canvas.drawLine(MARGIN, currentY, MARGIN + 60, currentY, thickLinePaint)
            currentY += 15
            
            // Final summary in table format
            canvas.drawText("Total Budget", MARGIN, currentY, textPaint)
            canvas.drawText("₹${formatAmountFull(totalBudget)}", MARGIN + 200, currentY, boldTextPaint)
            currentY += 14
            
            canvas.drawText("Total Cash Received", MARGIN, currentY, textPaint)
            canvas.drawText("₹${formatAmountFull(totalIncome)}", MARGIN + 200, currentY, boldTextPaint)
            currentY += 14
            
            canvas.drawText("Total Expenses", MARGIN, currentY, textPaint)
            canvas.drawText("₹${formatAmountFull(totalExpenses)}", MARGIN + 200, currentY, boldTextPaint)
            currentY += 6
            
            canvas.drawLine(MARGIN, currentY, MARGIN + 280, currentY, thickLinePaint)
            currentY += 14
            
            canvas.drawText("Cash Balance (Received - Spent)", MARGIN, currentY, boldTextPaint)
            canvas.drawText("₹${formatAmountFull(cashBalance)}", MARGIN + 200, currentY, boldTextPaint)
            currentY += 14
            
            canvas.drawText("Budget Remaining", MARGIN, currentY, boldTextPaint)
            canvas.drawText("₹${formatAmountFull(budgetRemaining)}", MARGIN + 200, currentY, boldTextPaint)
            currentY += 25
            
            // Footer
            canvas.drawLine(MARGIN, PAGE_HEIGHT - 50f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 50f, linePaint)
            canvas.drawText("Generated by Appie - Construction Management App", MARGIN, PAGE_HEIGHT - 35f, grayTextPaint)
            canvas.drawText("Page $pageNumber", PAGE_WIDTH - MARGIN - 40, PAGE_HEIGHT - 35f, grayTextPaint)
            
            // Finish last page
            document.finishPage(page)
            
            // Save to Downloads folder
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val sanitizedName = project.projectName.replace(Regex("[^a-zA-Z0-9]"), "_")
            val fileName = "Appie_${sanitizedName}_Report_${System.currentTimeMillis()}.pdf"
            val file = File(downloadsDir, fileName)
            
            FileOutputStream(file).use { outputStream ->
                document.writeTo(outputStream)
            }
            
            document.close()
            file
            
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    
    // ═══════════════════════════════════════════════════════════════════════════════
    // PNG IMAGE EXPORT
    // ═══════════════════════════════════════════════════════════════════════════════
    
    /**
     * Generate a PNG image summary of the project (single page overview)
     * Useful for quick sharing via WhatsApp, etc.
     */
    fun generateProjectSummaryImage(
        @Suppress("UNUSED_PARAMETER") context: Context,
        project: Project,
        incomes: List<Income>,
        expenses: List<Expense>,
        managerName: String = ""
    ): File? {
        return try {
            val width = 1080  // Good resolution for sharing
            val height = 1920 // Portrait aspect ratio
            
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            
            // Background
            canvas.drawColor(Color.WHITE)
            
            // Scale factor for larger image
            val scale = 1.8f
            @Suppress("UNUSED_VARIABLE", "ASSIGNED_BUT_NEVER_ACCESSED_VARIABLE")
            var currentY: Float
            
            // Paints
            val titlePaint = Paint().apply {
                color = Color.parseColor("#1E3A5F")
                textSize = 36f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            
            val headerPaint = Paint().apply {
                color = Color.WHITE
                textSize = 22f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            
            val textPaint = Paint().apply {
                color = Color.parseColor("#333333")
                textSize = 18f * scale
                isAntiAlias = true
            }
            
            val boldTextPaint = Paint().apply {
                color = Color.parseColor("#333333")
                textSize = 18f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            
            val greenPaint = Paint().apply {
                color = Color.parseColor("#2E7D32")
                textSize = 24f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            
            val redPaint = Paint().apply {
                color = Color.parseColor("#C62828")
                textSize = 24f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            
            val bluePaint = Paint().apply {
                color = Color.parseColor("#1565C0")
                textSize = 24f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            
            val grayTextPaint = Paint().apply {
                color = Color.parseColor("#757575")
                textSize = 16f * scale
                isAntiAlias = true
            }
            
            val margin = 50f
            val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            val isComplete = project.status == ProjectStatus.COMPLETED
            
            // Calculate totals
            val totalBudget = project.estimatedBudget
            val totalIncome = incomes.sumOf { it.amount }
            val totalExpenses = expenses.sumOf { it.amount }
            val cashBalance = totalIncome - totalExpenses
            val budgetRemaining = totalBudget - totalExpenses
            
            // ═══════════════════════════════════════════════════════════════
            // HEADER
            // ═══════════════════════════════════════════════════════════════
            
            // Header background
            canvas.drawRect(0f, 0f, width.toFloat(), 200f, Paint().apply { color = Color.parseColor("#1976D2") })
            
            // App name
            canvas.drawText("APPIE", margin, 70f, Paint().apply {
                color = Color.WHITE
                textSize = 28f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            })
            
            // Project name
            canvas.drawText(project.projectName, margin, 130f, Paint().apply {
                color = Color.WHITE
                textSize = 32f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            })
            
            // Status badge
            val statusText = if (isComplete) "✓ COMPLETED" else "IN PROGRESS"
            canvas.drawText(statusText, width - margin - 250, 130f, Paint().apply {
                color = if (isComplete) Color.parseColor("#A5D6A7") else Color.parseColor("#90CAF9")
                textSize = 20f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            })
            
            // Date
            canvas.drawText("Report Date: ${dateFormat.format(Date())}", margin, 175f, Paint().apply {
                color = Color.WHITE.and(0xCCFFFFFF.toInt())
                textSize = 16f * scale
                isAntiAlias = true
            })
            
            currentY = 250f
            
            // ═══════════════════════════════════════════════════════════════
            // MANAGER DECLARATION (if provided)
            // ═══════════════════════════════════════════════════════════════
            if (managerName.isNotBlank()) {
                canvas.drawRect(margin, currentY, width - margin, currentY + 100, Paint().apply { 
                    color = Color.parseColor("#E3F2FD") 
                })
                canvas.drawRect(margin, currentY, margin + 8, currentY + 100, Paint().apply { 
                    color = Color.parseColor("#1976D2") 
                })
                
                currentY += 35
                canvas.drawText("Certified by: $managerName", margin + 25, currentY, boldTextPaint)
                currentY += 40
                val certText = if (isComplete) "Project completed - All records verified" else "Work in progress - Records till date"
                canvas.drawText(certText, margin + 25, currentY, textPaint)
                currentY += 70
            }
            
            // ═══════════════════════════════════════════════════════════════
            // FINANCIAL SUMMARY CARDS
            // ═══════════════════════════════════════════════════════════════
            
            currentY += 20
            
            // Budget Card
            canvas.drawRect(margin, currentY, width - margin, currentY + 120, Paint().apply { 
                color = Color.parseColor("#E3F2FD") 
            })
            canvas.drawText("💰 TOTAL BUDGET", margin + 25, currentY + 45, Paint().apply {
                color = Color.parseColor("#1565C0")
                textSize = 18f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            })
            canvas.drawText("₹${formatAmountFull(totalBudget)}", margin + 25, currentY + 90, bluePaint)
            currentY += 140
            
            // Cash Received Card
            canvas.drawRect(margin, currentY, width - margin, currentY + 120, Paint().apply { 
                color = Color.parseColor("#E8F5E9") 
            })
            canvas.drawText("💵 CASH RECEIVED (${incomes.size} payments)", margin + 25, currentY + 45, Paint().apply {
                color = Color.parseColor("#2E7D32")
                textSize = 18f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            })
            canvas.drawText("+₹${formatAmountFull(totalIncome)}", margin + 25, currentY + 90, greenPaint)
            currentY += 140
            
            // Expenses Card
            canvas.drawRect(margin, currentY, width - margin, currentY + 120, Paint().apply { 
                color = Color.parseColor("#FFEBEE") 
            })
            canvas.drawText("📊 TOTAL EXPENSES (${expenses.size} items)", margin + 25, currentY + 45, Paint().apply {
                color = Color.parseColor("#C62828")
                textSize = 18f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            })
            canvas.drawText("-₹${formatAmountFull(totalExpenses)}", margin + 25, currentY + 90, redPaint)
            currentY += 160
            
            // ═══════════════════════════════════════════════════════════════
            // BALANCE SUMMARY
            // ═══════════════════════════════════════════════════════════════
            
            // Divider
            canvas.drawRect(margin, currentY, width - margin, currentY + 4, Paint().apply { 
                color = Color.parseColor("#BDBDBD") 
            })
            currentY += 30
            
            // Cash Balance
            val cashBalanceColor = if (cashBalance >= 0) Color.parseColor("#E8F5E9") else Color.parseColor("#FFEBEE")
            canvas.drawRect(margin, currentY, (width / 2 - 10).toFloat(), currentY + 150, Paint().apply { 
                color = cashBalanceColor 
            })
            canvas.drawText("Cash Balance", margin + 25, currentY + 40, boldTextPaint)
            canvas.drawText("(Received - Spent)", margin + 25, currentY + 70, grayTextPaint)
            canvas.drawText(
                "${if (cashBalance >= 0) "" else "-"}₹${formatAmountFull(kotlin.math.abs(cashBalance))}",
                margin + 25, currentY + 120,
                if (cashBalance >= 0) greenPaint else redPaint
            )
            
            // Budget Remaining
            val budgetColor = if (budgetRemaining >= 0) Color.parseColor("#E8F5E9") else Color.parseColor("#FFEBEE")
            canvas.drawRect((width / 2 + 10).toFloat(), currentY, width - margin, currentY + 150, Paint().apply { 
                color = budgetColor 
            })
            canvas.drawText("Budget Remaining", (width / 2 + 35).toFloat(), currentY + 40, boldTextPaint)
            canvas.drawText("(Budget - Spent)", (width / 2 + 35).toFloat(), currentY + 70, grayTextPaint)
            canvas.drawText(
                "${if (budgetRemaining >= 0) "" else "-"}₹${formatAmountFull(kotlin.math.abs(budgetRemaining))}",
                (width / 2 + 35).toFloat(), currentY + 120,
                if (budgetRemaining >= 0) greenPaint else redPaint
            )
            currentY += 180
            
            // ═══════════════════════════════════════════════════════════════
            // FOOTER
            // ═══════════════════════════════════════════════════════════════
            
            // Footer line
            canvas.drawRect(0f, height - 120f, width.toFloat(), height.toFloat(), Paint().apply { 
                color = Color.parseColor("#F5F5F5") 
            })
            canvas.drawText("Generated by Appie - Construction Management App", margin, height - 70f, grayTextPaint)
            canvas.drawText("Official Financial Summary", margin, height - 35f, grayTextPaint)
            
            // Save to Downloads
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val sanitizedName = project.projectName.replace(Regex("[^a-zA-Z0-9]"), "_")
            val fileName = "Appie_${sanitizedName}_Summary_${System.currentTimeMillis()}.png"
            val file = File(downloadsDir, fileName)
            
            FileOutputStream(file).use { outputStream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            }
            
            bitmap.recycle()
            file
            
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
