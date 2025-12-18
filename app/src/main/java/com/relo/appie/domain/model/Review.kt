package com.relo.appie.domain.model

data class Review(
    val reviewId: String = "",
    val contractorId: String = "",
    val workerId: String = "",
    val workerName: String = "",
    val rating: Int = 0,
    val comment: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)
