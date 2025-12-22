package com.example.fpixel

/**
 * 应用配置类，集中管理所有配置项
 */
object Config {
    // 服务器IP地址，统一管理
    private const val SERVER_IP = "192.168.100.199"
    
    // 服务器端口
    private const val SERVER_PORT = "8000"
    
    // 服务器基础URL
    val BASE_URL = "http://$SERVER_IP:$SERVER_PORT/"
    
    // API基础URL（包含/api/前缀）
    val API_BASE_URL = "${BASE_URL}api/"
    
    // 登录API地址
    val LOGIN_URL = "${API_BASE_URL}login/"
    
    // 注册API地址
    val REGISTER_URL = "${API_BASE_URL}register/"
    
    // 位置验证API地址
    val VERIFY_LOCATION_URL = "${API_BASE_URL}location-verify/"
    
    // 发布内容API地址
    val PUBLISH_CONTENT_URL = "${API_BASE_URL}publish-content/"
    
    // 获取用户信息API地址
    val USER_INFO_URL = "${API_BASE_URL}user-info/"
}