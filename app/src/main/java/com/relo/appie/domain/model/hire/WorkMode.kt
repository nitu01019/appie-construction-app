package com.relo.appie.domain.model.hire

/**
 * Work Mode for Corporate Jobs
 * Defines whether the job is WFH, Office, or Hybrid
 */
enum class WorkMode(private val displayText: String) {
    WORK_FROM_HOME("Work from Home"),
    OFFICE("Office"),
    HYBRID("Hybrid");
    
    fun displayName(): String = displayText
    
    companion object {
        fun fromString(value: String): WorkMode {
            return entries.find { it.name == value } ?: OFFICE
        }
    }
}
