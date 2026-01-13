package com.relo.appie.domain.model

/**
 * Represents a job application from a worker to a job posting.
 */
data class JobApplication(
    val applicationId: String = "",
    val jobId: String = "",
    val jobTitle: String = "",
    val workerId: String = "",
    val workerName: String = "",
    val workerPhone: String = "",
    val workerPhoto: String = "",
    val workerSkill: SkillCategory = SkillCategory.GENERAL,
    val workerExperience: String = "",
    val workerLocation: Location = Location(),
    val appliedAt: Long = System.currentTimeMillis(),
    val status: ApplicationStatus = ApplicationStatus.PENDING,
    val hirerId: String = ""
)

/**
 * Status of a job application
 */
enum class ApplicationStatus {
    PENDING,
    ACCEPTED,
    REJECTED
}
