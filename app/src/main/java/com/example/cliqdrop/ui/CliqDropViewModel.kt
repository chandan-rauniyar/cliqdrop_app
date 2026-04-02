package com.example.cliqdrop.ui

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cliqdrop.data.api.RetrofitClient
import com.example.cliqdrop.data.model.ShareInfoResponse
import com.example.cliqdrop.data.model.TextShareRequest
import com.example.cliqdrop.data.model.UploadResponse
import com.example.cliqdrop.utils.Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

sealed class UiState<out T> {
    object Idle : UiState<Nothing>()
    object Loading : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val message: String) : UiState<Nothing>()
}

class CliqDropViewModel : ViewModel() {

    private val api = RetrofitClient.instance
    private val json = Json { ignoreUnknownKeys = true }

    private val _shareState = MutableStateFlow<UiState<UploadResponse>>(UiState.Idle)
    val shareState: StateFlow<UiState<UploadResponse>> = _shareState.asStateFlow()

    private val _receiveState = MutableStateFlow<UiState<ShareInfoResponse>>(UiState.Idle)
    val receiveState: StateFlow<UiState<ShareInfoResponse>> = _receiveState.asStateFlow()

    private val _downloadState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val downloadState: StateFlow<UiState<String>> = _downloadState.asStateFlow()

    private fun parseError(response: Response<*>): String {
        return try {
            val errorJson = response.errorBody()?.string()
            if (errorJson != null) {
                val element = json.parseToJsonElement(errorJson)
                element.jsonObject["error"]?.jsonPrimitive?.content ?: "An unknown error occurred"
            } else {
                "Server error: ${response.code()}"
            }
        } catch (e: Exception) {
            "Error: ${response.code()}"
        }
    }

    fun shareText(content: String, expiresIn: Int, deleteAfterView: Boolean) {
        viewModelScope.launch {
            _shareState.value = UiState.Loading
            try {
                val response = api.shareText(
                    apiSecret = Constants.DEFAULT_API_SECRET,
                    clientId = "android-client",
                    request = TextShareRequest(content, expiresIn, deleteAfterView)
                )
                if (response.isSuccessful) {
                    val body = response.body()
                    if (body?.success == true) {
                        _shareState.value = UiState.Success(body)
                    } else {
                        _shareState.value = UiState.Error(body?.error ?: "Failed to share text")
                    }
                } else {
                    _shareState.value = UiState.Error(parseError(response))
                }
            } catch (e: Exception) {
                _shareState.value = UiState.Error(e.localizedMessage ?: "Network error")
            }
        }
    }

    fun uploadFile(file: File, expiresIn: Int, deleteAfterView: Boolean) {
        viewModelScope.launch {
            _shareState.value = UiState.Loading
            try {
                val requestFile = file.asRequestBody("application/octet-stream".toMediaTypeOrNull())
                val body = MultipartBody.Part.createFormData("file", file.name, requestFile)
                val expiresBody = expiresIn.toString().toRequestBody("text/plain".toMediaTypeOrNull())
                val deleteBody = deleteAfterView.toString().toRequestBody("text/plain".toMediaTypeOrNull())

                val response = api.uploadFile(
                    apiSecret = Constants.DEFAULT_API_SECRET,
                    clientId = "android-client",
                    file = body,
                    expiresIn = expiresBody,
                    deleteAfterView = deleteBody
                )
                if (response.isSuccessful) {
                    val responseBody = response.body()
                    if (responseBody?.success == true) {
                        _shareState.value = UiState.Success(responseBody)
                    } else {
                        _shareState.value = UiState.Error(responseBody?.error ?: "Failed to upload file")
                    }
                } else {
                    _shareState.value = UiState.Error(parseError(response))
                }
            } catch (e: Exception) {
                _shareState.value = UiState.Error(e.localizedMessage ?: "Network error")
            }
        }
    }

    fun receiveContent(code: String) {
        viewModelScope.launch {
            _receiveState.value = UiState.Loading
            try {
                val response = api.getShareByCode(
                    apiSecret = Constants.DEFAULT_API_SECRET,
                    clientId = "android-client",
                    code = code
                )
                if (response.isSuccessful) {
                    val body = response.body()
                    if (body?.success == true) {
                        _receiveState.value = UiState.Success(body)
                    } else {
                        // This case handles success=false even if HTTP status is 200-299
                        _receiveState.value = UiState.Error(body?.error ?: "Share not found or expired")
                    }
                } else {
                    // This handles non-200 responses (like 404, 400, 429)
                    _receiveState.value = UiState.Error(parseError(response))
                }
            } catch (e: Exception) {
                _receiveState.value = UiState.Error(e.localizedMessage ?: "Network error")
            }
        }
    }

    fun downloadFile(context: Context, code: String, filename: String, mimeType: String) {
        viewModelScope.launch {
            _downloadState.value = UiState.Loading
            try {
                val response = api.downloadFile(
                    apiSecret = Constants.DEFAULT_API_SECRET,
                    clientId = "android-client",
                    code = code
                )
                if (response.isSuccessful) {
                    val body = response.body()
                    if (body != null) {
                        val saved = saveFileToExternalStorage(context, body.byteStream(), filename, mimeType)
                        if (saved) {
                            _downloadState.value = UiState.Success("File downloaded: $filename")
                        } else {
                            _downloadState.value = UiState.Error("Failed to save file")
                        }
                    } else {
                        _downloadState.value = UiState.Error("Empty response body")
                    }
                } else {
                    _downloadState.value = UiState.Error(parseError(response))
                }
            } catch (e: Exception) {
                _downloadState.value = UiState.Error(e.localizedMessage ?: "Network error")
            }
        }
    }

    private suspend fun saveFileToExternalStorage(
        context: Context,
        inputStream: InputStream,
        filename: String,
        mimeType: String
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                uri?.let {
                    resolver.openOutputStream(it)?.use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                    return@withContext true
                }
            } else {
                val downloadsFolder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val file = File(downloadsFolder, filename)
                FileOutputStream(file).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mimeType), null)
                return@withContext true
            }
            false
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
    
    fun resetStates() {
        _shareState.value = UiState.Idle
        _receiveState.value = UiState.Idle
        _downloadState.value = UiState.Idle
    }
}
