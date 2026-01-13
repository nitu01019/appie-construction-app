package com.relo.appie.domain.model

/**
 * Types of workers that can be hired through the Hire flow.
 * These map to common labor categories in India.
 */
enum class HireType {
    DAILY_WAGE_WORKER,   // दिहाड़ी मजदूर
    SHOP_HELPER,         // दुकान हेल्पर
    MARKET_HELPER,       // मार्केट हेल्पर
    TRUCK_DRIVER,        // ट्रक ड्राइवर
    TRACTOR_DRIVER,      // ट्रैक्टर ड्राइवर
    LOADER_UNLOADER,     // लोडर/अनलोडर
    HELPER_ASSISTANT,    // सहायक
    CUSTOM;              // Custom role (uses customRoleTitle)
    
    /**
     * Map HireType to SkillCategory for matching
     */
    fun toSkillCategory(): SkillCategory = when (this) {
        DAILY_WAGE_WORKER -> SkillCategory.HELPER
        SHOP_HELPER -> SkillCategory.SHOP_WORK
        MARKET_HELPER -> SkillCategory.HELPER
        TRUCK_DRIVER -> SkillCategory.DRIVER
        TRACTOR_DRIVER -> SkillCategory.DRIVER
        LOADER_UNLOADER -> SkillCategory.LOADER
        HELPER_ASSISTANT -> SkillCategory.HELPER
        CUSTOM -> SkillCategory.GENERAL
    }
    
    /**
     * Display name for UI
     */
    fun displayName(): String = when (this) {
        DAILY_WAGE_WORKER -> "Daily Wage Worker"
        SHOP_HELPER -> "Shop Helper"
        MARKET_HELPER -> "Market Helper"
        TRUCK_DRIVER -> "Truck Driver"
        TRACTOR_DRIVER -> "Tractor Driver"
        LOADER_UNLOADER -> "Loader/Unloader"
        HELPER_ASSISTANT -> "Helper/Assistant"
        CUSTOM -> "Custom"
    }

    companion object {
        fun fromSkillCategory(category: SkillCategory): HireType {
            return when (category) {
                SkillCategory.HELPER -> DAILY_WAGE_WORKER
                SkillCategory.SHOP_WORK -> SHOP_HELPER
                SkillCategory.LOADER -> LOADER_UNLOADER
                SkillCategory.DRIVER -> TRUCK_DRIVER
                SkillCategory.PAINTER -> CUSTOM
                SkillCategory.MASON -> CUSTOM
                SkillCategory.GENERAL -> DAILY_WAGE_WORKER
                SkillCategory.PLUMBER -> CUSTOM
                SkillCategory.ELECTRICIAN -> CUSTOM
                SkillCategory.CARPENTER -> CUSTOM
                SkillCategory.SUPERVISOR -> CUSTOM
            }
        }
    }
}
