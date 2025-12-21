package com.example.fpixel

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.gson.Gson
import okhttp3.*
import java.io.IOException

class LoginActivity : AppCompatActivity() {

    private lateinit var etPhone: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button
    private lateinit var tvRegister: TextView
    private lateinit var tvError: TextView
    private lateinit var sharedPreferences: SharedPreferences
    private val client = OkHttpClient()
    private val gson = Gson()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        // 初始化视图
        etPhone = findViewById(R.id.et_phone)
        etPassword = findViewById(R.id.et_password)
        btnLogin = findViewById(R.id.btn_login)
        tvRegister = findViewById(R.id.tv_register)
        tvError = findViewById(R.id.tv_error)
        sharedPreferences = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        

        // 设置登录按钮点击事件
        btnLogin.setOnClickListener {
            val phone = etPhone.text.toString().trim()
            val password = etPassword.text.toString().trim()

            // 表单验证
            if (phone.isEmpty()) {
                showError("请输入手机号")
                return@setOnClickListener
            }
            if (phone.length != 11) {
                showError("请输入正确的手机号")
                return@setOnClickListener
            }
            if (password.isEmpty()) {
                showError("请输入密码")
                return@setOnClickListener
            }

            // 隐藏错误信息
            hideError()
            
            // 执行登录请求
            login(phone, password)
        }

        // 设置注册链接点击事件
        tvRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun showError(message: String) {
        tvError.text = message
        tvError.visibility = TextView.VISIBLE
    }

    private fun hideError() {
        tvError.visibility = TextView.GONE
    }

    private fun login(phone: String, password: String) {
        // 创建请求体
        val formBody = FormBody.Builder()
            .add("phone", phone)
            .add("password", password)
            .build()

        // 创建请求
        val request = Request.Builder()
            .url(Config.LOGIN_URL)
            .post(formBody)
            .build()

        // 发送请求
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    Toast.makeText(this@LoginActivity, "网络请求失败", Toast.LENGTH_SHORT).show()
                    Log.e("Login", "网络请求失败: ${e.message}")
                    Log.e("Login", "请求URL: ${request.url}")
                    Log.e("Login", "请求方法: ${request.method}")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    Log.d("Login", "响应状态码: ${it.code}")
                    Log.d("Login", "响应头: ${it.headers}")
                    val responseBody = it.body?.string()
                    Log.d("Login", "响应体: $responseBody")
                    
                    runOnUiThread {
                        if (it.isSuccessful) {
                            if (responseBody != null) {
                                try {
                                    // 解析登录结果
                                    val loginResponse = gson.fromJson(responseBody, LoginResponse::class.java)
                                    if (loginResponse.success) {
                                        // 登录成功，保存token和用户信息
                                        with(sharedPreferences.edit()) {
                                            putString("access_token", loginResponse.data.access_token)
                                            putString("refresh_token", loginResponse.data.refresh_token)
                                            putString("user_id", loginResponse.data.user_id.toString())
                                            putString("username", loginResponse.data.username)
                                            putString("phone", loginResponse.data.phone)
                                            apply()
                                        }
                                        
                                        // 跳转到地图页面
                                        Toast.makeText(this@LoginActivity, "登录成功", Toast.LENGTH_SHORT).show()
                                        startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                                        finish()
                                    } else {
                                        // 登录失败，显示错误信息
                                        showError(loginResponse.message)
                                        Log.e("Login", "登录失败: ${loginResponse.message}")
                                    }
                                } catch (e: Exception) {
                                    Toast.makeText(this@LoginActivity, "解析失败", Toast.LENGTH_SHORT).show()
                                    Log.e("Login", "解析失败: ${e.message}")
                                    Log.e("Login", "响应体: $responseBody")
                                }
                            }
                        } else {
                            Toast.makeText(this@LoginActivity, "登录失败: ${it.code}", Toast.LENGTH_SHORT).show()
                            Log.e("Login", "登录失败: ${it.code}")
                            Log.e("Login", "响应体: $responseBody")
                        }
                    }
                }
            }
        })
    }

    // 登录响应数据类
    data class LoginResponse(
        val success: Boolean,
        val message: String,
        val data: LoginData
    )

    data class LoginData(
        val user_id: Int,
        val username: String,
        val phone: String,
        val access_token: String,
        val refresh_token: String,
        val token_type: String
    )
}
