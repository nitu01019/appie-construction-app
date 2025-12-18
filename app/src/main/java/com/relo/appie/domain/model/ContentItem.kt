package com.relo.appie.domain.model

data class ContentItem(
    val id: String,
    val title: String,
    val description: String,
    val imageUrl: String,
    val category: String,
    val date: String,
    val isFavorite: Boolean = false
)
