package com.example.fpixel

import android.content.Intent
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

class RegisterActivity : AppCompatActivity() {

    private lateinit var etUsername: EditText
    private lateinit var etPhone: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnRegister: Button
    private lateinit var tvLogin: TextView
    private lateinit var tvError: TextView
    private val client = OkHttpClient()
    private val gson = Gson()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        // 初始化视图
        etUsername = findViewById(R.id.et_username)
        etPhone = findViewById(R.id.et_phone)
        etPassword = findViewById(R.id.et_password)
        btnRegister = findViewById(R.id.btn_register)
        tvLogin = findViewById(R.id.tv_login)
        tvError = findViewById(R.id.tv_error)

        // 设置注册按钮点击事件
        btnRegister.setOnClickListener {
            val username = etUsername.text.toString().trim()
            val phone = etPhone.text.toString().trim()
            val password = etPassword.text.toString().trim()

            // 表单验证
            if (username.isEmpty()) {
                showError("请输入用户名")
                return@setOnClickListener
            }
            if (username.length < 3) {
                showError("用户名长度不能小于3个字符")
                return@setOnClickListener
            }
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
            if (password.length < 6) {
                showError("密码长度不能小于6个字符")
                return@setOnClickListener
            }

            // 隐藏错误信息
            hideError()
            
            // 执行注册请求
            register(username, phone, password)
        }

        // 设置登录链接点击事件
        tvLogin.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun showError(message: String) {
        tvError.text = message
        tvError.visibility = TextView.VISIBLE
    }

    private fun hideError() {
        tvError.visibility = TextView.GONE
    }

    private fun register(username: String, phone: String, password: String) {
        // 创建请求体
        val formBody = FormBody.Builder()
            .add("username", username)
            .add("phone", phone)
            .add("password", password)
            .build()

        // 创建请求
        val request = Request.Builder()
            .url(Config.REGISTER_URL)
            .post(formBody)
            .build()

        // 发送请求
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                runOnUiThread {
                    Toast.makeText(this@RegisterActivity, "网络请求失败", Toast.LENGTH_SHORT).show()
                    Log.e("Register", "网络请求失败: ${e.message}")
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    if (it.isSuccessful) {
                        val responseBody = it.body?.string()
                        if (responseBody != null) {
                            try {
                                // 解析注册结果
                                val registerResponse = gson.fromJson(responseBody, RegisterResponse::class.java)
                                runOnUiThread {
                                    if (registerResponse.success) {
                                        // 注册成功，跳转到登录页面
                                        Toast.makeText(this@RegisterActivity, "注册成功，请登录", Toast.LENGTH_SHORT).show()
                                        startActivity(Intent(this@RegisterActivity, LoginActivity::class.java))
                                        finish()
                                    } else {
                                        // 注册失败，显示错误信息
                                        showError(registerResponse.message)
                                    }
                                }
                            } catch (e: Exception) {
                                runOnUiThread {
                                    Toast.makeText(this@RegisterActivity, "解析失败", Toast.LENGTH_SHORT).show()
                                    Log.e("Register", "解析失败: ${e.message}")
                                }
                            }
                        }
                    } else {
                        runOnUiThread {
                            Toast.makeText(this@RegisterActivity, "注册失败: ${it.code}", Toast.LENGTH_SHORT).show()
                            Log.e("Register", "注册失败: ${it.code}")
                        }
                    }
                }
            }
        })
    }

    // 注册响应数据类
    data class RegisterResponse(
        val success: Boolean,
        val message: String
    )
}
