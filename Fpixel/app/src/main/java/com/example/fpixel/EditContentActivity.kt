package com.example.fpixel

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EditContentActivity : AppCompatActivity() {

    private lateinit var btnCancel: Button
    private lateinit var tvTitle: TextView
    private lateinit var btnSend: Button
    private lateinit var etContent: EditText
    private lateinit var tvWordCount: TextView
    private lateinit var sbExpireTime: android.widget.SeekBar
    private lateinit var tvExpireTime: TextView
    private var expireTime: Int = 1
    
    companion object {
        const val EXTRA_CONTENT = "extra_content"
        const val MAX_WORD_COUNT = 140
        
        // 定位信息参数
        const val EXTRA_ADDRESS = "extra_address"
        const val EXTRA_LATITUDE = "extra_latitude"
        const val EXTRA_LONGITUDE = "extra_longitude"
    }

    // 定位信息
    private var currentAddress: String = ""
    private var latitude: Double = 0.0
    private var longitude: Double = 0.0
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_content)

        // 初始化视图
        btnCancel = findViewById(R.id.btn_cancel)
        tvTitle = findViewById(R.id.tv_title)
        btnSend = findViewById(R.id.btn_send)
        etContent = findViewById(R.id.et_content)
        tvWordCount = findViewById(R.id.tv_word_count)
        sbExpireTime = findViewById(R.id.sb_expire_time)
        tvExpireTime = findViewById(R.id.tv_expire_time)
        
        // 设置气泡存在时间选择器的监听事件
        sbExpireTime.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar?, progress: Int, fromUser: Boolean) {
                // 更新气泡存在时间
                expireTime = progress
                tvExpireTime.text = "${expireTime}小时"
            }
            
            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) {
                // 不需要处理
            }
            
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) {
                // 不需要处理
            }
        })

        // 获取传递的定位信息
        currentAddress = intent.getStringExtra(EXTRA_ADDRESS) ?: ""
        latitude = intent.getDoubleExtra(EXTRA_LATITUDE, 0.0)
        longitude = intent.getDoubleExtra(EXTRA_LONGITUDE, 0.0)

        // 设置初始状态
        btnSend.isEnabled = false
        tvWordCount.text = "0/${MAX_WORD_COUNT}"

        // 内容输入监听
        etContent.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                // 不需要处理
            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                // 更新字数统计
                val currentCount = s?.length ?: 0
                tvWordCount.text = "${currentCount}/${MAX_WORD_COUNT}"
                
                // 控制发送按钮状态
                btnSend.isEnabled = currentCount > 0 && currentCount <= MAX_WORD_COUNT
            }

            override fun afterTextChanged(s: android.text.Editable?) {
                // 限制字数
                if (s?.length ?: 0 > MAX_WORD_COUNT) {
                    s?.delete(MAX_WORD_COUNT, s.length)
                }
            }
        })

        // 取消按钮点击事件
        btnCancel.setOnClickListener {
            // 返回MainActivity，不传递任何数据
            finish()
        }

        // 发送按钮点击事件
        btnSend.setOnClickListener {
            val content = etContent.text.toString().trim()
            if (content.isNotEmpty() && content.length <= MAX_WORD_COUNT) {
                // 调用发布内容API
                publishContentToServer(content)
            } else {
                Toast.makeText(this, "内容长度必须在1-140字之间", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    // 从SharedPreferences获取JWT Token
    private fun getJwtToken(): String {
        val sharedPreferences = getSharedPreferences("app_prefs", MODE_PRIVATE)
        return sharedPreferences.getString("access_token", "") ?: ""
    }
    
    // 调用发布内容API
    private fun publishContentToServer(content: String) {
        // 从SharedPreferences获取JWT Token
        val token = getJwtToken()
        
        if (token.isEmpty()) {
            Toast.makeText(this, "请先登录", Toast.LENGTH_SHORT).show()
            // 跳转到登录页面
            val intent = Intent(this, LoginActivity::class.java)
            startActivity(intent)
            finish()
            return
        }
        
        // 使用协程进行网络请求
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // 调用发布内容API，传递气泡存在时间
                val response = RetrofitClient.api.publishContent(
                    "Bearer $token",
                    PublishContentRequest(currentAddress, content, latitude, longitude, expireTime)
                )
                
                // 在主线程中更新UI
                withContext(Dispatchers.Main) {
                    if (response.success) {
                        // 发布成功，返回编辑的内容
                        val resultIntent = Intent()
                        resultIntent.putExtra(EXTRA_CONTENT, content)
                        setResult(RESULT_OK, resultIntent)
                        finish()
                    } else {
                        // 发布失败，显示错误信息
                        val activeLayers = response.active_layers
                        if (activeLayers == 3) {
                            Toast.makeText(this@EditContentActivity, "该地址暂时不能发布内容", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this@EditContentActivity, "发布失败：${response.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            } catch (e: retrofit2.HttpException) {
                // HTTP错误处理
                withContext(Dispatchers.Main) {
                    if (e.code() == 401) {
                        // 401未授权，跳转到登录页面
                        val intent = Intent(this@EditContentActivity, LoginActivity::class.java)
                        startActivity(intent)
                        finish()
                    } else {
                        // 其他HTTP错误，尝试解析响应体
                        try {
                            val errorResponse = e.response()?.errorBody()?.string()
                            if (errorResponse != null) {
                                val gson = com.google.gson.Gson()
                                val publishResponse = gson.fromJson(errorResponse, PublishContentResponse::class.java)
                                
                                // 检查激活层数
                                val activeLayers = publishResponse.active_layers
                                if (activeLayers == 3) {
                                    Toast.makeText(this@EditContentActivity, "该地址暂时不能发布内容", Toast.LENGTH_SHORT).show()
                                } else {
                                    // 显示具体错误信息
                                    Toast.makeText(this@EditContentActivity, "发布失败：${publishResponse.message}", Toast.LENGTH_SHORT).show()
                                }
                                return@withContext
                            }
                        } catch (parseException: Exception) {
                            // 解析失败，显示默认错误信息
                        }
                        // 默认HTTP错误信息
                        Toast.makeText(this@EditContentActivity, "HTTP错误：${e.code()}", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                // 其他网络请求失败
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@EditContentActivity, "网络请求失败：${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}