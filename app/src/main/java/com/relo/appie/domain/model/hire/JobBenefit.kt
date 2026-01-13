package com.relo.appie.domain.model.hire

/**
 * Job Benefits for Corporate Jobs
 * Common benefits offered by companies
 */
enum class JobBenefit(
    private val displayText: String,
    val icon: String // Emoji for quick display
) {
    HEALTH_INSURANCE("Health Insurance", "🏥"),
    PROVIDENT_FUND("Provident Fund", "💰"),
    ANNUAL_BONUS("Annual Bonus", "🎁"),
    STOCK_OPTIONS("Stock Options", "📈"),
    PAID_LEAVE("Paid Leave", "🏖️"),
    WORK_FROM_HOME("WFH Available", "🏠"),
    CAB_FACILITY("Cab Facility", "🚕"),
    MEALS("Free Meals", "🍽️"),
    TRAINING("Training & Growth", "📚"),
    FLEXIBLE_HOURS("Flexible Hours", "⏰");
    
    fun displayName(): String = displayText
    
    companion object {
        fun fromString(value: String): JobBenefit? {
            return entries.find { it.name == value }
        }
        
        /** Common benefits for quick selection */
        fun commonBenefits(): List<JobBenefit> = listOf(
            HEALTH_INSURANCE,
            PROVIDENT_FUND,
            ANNUAL_BONUS,
            PAID_LEAVE,
            WORK_FROM_HOME
        )
    }
}
