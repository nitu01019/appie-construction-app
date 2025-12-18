package com.relo.appie.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.relo.appie.domain.model.ContentItem

@Entity(tableName = "content")
data class ContentEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val description: String,
    val imageUrl: String,
    val category: String,
    val date: String,
    val isFavorite: Boolean = false
)

fun ContentEntity.toContentItem(): ContentItem {
    return ContentItem(
        id = id,
        title = title,
        description = description,
        imageUrl = imageUrl,
        category = category,
        date = date,
        isFavorite = isFavorite
    )
}

fun ContentItem.toEntity(): ContentEntity {
    return ContentEntity(
        id = id,
        title = title,
        description = description,
        imageUrl = imageUrl,
        category = category,
        date = date,
        isFavorite = isFavorite
    )
}
