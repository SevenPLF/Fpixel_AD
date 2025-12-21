package com.example.fpixel

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitClient {
    // 从配置文件获取服务器地址
    private val BASE_URL = Config.API_BASE_URL
    
    // Retrofit实例
    private val retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
    
    // API服务实例
    val api: ApiService by lazy {
        retrofit.create(ApiService::class.java)
    }
}
