package com.relo.appie.domain.model

/**
 * Skill categories for job matching.
 * Used to match worker specializations with job requirements.
 */
enum class SkillCategory {
    MASON,          // राजमिस्त्री
    CARPENTER,      // बढ़ई
    ELECTRICIAN,    // बिजली मिस्त्री
    PLUMBER,        // प्लंबर
    PAINTER,        // पेंटर
    HELPER,         // मजदूर/सहायक
    DRIVER,         // ड्राइवर
    LOADER,         // लोडर/अनलोडर
    SHOP_WORK,      // दुकान का काम
    SUPERVISOR,     // सुपरवाइजर
    GENERAL;        // सामान्य
    
    /**
     * Display name for UI
     */
    fun displayName(): String = when (this) {
        MASON -> "Mason"
        CARPENTER -> "Carpenter"
        ELECTRICIAN -> "Electrician"
        PLUMBER -> "Plumber"
        PAINTER -> "Painter"
        HELPER -> "Helper"
        DRIVER -> "Driver"
        LOADER -> "Loader/Unloader"
        SHOP_WORK -> "Shop Work"
        SUPERVISOR -> "Supervisor"
        GENERAL -> "General"
    }
    
    /**
     * Check if this skill is related to another (for partial matching)
     */
    fun isRelatedTo(other: SkillCategory): Boolean {
        return when (this) {
            HELPER -> other in listOf(LOADER, SHOP_WORK, GENERAL)
            LOADER -> other in listOf(HELPER, GENERAL)
            DRIVER -> other == GENERAL
            SHOP_WORK -> other in listOf(HELPER, GENERAL)
            GENERAL -> true // General matches with anything
            else -> false
        }
    }
    
    companion object {
        /**
         * Map from WorkerSpecialization to SkillCategory
         */
        fun fromWorkerSpecialization(spec: WorkerSpecialization): SkillCategory = when (spec) {
            WorkerSpecialization.MASON -> MASON
            WorkerSpecialization.CARPENTER -> CARPENTER
            WorkerSpecialization.ELECTRICIAN -> ELECTRICIAN
            WorkerSpecialization.PLUMBER -> PLUMBER
            WorkerSpecialization.PAINTER -> PAINTER
            WorkerSpecialization.HELPER -> HELPER
            WorkerSpecialization.SUPERVISOR -> SUPERVISOR
            WorkerSpecialization.DRIVER -> DRIVER
            WorkerSpecialization.OTHER -> GENERAL
        }
    }
}
