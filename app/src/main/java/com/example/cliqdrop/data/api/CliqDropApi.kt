package com.example.cliqdrop.data.api

import com.example.cliqdrop.data.model.ShareInfoResponse
import com.example.cliqdrop.data.model.TextShareRequest
import com.example.cliqdrop.data.model.UploadResponse
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface CliqDropApi {

    @Multipart
    @POST("send/file")
    suspend fun uploadFile(
        @Header("x-api-secret") apiSecret: String,
        @Header("x-client-id") clientId: String,
        @Part file: MultipartBody.Part,
        @Part("expiresIn") expiresIn: RequestBody?,
        @Part("deleteAfterView") deleteAfterView: RequestBody?
    ): Response<UploadResponse>

    @POST("send/text")
    suspend fun shareText(
        @Header("x-api-secret") apiSecret: String,
        @Header("x-client-id") clientId: String,
        @Body request: TextShareRequest
    ): Response<UploadResponse>

    @GET("receive/{code}")
    suspend fun getShareByCode(
        @Header("x-api-secret") apiSecret: String,
        @Header("x-client-id") clientId: String,
        @Path("code") code: String
    ): Response<ShareInfoResponse>

    @Streaming
    @GET("download/{code}")
    suspend fun downloadFile(
        @Header("x-api-secret") apiSecret: String,
        @Header("x-client-id") clientId: String,
        @Path("code") code: String
    ): Response<ResponseBody>

    @GET("health")
    suspend fun healthCheck(
        @Header("x-api-secret") apiSecret: String,
        @Header("x-client-id") clientId: String
    ): Response<com.example.cliqdrop.data.model.BaseResponse<Unit>>
}
