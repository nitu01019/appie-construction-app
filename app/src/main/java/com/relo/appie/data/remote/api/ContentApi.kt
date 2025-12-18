package com.relo.appie.data.remote.api

import com.relo.appie.data.remote.dto.ContentDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

interface ContentApi {
    
    @GET("content")
    suspend fun getContent(): Response<List<ContentDto>>
    
    @GET("content/{id}")
    suspend fun getContentById(@Path("id") id: String): Response<ContentDto>
}
