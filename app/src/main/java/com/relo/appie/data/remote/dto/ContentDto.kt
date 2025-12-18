package com.relo.appie.data.remote.dto

import com.relo.appie.domain.model.ContentItem
import com.google.gson.annotations.SerializedName

data class ContentDto(
    @SerializedName("id")
    val id: String,
    
    @SerializedName("title")
    val title: String,
    
    @SerializedName("description")
    val description: String,
    
    @SerializedName("image_url")
    val imageUrl: String,
    
    @SerializedName("category")
    val category: String,
    
    @SerializedName("date")
    val date: String
)

fun ContentDto.toContentItem(): ContentItem {
    return ContentItem(
        id = id,
        title = title,
        description = description,
        imageUrl = imageUrl,
        category = category,
        date = date,
        isFavorite = false
    )
}
