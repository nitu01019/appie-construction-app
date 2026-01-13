package com.relo.appie.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Environment
import com.relo.appie.domain.model.ProjectSummary
import com.relo.appie.domain.model.Expense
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
}
