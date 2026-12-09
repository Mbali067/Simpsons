package com.simpsonsstore.dto

import org.springframework.data.domain.Page

data class PageResponse<T>(
    val items: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)

fun <T, R> Page<T>.toPageResponse(map: (T) -> R) =
    PageResponse(content.map(map), number, size, totalElements, totalPages)

data class UploadResponse(val url: String)
