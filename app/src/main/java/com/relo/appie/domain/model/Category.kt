package com.relo.appie.domain.model

data class Category(
    val categoryId: String = "",
    val contractorId: String = "",
    val name: String = "",
    val icon: String = "",
    val color: String = "",
    val totalExpenses: Double = 0.0,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)
