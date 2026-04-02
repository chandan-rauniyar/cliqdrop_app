package com.example.cliqdrop.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BaseResponse<T>(
    val success: Boolean,
    val data: T? = null,
    val message: String? = null,
    val error: String? = null
)

@Serializable
data class UploadResponse(
    val success: Boolean,
    val code: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("delete_after_view") val deleteAfterView: Boolean? = null,
    @SerialName("word_count") val wordCount: Int? = null,
    val message: String? = null,
    val error: String? = null
)

@Serializable
data class ShareInfoResponse(
    val success: Boolean,
    val type: String? = null, // "file" or "text"
    val content: String? = null,
    @SerialName("file_info") val fileInfo: FileInfo? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("view_count") val viewCount: Int? = null,
    val message: String? = null,
    val error: String? = null
)

@Serializable
data class FileInfo(
    val filename: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("file_size") val fileSize: Long,
    @SerialName("size_mb") val sizeMb: String
)

@Serializable
data class TextShareRequest(
    val content: String,
    val expiresIn: Int? = 30,
    val deleteAfterView: Boolean? = false
)
