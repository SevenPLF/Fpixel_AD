package com.example.fpixel

import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

// 请求数据类
data class VerifyLocationRequest(
    val current_address: String
)

// 响应数据类
class VerifyLocationResponse(
    val success: Boolean,
    val can_publish: Boolean,
    val reason: String,
    val is_official_address: Boolean,
    val user_type: String,
    val profile_address: String,
    val active_layers: Int? = null,
    val layer1_expire_time: String? = null,
    val layer2_expire_time: String? = null,
    val layer3_expire_time: String? = null,
    val layer1_lable: String? = null,
    val layer2_lable: String? = null,
    val layer3_lable: String? = null,
    val last_active_lable: String? = null,
    val layer1_operator: String? = null,
    val layer2_operator: String? = null,
    val layer3_operator: String? = null,
    val last_active_operator: String? = null
)

// 请求数据类：发布内容
class PublishContentRequest(
    val current_address: String,
    val content: String,
    val latitude: Double,
    val longitude: Double,
    val expire_time: Int
)

// 响应数据类：发布内容
class PublishContentResponse(
    val success: Boolean,
    val message: String,
    val data: PublishContentData? = null,
    val active_layers: Int? = null,
    val layer1_expire_time: String? = null,
    val layer2_expire_time: String? = null,
    val layer3_expire_time: String? = null,
    val layer1_operator: String? = null,
    val layer2_operator: String? = null,
    val layer3_operator: String? = null,
    val last_active_lable: String? = null,
    val last_active_operator: String? = null
)

// 发布内容数据类
class PublishContentData(
    val address: String,
    val level: Int,
    val pixel_id: Int,
    val last_active_lable: String? = null
)

// 响应数据类：用户信息
class UserInfoResponse(
    val success: Boolean,
    val data: UserInfoData? = null,
    val message: String? = null
)

// 用户信息数据类
class UserInfoData(
    val username: String,
    val profile_address: String,
    val user_type: String,
    val level: Int,
    val experience: Int,
    val points: Int,
    val is_real_name: Boolean,
    val phone: String,
    val avatar_url: String? = null
)

interface ApiService {
    @POST("location-verify/")
    suspend fun verifyLocation(
        @Header("Authorization") token: String,
        @Body request: VerifyLocationRequest
    ): VerifyLocationResponse
    
    @POST("publish-content/")
    suspend fun publishContent(
        @Header("Authorization") token: String,
        @Body request: PublishContentRequest
    ): PublishContentResponse
    
    // 获取用户信息的API，使用GET请求
    @retrofit2.http.GET("user-info/")
    suspend fun getUserInfo(
        @Header("Authorization") token: String
    ): UserInfoResponse
    
    // 获取所有激活地址的API，使用GET请求
    @retrofit2.http.GET("get-active-addresses/")
    suspend fun getActiveAddresses(
        @Header("Authorization") token: String
    ): ActiveAddressesResponse
}

// 响应数据类：所有激活地址
class ActiveAddressesResponse(
    val success: Boolean,
    val data: List<ActiveAddress>? = null
)

// 激活地址数据类
class ActiveAddress(
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val active_layers: Int,
    val last_active_lable: String
)

// 请求数据类：加时
class ExtendTimeRequest(
    val address: String,
    val layer_index: Int,
    val current_time: String
)

// 响应数据类：加时
class ExtendTimeResponse(
    val success: Boolean,
    val message: String,
    val data: ExtendTimeData? = null,
    val active_layers: Int? = null,
    val layer1_expire_time: String? = null,
    val layer2_expire_time: String? = null,
    val layer3_expire_time: String? = null,
    val layer1_operator: String? = null,
    val layer2_operator: String? = null,
    val layer3_operator: String? = null,
    val last_active_lable: String? = null,
    val last_active_operator: String? = null
)

// 加时数据类
class ExtendTimeData(
    val address: String,
    val layer_index: Int,
    val new_expire_time: String
)

// 更新ApiService接口，添加extendTime方法
interface ApiService {
    @POST("location-verify/")
    suspend fun verifyLocation(
        @Header("Authorization") token: String,
        @Body request: VerifyLocationRequest
    ): VerifyLocationResponse
    
    @POST("publish-content/")
    suspend fun publishContent(
        @Header("Authorization") token: String,
        @Body request: PublishContentRequest
    ): PublishContentResponse
    
    // 获取用户信息的API，使用GET请求
    @retrofit2.http.GET("user-info/")
    suspend fun getUserInfo(
        @Header("Authorization") token: String
    ): UserInfoResponse
    
    // 获取所有激活地址的API，使用GET请求
    @retrofit2.http.GET("get-active-addresses/")
    suspend fun getActiveAddresses(
        @Header("Authorization") token: String
    ): ActiveAddressesResponse
    
    // 加时API，使用POST请求
    @POST("extend-time/")
    suspend fun extendTime(
        @Header("Authorization") token: String,
        @Body request: ExtendTimeRequest
    ): ExtendTimeResponse
}
