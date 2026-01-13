package com.relo.appie.domain.model

/**
 * Filters for job search in Find Work.
 */
data class JobFilters(
    val maxDistanceKm: Double? = null,
    val minPay: Double? = null,
    val maxPay: Double? = null,
    val skillCategories: List<SkillCategory> = emptyList(),
    val immediateOnly: Boolean = false,
    val sourceTypes: List<JobSourceType> = emptyList()  // Empty = all sources
) {
    fun isDefault(): Boolean = 
        maxDistanceKm == null &&
        minPay == null &&
        maxPay == null &&
        skillCategories.isEmpty() &&
        !immediateOnly &&
        sourceTypes.isEmpty()
    
    fun activeFilterCount(): Int {
        var count = 0
        if (maxDistanceKm != null) count++
        if (minPay != null || maxPay != null) count++
        if (skillCategories.isNotEmpty()) count++
        if (immediateOnly) count++
        if (sourceTypes.isNotEmpty()) count++
        return count
    }
}

/**
 * Preset distance filter options
 */
enum class DistanceFilter(val km: Double, val displayName: String) {
    NEARBY(5.0, "< 5 km"),
    LOCAL(10.0, "< 10 km"),
    CITY(25.0, "< 25 km"),
    REGION(50.0, "< 50 km"),
    ANY(Double.MAX_VALUE, "Any Distance")
}

/**
 * Preset pay filter options
 */
enum class PayFilter(val minAmount: Double?, val maxAmount: Double?, val displayName: String) {
    ANY(null, null, "Any Pay"),
    LOW(null, 500.0, "Up to ₹500"),
    MEDIUM(500.0, 1000.0, "₹500 - ₹1000"),
    HIGH(1000.0, null, "₹1000+")
}
