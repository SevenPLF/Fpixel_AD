package com.example.fpixel

import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import android.widget.TextView
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.RelativeLayout
import android.widget.Toast
import android.location.LocationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.amap.api.maps.AMap
import com.amap.api.maps.MapView
import com.amap.api.maps.model.MyLocationStyle
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.LatLng
import com.amap.api.location.AMapLocationClient
import com.amap.api.location.AMapLocationClientOption
import com.amap.api.location.AMapLocation
import com.amap.api.maps.MapsInitializer
import android.util.Log
import android.view.View
import android.view.LayoutInflater
import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.widget.Button
import android.widget.ImageButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.fpixel.RetrofitClient
import com.example.fpixel.ApiService
import com.example.fpixel.VerifyLocationRequest
import com.example.fpixel.VerifyLocationResponse

class MainActivity : AppCompatActivity() {

    private lateinit var mapView: MapView
    private lateinit var aMap: AMap
    private lateinit var locationClient: AMapLocationClient
    
    // 当前定位结果
    private var currentLocation: AMapLocation? = null
    // 当前定位地址
    private var currentAddress: String = ""
    // 当前定位标记
    private var currentMarker: com.amap.api.maps.model.Marker? = null
    // 存储地图上的所有标记
    private val markerList = mutableListOf<com.amap.api.maps.model.Marker>()
    // 激活层数、过期时间和操作用户
    private var currentActiveLayers: Int = 0
    private var currentLayer1ExpireTime: String? = null
    private var currentLayer2ExpireTime: String? = null
    private var currentLayer3ExpireTime: String? = null
    private var currentLastActiveLable: String? = null
    private var currentLastActiveOperator: String? = null
    private var currentLayer1Operator: String? = null
    private var currentLayer2Operator: String? = null
    private var currentLayer3Operator: String? = null
    
    // 底部导航栏相关视图
    private lateinit var tabDiscover: LinearLayout
    private lateinit var tabContacts: LinearLayout
    private lateinit var tabPublish: LinearLayout
    private lateinit var tabMe: LinearLayout
    private lateinit var ivDiscover: ImageView
    private lateinit var ivContacts: ImageView
    private lateinit var ivPublish: ImageView
    private lateinit var ivMe: ImageView
    private lateinit var tvDiscover: TextView
    private lateinit var tvContacts: TextView
    private lateinit var tvPublish: TextView
    private lateinit var tvMe: TextView
    
    // 刷新按钮
    private lateinit var btnRefresh: ImageButton
    
    // 底部详细信息面板
    private lateinit var detailPanel: LinearLayout
    private lateinit var detailTitle: TextView
    private lateinit var detailContent: TextView
    private lateinit var btnClose: Button
    private lateinit var btnExtendTime: LinearLayout
    private lateinit var tvRemainingTime: TextView
    private lateinit var detailLayerCircle: RelativeLayout
    private lateinit var detailLayerText: TextView
    private lateinit var detailOperatorUser: TextView
    
    // 我的页面相关视图
    private lateinit var mePage: LinearLayout
    private lateinit var userAvatar: ImageView
    private lateinit var userName: TextView
    private lateinit var userAddress: TextView
    private lateinit var userType: TextView
    private lateinit var userLevel: TextView
    private lateinit var userExperience: TextView
    private lateinit var userPoints: TextView
    private lateinit var userRealName: TextView
    private lateinit var userPhone: TextView
    private lateinit var btnLogout: Button
    
    // 权限请求码
    private val LOCATION_PERMISSION_REQUEST_CODE = 100
    // 编辑内容请求码
    private val EDIT_CONTENT_REQUEST_CODE = 200

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // 检查登录状态
        checkLoginStatus()
        
        // 隐私合规设置 - 在构造MapView之前必须调用
        MapsInitializer.updatePrivacyShow(this, true, true)
        MapsInitializer.updatePrivacyAgree(this, true)

        // 隐私合规设置 - 定位SDK的隐私设置
        AMapLocationClient.updatePrivacyShow(this, true, true)
        AMapLocationClient.updatePrivacyAgree(this, true)

        mapView = findViewById(R.id.map_view)
        mapView.onCreate(savedInstanceState)
        aMap = mapView.map

        // 初始设置为2D标准地图
        aMap.mapType = AMap.MAP_TYPE_NORMAL
        
        // 设置自定义信息窗口适配器
        aMap.setInfoWindowAdapter(object : com.amap.api.maps.AMap.InfoWindowAdapter {
            override fun getInfoContents(marker: com.amap.api.maps.model.Marker?): View? {
                // 使用自定义布局创建信息窗口内容
                val view = LayoutInflater.from(this@MainActivity).inflate(R.layout.custom_info_window, null)
                
                // 设置标题（当前地址）
                val titleTextView = view.findViewById<TextView>(R.id.info_window_title)
                titleTextView.text = marker?.title ?: ""
                
                // 设置内容（最后激活的lable）
                val contentTextView = view.findViewById<TextView>(R.id.info_window_content)
                contentTextView.text = marker?.snippet ?: ""
                
                // 从marker的自定义属性中获取激活层数
                val activeLayers = marker?.getObject() as? Int ?: 0
                
                // 设置右侧圆圈内的激活层数
                val layerCircle = view.findViewById<RelativeLayout>(R.id.info_window_layer_circle)
                val layerText = view.findViewById<TextView>(R.id.info_window_layer_text)
                layerText.text = "${activeLayers}"
                
                // 根据激活层数设置圆圈背景色
                if (activeLayers >= 3) {
                    // 三层时使用红色
                    layerCircle.setBackgroundResource(R.drawable.layer_circle_background_red)
                } else {
                    // 不足三层时使用蓝色
                    layerCircle.setBackgroundResource(R.drawable.layer_circle_background)
                }
                
                return view
            }
            
            override fun getInfoWindow(marker: com.amap.api.maps.model.Marker?): View? {
                // 返回null表示使用默认的信息窗口框架，只自定义内容
                return null
            }
        })
        
        // 设置信息窗口点击事件
        aMap.setOnInfoWindowClickListener { marker ->
            if (marker.title != null && marker.snippet != null) {
                val title = marker.title!!
                val content = marker.snippet!!
                
                // 点击气泡时，获取最新的激活层数和过期时间，然后显示底部详细信息面板
                // 更新currentAddress为点击的地址
                currentAddress = title
                verifyLocationWithApi(currentAddress, isInitialization = true) {
                    // 回调函数，获取到最新信息后显示详细信息面板
                    showDetailPanel(title, content)
                }
            }
        }
        
        // 设置地图单击事件，关闭当前显示的气泡
        aMap.setOnMapClickListener {
            // 关闭当前显示的信息窗口
            // 遍历所有标记，隐藏它们的信息窗口
            for (marker in markerList) {
                marker.hideInfoWindow()
            }
            // 隐藏当前定位标记的信息窗口
            currentMarker?.hideInfoWindow()
            // 隐藏底部详细信息面板
            hideDetailPanel()
        }
        
        // 获取所有激活的地址并在地图上显示
        getAllActiveAddresses()

        // 初始化底部导航栏
        initBottomNavigation()
        
        // 初始化底部详细信息面板
        initDetailPanel()
        
        // 初始化刷新按钮
        btnRefresh = findViewById(R.id.btn_refresh)
        btnRefresh.setOnClickListener {
            // 点击刷新按钮，重新获取所有激活的地址并更新地图上的气泡信息
            getAllActiveAddresses()
            // 显示刷新成功提示
            Toast.makeText(this@MainActivity, "刷新成功", Toast.LENGTH_SHORT).show()
        }
        
        // 初始化我的页面
        initMePage()
        
        // 默认选中发现标签
        setSelectedTab(0)
        
        // 检查并请求定位权限
        checkAndRequestLocationPermission()
    }
    
    /**
     * 初始化底部导航栏
     */
    private fun initBottomNavigation() {
        // 初始化导航栏视图
        tabDiscover = findViewById(R.id.tab_discover)
        tabContacts = findViewById(R.id.tab_contacts)
        tabPublish = findViewById(R.id.tab_publish)
        tabMe = findViewById(R.id.tab_me)
        ivDiscover = findViewById(R.id.iv_discover)
        ivContacts = findViewById(R.id.iv_contacts)
        ivPublish = findViewById(R.id.iv_publish)
        ivMe = findViewById(R.id.iv_me)
        tvDiscover = findViewById(R.id.tv_discover)
        tvContacts = findViewById(R.id.tv_contacts)
        tvPublish = findViewById(R.id.tv_publish)
        tvMe = findViewById(R.id.tv_me)
        
        // 设置点击事件
        tabDiscover.setOnClickListener {
            setSelectedTab(0)
        }
        
        tabContacts.setOnClickListener {
            setSelectedTab(1)
        }
        
        tabPublish.setOnClickListener {
            // 点击发布按钮前，关闭详细信息面板
            hideDetailPanel()
            // 发布按钮点击事件：获取当前地址并验证
            getCurrentLocationAndVerify()
        }
        
        tabMe.setOnClickListener {
            setSelectedTab(3)
        }
    }
    
    /**
     * 设置选中的标签
     * @param position 标签位置：0-发现，1-通讯录，2-发布，3-我
     */
    private fun initMePage() {
        // 初始化视图
        mePage = findViewById(R.id.me_page)
        userAvatar = findViewById(R.id.user_avatar)
        userName = findViewById(R.id.user_name)
        userAddress = findViewById(R.id.user_address)
        userType = findViewById(R.id.user_type)
        userLevel = findViewById(R.id.user_level)
        userExperience = findViewById(R.id.user_experience)
        userPoints = findViewById(R.id.user_points)
        userRealName = findViewById(R.id.user_real_name)
        userPhone = findViewById(R.id.user_phone)
        btnLogout = findViewById(R.id.btn_logout)
        
        // 设置退出登录按钮点击事件
        btnLogout.setOnClickListener {
            // 清除本地存储的Token
            val sharedPreferences = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            sharedPreferences.edit().remove("access_token").apply()
            
            // 显示退出登录成功提示
            Toast.makeText(this@MainActivity, "已退出登录", Toast.LENGTH_SHORT).show()
            
            // 更新用户信息显示
            updateUserInfo()
        }
        
        // 更新用户信息显示
        updateUserInfo()
    }
    
    /**
     * 更新用户信息显示
     */
    private fun updateUserInfo() {
        val token = getJwtToken()
        if (token.isEmpty()) {
            // 未登录状态
            userName.text = "未登录"
            userAddress.text = ""
            userType.text = ""
            userLevel.text = ""
            userExperience.text = ""
            userPoints.text = ""
            userRealName.text = ""
            userPhone.text = ""
            return
        }
        
        // 已登录状态，从后端获取真实用户信息
        Log.d("UserInfo", "开始从后端获取用户信息")
        
        // 使用协程进行网络请求
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // 调用后端API获取用户信息
                val response = RetrofitClient.api.getUserInfo(
                    "Bearer $token"
                )
                
                Log.d("UserInfo", "API调用成功，response=$response")
                
                // 在主线程中更新UI
                withContext(Dispatchers.Main) {
                    if (response.success && response.data != null) {
                        // 更新用户信息显示
                        userName.text = response.data.username
                        userAddress.text = response.data.profile_address
                        userType.text = response.data.user_type
                        userLevel.text = "${response.data.level}"
                        userExperience.text = "${response.data.experience}"
                        userPoints.text = "${response.data.points}"
                        userRealName.text = if (response.data.is_real_name) "已认证" else "未认证"
                        userPhone.text = response.data.phone
                        
                        // 这里可以添加头像加载逻辑，如果后端提供了avatar_url
                        if (response.data.avatar_url != null && response.data.avatar_url.isNotEmpty()) {
                            // 使用Glide或其他图片加载库加载头像
                            // Glide.with(this@MainActivity).load(response.data.avatar_url).into(userAvatar)
                            Log.d("UserInfo", "头像URL: ${response.data.avatar_url}")
                        }
                    } else {
                        // API调用失败，显示默认信息
                        Log.e("UserInfo", "获取用户信息失败: ${response.message}")
                        userName.text = "用户"
                        userAddress.text = ""
                        userType.text = "普通用户"
                        userLevel.text = "1"
                        userExperience.text = "0"
                        userPoints.text = "0"
                        userRealName.text = "未认证"
                        userPhone.text = ""
                    }
                }
            } catch (e: retrofit2.HttpException) {
                // HTTP错误处理
                withContext(Dispatchers.Main) {
                    if (e.code() == 401) {
                        // 401未授权，直接跳转到登录页面，不提示信息
                        val intent = Intent(this@MainActivity, LoginActivity::class.java)
                        startActivity(intent)
                    } else {
                        // 其他HTTP错误，显示默认信息
                        Log.e("UserInfo", "获取用户信息HTTP错误: ${e.code()}", e)
                        userName.text = "用户"
                        userAddress.text = ""
                        userType.text = "普通用户"
                        userLevel.text = "1"
                        userExperience.text = "0"
                        userPoints.text = "0"
                        userRealName.text = "未认证"
                        userPhone.text = ""
                    }
                }
            } catch (e: Exception) {
                // 网络请求失败，显示默认信息
                Log.e("UserInfo", "获取用户信息异常: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    userName.text = "用户"
                    userAddress.text = ""
                    userType.text = "普通用户"
                    userLevel.text = "1"
                    userExperience.text = "0"
                    userPoints.text = "0"
                    userRealName.text = "未认证"
                    userPhone.text = ""
                }
            }
        }
    }
    
    private fun setSelectedTab(position: Int) {
        // 重置所有标签状态
        resetAllTabs()
        
        // 切换标签前，关闭详细信息面板
        hideDetailPanel()
        
        // 隐藏所有页面
        mapView.visibility = View.GONE
        mePage.visibility = View.GONE
        
        // 设置选中标签状态
        when (position) {
            0 -> {
                // 发现标签（地图页面）
                ivDiscover.isSelected = true
                tvDiscover.isSelected = true
                // 显示地图，隐藏其他页面
                mapView.visibility = View.VISIBLE
                // 当地图重新显示时，确保地图状态正确
                mapView.onResume()
            }
            1 -> {
                // 通讯录标签
                ivContacts.isSelected = true
                tvContacts.isSelected = true
                // 隐藏地图，显示通讯录页面
                mapView.visibility = View.GONE
                mapView.onPause()
                // 这里可以添加通讯录页面的显示逻辑
            }
            2 -> {
                // 发布标签
                ivPublish.isSelected = true
                tvPublish.isSelected = true
                // 隐藏地图，显示发布页面
                mapView.visibility = View.GONE
                mapView.onPause()
                // 这里可以添加发布页面的显示逻辑
            }
            3 -> {
                // 我标签
                ivMe.isSelected = true
                tvMe.isSelected = true
                // 隐藏地图，显示个人中心页面
                mapView.visibility = View.GONE
                mapView.onPause()
                // 显示我的页面
                mePage.visibility = View.VISIBLE
            }
        }
    }
    
    /**
     * 重置所有标签状态
     */
    private fun resetAllTabs() {
        // 重置所有图标和文字状态
        ivDiscover.isSelected = false
        ivContacts.isSelected = false
        ivPublish.isSelected = false
        ivMe.isSelected = false
        tvDiscover.isSelected = false
        tvContacts.isSelected = false
        tvPublish.isSelected = false
        tvMe.isSelected = false
    }
    
    // 检查并请求定位权限
    private fun checkAndRequestLocationPermission() {
        // 检查定位权限是否已授予
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            // 请求定位权限
            ActivityCompat.requestPermissions(this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                LOCATION_PERMISSION_REQUEST_CODE)
        } else {
            // 权限已授予，初始化定位
            initLocation()
        }
    }
    
    // 处理权限请求结果
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // 权限授予成功，初始化定位
                initLocation()
            } else {
                // 权限授予失败，显示提示信息
                Log.e("AMap_Permission", "定位权限被拒绝")
            }
        }
    }
    
    private fun initLocation() {
        // 检查定位服务是否开启
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val isGpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val isNetworkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        
        if (!isGpsEnabled && !isNetworkEnabled) {
            // 定位服务未开启，弹出提示对话框
            AlertDialog.Builder(this)
                .setTitle("定位服务未开启")
                .setMessage("请开启定位服务以获取当前位置")
                .setPositiveButton("去开启") { _, _ ->
                    // 跳转到定位服务设置页面
                    val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                    startActivity(intent)
                }
                .setNegativeButton("取消", null)
                .show()
            return
        }
        
        // 初始化定位
        locationClient = AMapLocationClient(applicationContext)
        
        // 设置定位监听器
        locationClient.setLocationListener { amapLocation ->
            if (amapLocation != null) {
                if (amapLocation.errorCode == 0) {
                    // 定位成功
                    Log.d("AMap_Location", "定位成功：${amapLocation.latitude}, ${amapLocation.longitude}")
                    
                    // 保存当前定位结果
                    currentLocation = amapLocation
                    
                    // 获取定位地址并处理
                    val fullAddress = amapLocation.address ?: "未知地址"
                    // 保存完整地址
                    currentAddress = fullAddress
                    // 处理地址，移除省市县等信息
                    val simpleAddress = fullAddress.substringAfterLast("市")
                        .substringAfterLast("区")
                        .substringAfterLast("县")
                        .trim()
                    val displayAddress = if (simpleAddress.isEmpty()) fullAddress else simpleAddress
                    
                    // 将地图中心点移动到定位位置，缩放级别设为15
                    val latLng = LatLng(amapLocation.latitude, amapLocation.longitude)
                    val cameraUpdate = com.amap.api.maps.CameraUpdateFactory.newLatLngZoom(latLng, 15f)
                    aMap.moveCamera(cameraUpdate)
                    
                    // 清除之前的标记
                    aMap.clear()
                    
                    // 打印当前地址
                    Log.d("Publish", "当前地址：$currentAddress")
                    runOnUiThread {
                        Toast.makeText(this@MainActivity, "当前地址：$currentAddress", Toast.LENGTH_SHORT).show()
                    }
                    
                    // 在当前位置显示信息窗口
                    val markerOptions = com.amap.api.maps.model.MarkerOptions()
                        .position(latLng)
                        .title(displayAddress)
                        .snippet("正在获取信息...")
                        .draggable(false)
                    currentMarker = aMap.addMarker(markerOptions)
                    currentMarker?.showInfoWindow()
                    
                    // 定位成功后，立即调用verifyLocationWithApi获取当前地址的激活层数和最后激活的lable内容
                    // isInitialization参数为true，表示是初始化调用，只验证地址信息，不跳转到编辑页面
                    verifyLocationWithApi(currentAddress, isInitialization = true) {
                        // 回调函数，在获取到当前地址的激活层数后，再获取所有激活的地址并在地图上显示
                        getAllActiveAddresses()
                    }
                    
                    // 确保定位蓝点可见
                    aMap.isMyLocationEnabled = true
                } else {
                    // 定位失败
                    Log.e("AMap_Location", "定位失败：${amapLocation.errorCode} - ${amapLocation.errorInfo}")
                    runOnUiThread {
                        Toast.makeText(this@MainActivity, "定位失败：${amapLocation.errorInfo}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        
        val locationOption = AMapLocationClientOption().apply {
            // 使用高精度定位模式
            locationMode = AMapLocationClientOption.AMapLocationMode.Hight_Accuracy
            // 单次定位
            isOnceLocation = true
            // 开启地址信息
            isNeedAddress = true
        }
        locationClient.setLocationOption(locationOption)

        // 设置定位蓝点样式，隐藏定位圆圈
        val myLocationStyle = MyLocationStyle()
        // 设置定位类型为不显示定位圆圈
        myLocationStyle.myLocationType(MyLocationStyle.LOCATION_TYPE_SHOW)
        // 关闭定位蓝点显示
        myLocationStyle.myLocationIcon(null)
        // 禁用定位圆圈
        myLocationStyle.strokeWidth(0f)
        myLocationStyle.radiusFillColor(android.graphics.Color.TRANSPARENT)
        aMap.myLocationStyle = myLocationStyle

        // 启用定位功能（但不显示蓝点和圆圈）
        aMap.isMyLocationEnabled = true
        // 去掉地图缩放按钮
        aMap.uiSettings.isZoomControlsEnabled = false
        // 显示高德原生的定位按钮
        aMap.uiSettings.isMyLocationButtonEnabled = true
        
        // 高德地图的定位按钮点击事件不需要额外设置监听器
        // 定位按钮点击后会自动触发定位，并回调setLocationListener
        // 我们已经在setLocationListener中处理了定位成功后的逻辑，会更新气泡内容

        // 启动定位服务（页面初始化时获取一次定位）
        locationClient.startLocation()
    }
    
    /**
     * 初始化底部详细信息面板
     */
    private fun initDetailPanel() {
        // 初始化详细信息面板视图
        detailPanel = findViewById<LinearLayout>(R.id.detail_panel)
        detailTitle = findViewById<TextView>(R.id.detail_title)
        detailContent = findViewById<TextView>(R.id.detail_content)
        btnClose = findViewById<Button>(R.id.btn_close)
        btnExtendTime = findViewById<LinearLayout>(R.id.btn_extend_time)
        tvRemainingTime = findViewById<TextView>(R.id.tv_remaining_time)
        detailLayerCircle = findViewById<RelativeLayout>(R.id.detail_layer_circle)
        detailLayerText = findViewById<TextView>(R.id.detail_layer_text)
        detailOperatorUser = findViewById<TextView>(R.id.detail_operator_user)
        
        // 设置关闭按钮点击事件
        btnClose.setOnClickListener {
            // 隐藏详细信息面板
            hideDetailPanel()
        }
        
        // 设置加时按钮点击事件
        btnExtendTime.setOnClickListener {
            // 调用加时功能
            extendActiveLayerTime()
        }
    }
    
    /**
     * 计算剩余时间
     */
    private fun calculateRemainingTime(expireTimeStr: String?): String {
        Log.d("RemainingTime", "计算剩余时间，expireTimeStr=$expireTimeStr")
        if (expireTimeStr.isNullOrEmpty()) {
            Log.d("RemainingTime", "expireTimeStr为空，返回已过期")
            return "已过期"
        }
        
        try {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
            val expireTime = sdf.parse(expireTimeStr)
            val currentTime = Date()
            
            Log.d("RemainingTime", "当前时间：${sdf.format(currentTime)}")
            Log.d("RemainingTime", "过期时间：${expireTime?.let { sdf.format(it) } ?: "无效"}")
            
            if (expireTime == null || currentTime.after(expireTime)) {
                Log.d("RemainingTime", "时间已过期或无效")
                return "已过期"
            }
            
            val diff = expireTime.time - currentTime.time
            val totalHours = diff / (1000.0 * 60.0 * 60.0) // 总小时数，带小数
            
            val remainingTime = if (totalHours < 24) {
                // 不足一天，以小时为单位，保留一位小数
                String.format("%.1f小时", totalHours)
            } else {
                // 超过一天，以天和小时为单位，小时保留一位小数
                val days = totalHours.toInt() / 24
                val remainingHours = totalHours % 24
                String.format("%d天%.1f小时", days, remainingHours)
            }
            
            Log.d("RemainingTime", "计算得到的剩余时间：$remainingTime")
            
            return remainingTime
        } catch (e: Exception) {
            Log.d("RemainingTime", "时间格式错误：${e.message}")
            return "时间格式错误"
        }
    }
    
    /**
     * 为当前激活层加时
     */
    private fun extendActiveLayerTime() {
        // 检查当前地址是否有激活层
        if (currentActiveLayers == 0) {
            Toast.makeText(this@MainActivity, "当前地址没有激活的层级，无法加时", Toast.LENGTH_SHORT).show()
            return
        }
        
        // 确定当前激活的是哪一层
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
        val currentTime = sdf.format(Date())
        
        // 确定当前激活的层级索引
        val layerIndex = when {
            currentLayer3ExpireTime != null -> 3
            currentLayer2ExpireTime != null -> 2
            else -> 1
        }
        
        Log.d("ExtendTime", "当前激活层：$layerIndex")
        Log.d("ExtendTime", "当前地址：$currentAddress")
        
        // 从SharedPreferences获取JWT Token
        val token = getJwtToken()
        if (token.isEmpty()) {
            Toast.makeText(this@MainActivity, "请先登录获取Token", Toast.LENGTH_SHORT).show()
            // 跳转到登录页面
            val intent = Intent(this@MainActivity, LoginActivity::class.java)
            startActivity(intent)
            return
        }
        
        // 使用协程进行网络请求
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Log.d("ExtendTime", "准备调用extendTime API")
                // 调用后端API进行加时
                val response = RetrofitClient.api.extendTime(
                    "Bearer $token",
                    ExtendTimeRequest(
                        address = currentAddress,
                        layer_index = layerIndex,
                        current_time = currentTime
                    )
                )
                
                Log.d("ExtendTime", "API调用成功，response=$response")
                // 在主线程中更新UI
                withContext(Dispatchers.Main) {
                    if (response.success) {
                        // 更新当前激活层的过期时间
                        when (layerIndex) {
                            1 -> currentLayer1ExpireTime = response.layer1_expire_time
                            2 -> currentLayer2ExpireTime = response.layer2_expire_time
                            3 -> currentLayer3ExpireTime = response.layer3_expire_time
                        }
                        
                        // 更新剩余时间显示
                        if (currentActiveLayers > 0) {
                            // 只显示最后激活的层的剩余时间
                            val lastLayerExpireTime = when {
                                currentLayer3ExpireTime != null -> currentLayer3ExpireTime
                                currentLayer2ExpireTime != null -> currentLayer2ExpireTime
                                else -> currentLayer1ExpireTime
                            }
                            if (lastLayerExpireTime != null) {
                                tvRemainingTime.text = calculateRemainingTime(lastLayerExpireTime)
                            } else {
                                tvRemainingTime.text = "已过期"
                            }
                        }
                        
                        // 显示加时成功提示
                        Toast.makeText(this@MainActivity, response.message, Toast.LENGTH_SHORT).show()
                    } else {
                        // 加时失败，显示原因
                        Toast.makeText(this@MainActivity, response.message, Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: retrofit2.HttpException) {
                // HTTP错误处理
                withContext(Dispatchers.Main) {
                    if (e.code() == 401) {
                        // 401未授权，直接跳转到登录页面
                        val intent = Intent(this@MainActivity, LoginActivity::class.java)
                        startActivity(intent)
                    } else {
                        // 其他HTTP错误，显示默认错误信息
                        Toast.makeText(this@MainActivity, "HTTP错误：${e.code()}", Toast.LENGTH_SHORT).show()
                        Log.e("ExtendTime", "HTTP错误", e)
                    }
                }
            } catch (e: Exception) {
                // 其他网络请求失败
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "网络请求失败：${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("ExtendTime", "网络请求失败", e)
                }
            }
        }
    }
    
    /**
     * 显示详细信息面板
     * @param title 气泡标题
     * @param content 气泡内容
     */
    private fun showDetailPanel(title: String, content: String) {
        // 构建详细信息内容
        val detailBuilder = StringBuilder()
        detailBuilder.append("$currentAddress\n")
        detailBuilder.append("\n")
        detailBuilder.append(content)
        
        // 设置详细信息
        detailTitle.text = title
        detailContent.text = detailBuilder.toString()
        
        // 设置激活层数圆圈
        detailLayerText.text = "${currentActiveLayers}"
        // 根据激活层数设置圆圈背景色
        if (currentActiveLayers >= 3) {
            // 三层时使用红色
            detailLayerCircle.setBackgroundResource(R.drawable.layer_circle_background_red)
        } else {
            // 不足三层时使用蓝色
            detailLayerCircle.setBackgroundResource(R.drawable.layer_circle_background)
        }
        
        // 设置剩余时间
        if (currentActiveLayers > 0) {
            // 只显示最后激活的层的剩余时间
            val lastLayerExpireTime = when {
                currentLayer3ExpireTime != null -> currentLayer3ExpireTime
                currentLayer2ExpireTime != null -> currentLayer2ExpireTime
                else -> currentLayer1ExpireTime
            }
            if (lastLayerExpireTime != null) {
                tvRemainingTime.text = calculateRemainingTime(lastLayerExpireTime)
            } else {
                tvRemainingTime.text = "已过期"
            }
            
            // 设置最后激活的层的操作用户
            detailOperatorUser.text = currentLastActiveOperator ?: "未知用户"
        } else {
            tvRemainingTime.text = "0小时"
            detailOperatorUser.text = ""
        }
        
        // 显示面板
        detailPanel.visibility = View.VISIBLE
        
        // 添加显示动画
        detailPanel.alpha = 0f
        detailPanel.scaleY = 0f
        detailPanel.animate()
            .alpha(1f)
            .scaleY(1f)
            .setDuration(300)
            .setInterpolator(android.view.animation.AccelerateDecelerateInterpolator())
            .start()
    }
    
    /**
     * 隐藏详细信息面板
     */
    private fun hideDetailPanel() {
        // 添加隐藏动画
        detailPanel.animate()
            .alpha(0f)
            .scaleY(0f)
            .setDuration(300)
            .setInterpolator(android.view.animation.AccelerateDecelerateInterpolator())
            .withEndAction {
                // 动画结束后隐藏视图
                detailPanel.visibility = View.GONE
            }
            .start()
    }
    
    /**
     * 获取当前位置并进行验证
     */
    private fun getCurrentLocationAndVerify() {
        // 重新获取定位
        locationClient.startLocation()
        
        // 1秒后检查定位结果并进行验证
        Handler().postDelayed({
            runOnUiThread {
                // 检查是否有定位结果
                if (currentLocation != null && currentLocation?.errorCode == 0) {
                    // 打印当前地址
                    Log.d("Publish", "当前地址：$currentAddress")
                    Toast.makeText(this, "当前地址：$currentAddress", Toast.LENGTH_SHORT).show()
                    
                    // 调用实际的API验证
                    verifyLocationWithApi(currentAddress)
                } else {
                    Toast.makeText(this, "获取定位失败，请重试", Toast.LENGTH_SHORT).show()
                }
            }
        }, 1000)
    }
    
    // 保存JWT Token到SharedPreferences
    private fun saveJwtToken(token: String) {
        val sharedPreferences = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        sharedPreferences.edit().putString("access_token", token).apply()
    }
    
    // 从SharedPreferences获取JWT Token
    private fun getJwtToken(): String {
        val sharedPreferences = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        return sharedPreferences.getString("access_token", "") ?: ""
    }
    
    // 获取所有激活的地址并在地图上显示
    private fun getAllActiveAddresses() {
        // 从SharedPreferences获取JWT Token
        val token = getJwtToken()
        
        // 使用协程进行网络请求
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Log.d("GetActiveAddresses", "准备调用getActiveAddresses API，token=$token")
                Log.d("GetActiveAddresses", "API基础URL: ${Config.API_BASE_URL}")
                // 调用Django API获取所有激活的地址
                val response = RetrofitClient.api.getActiveAddresses("Bearer $token")
                
                Log.d("GetActiveAddresses", "API调用成功，response=$response")
                Log.d("GetActiveAddresses", "API调用成功，success=${response.success}")
                Log.d("GetActiveAddresses", "API调用成功，data=${response.data}")
                Log.d("GetActiveAddresses", "API调用成功，data.size=${response.data?.size ?: 0}")
                // 在主线程中更新UI
                withContext(Dispatchers.Main) {
                    if (response.success && response.data != null) {
                        Log.d("GetActiveAddresses", "开始处理激活地址，数量=${response.data.size}")
                        // 清除地图上现有的所有标记（除了当前定位标记）
                        clearAllMarkers()
                        Log.d("GetActiveAddresses", "清除现有标记成功")
                        
                        // 遍历所有激活的地址，在地图上添加标记
                        for (i in response.data.indices) {
                            val activeAddress = response.data[i]
                            Log.d("GetActiveAddresses", "处理第${i+1}个激活地址：$activeAddress")
                            Log.d("GetActiveAddresses", "地址：${activeAddress.address}")
                            Log.d("GetActiveAddresses", "纬度：${activeAddress.latitude}")
                            Log.d("GetActiveAddresses", "经度：${activeAddress.longitude}")
                            Log.d("GetActiveAddresses", "激活层数：${activeAddress.active_layers}")
                            Log.d("GetActiveAddresses", "最后激活标签：${activeAddress.last_active_lable}")
                            
                            // 创建标记选项
                            val markerOptions = com.amap.api.maps.model.MarkerOptions()
                                .position(com.amap.api.maps.model.LatLng(activeAddress.latitude, activeAddress.longitude))
                                .title(activeAddress.address)
                                .snippet(activeAddress.last_active_lable)
                                .draggable(false)
                                .icon(com.amap.api.maps.model.BitmapDescriptorFactory.defaultMarker())
                            
                            // 添加标记到地图
                            val marker = aMap.addMarker(markerOptions)
                            if (marker != null) {
                                Log.d("GetActiveAddresses", "成功添加标记到地图，marker_id=${marker.id}")
                                Log.d("GetActiveAddresses", "标记位置：${marker.position.latitude}, ${marker.position.longitude}")
                                // 将激活层数存储在marker的自定义属性中
                                marker.setObject(activeAddress.active_layers)
                                Log.d("GetActiveAddresses", "成功设置标记的激活层数")
                                // 保存标记到列表中
                                markerList.add(marker)
                                Log.d("GetActiveAddresses", "成功添加标记到列表，当前列表大小：${markerList.size}")
                                // 显示信息窗口
                                marker.showInfoWindow()
                            } else {
                                Log.e("GetActiveAddresses", "添加标记到地图失败")
                            }
                        }
                        Log.d("GetActiveAddresses", "处理完成，共添加了${markerList.size}个标记")
                        Log.d("GetActiveAddresses", "当前地图上的标记数量：${aMap.mapScreenMarkers.size}")
                        
                        // 打印所有标记的位置
                        Log.d("GetActiveAddresses", "所有标记的位置：")
                        for (marker in markerList) {
                            Log.d("GetActiveAddresses", "标记位置：${marker.position.latitude}, ${marker.position.longitude}")
                        }
                    } else {
                        Log.e("GetActiveAddresses", "获取激活地址失败：success=${response.success}, data=${response.data}")
                    }
                }
            } catch (e: Exception) {
                // 网络请求失败
                withContext(Dispatchers.Main) {
                    Log.e("GetActiveAddresses", "网络请求失败：${e.message}")
                    Log.e("GetActiveAddresses", "异常堆栈：${Log.getStackTraceString(e)}")
                }
            }
        }
    }
    
    // 清除地图上的所有标记（除了当前定位标记）
    private fun clearAllMarkers() {
        for (marker in markerList) {
            marker.remove()
        }
        markerList.clear()
    }
    
    // 检查登录状态
    // 注意：只在需要登录才能访问的功能中调用，不要在定位初始化时调用
    // 这样未登录用户也能获取气泡内的信息
    private fun checkLoginStatus() {
        val token = getJwtToken()
        // 不再强制跳转到登录页面，允许未登录用户使用定位功能
        // 只有在需要登录的功能（如发布内容）中才会跳转到登录页面
        Log.d("LoginStatus", "检查登录状态，token=$token")
    }
    
    // 实现API调用方法
    private fun verifyLocationWithApi(address: String, isInitialization: Boolean = false, callback: (() -> Unit)? = null) {
        Log.d("VerifyLocation", "verifyLocationWithApi被调用，address=$address, isInitialization=$isInitialization")
        
        // 从SharedPreferences获取JWT Token
        val token = getJwtToken()
        Log.d("VerifyLocation", "获取到的Token：$token")
        
        // 即使Token为空，也继续发送网络请求获取气泡内的信息
        // 但如果是发布请求，需要先登录
        if (token.isEmpty() && !isInitialization) {
            Log.d("VerifyLocation", "Token为空且非初始化调用，跳转到登录页面")
            Toast.makeText(this@MainActivity, "请先登录获取Token", Toast.LENGTH_SHORT).show()
            // 跳转到登录页面
            val intent = Intent(this@MainActivity, LoginActivity::class.java)
            startActivity(intent)
            return
        }
        Log.d("VerifyLocation", "继续执行，准备发送网络请求")
        
        // 使用协程进行网络请求
        Log.d("VerifyLocation", "创建协程，准备发送网络请求")
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Log.d("VerifyLocation", "准备调用verifyLocation API，address=$address, token=$token")
                // 调用Django API进行验证
                val response = RetrofitClient.api.verifyLocation(
                    "Bearer $token",
                    VerifyLocationRequest(address)
                )
                
                Log.d("VerifyLocation", "API调用成功，response=$response")
                // 在主线程中更新UI
                withContext(Dispatchers.Main) {
                    Log.d("VerifyLocation", "在主线程中更新UI，response.success=${response.success}, response.active_layers=${response.active_layers}")
                    // 保存当前层数、过期时间、最后激活的lable和操作用户
                    currentActiveLayers = response.active_layers ?: 0
                    currentLayer1ExpireTime = response.layer1_expire_time
                    currentLayer2ExpireTime = response.layer2_expire_time
                    currentLayer3ExpireTime = response.layer3_expire_time
                    currentLastActiveLable = response.last_active_lable
                    currentLastActiveOperator = response.last_active_operator
                    currentLayer1Operator = response.layer1_operator
                    currentLayer2Operator = response.layer2_operator
                    currentLayer3Operator = response.layer3_operator
                    
                    // 打印获取到的过期时间
                    Log.d("RemainingTime", "获取到的过期时间：")
                    Log.d("RemainingTime", "Layer1 Expire Time: ${currentLayer1ExpireTime}")
                    Log.d("RemainingTime", "Layer2 Expire Time: ${currentLayer2ExpireTime}")
                    Log.d("RemainingTime", "Layer3 Expire Time: ${currentLayer3ExpireTime}")
                    
                    // 无论验证结果如何，都更新气泡内容并重新显示信息窗口
                    val lastActiveLable = response.last_active_lable ?: ""
                    Log.d("VerifyLocation", "更新气泡内容，lastActiveLable=$lastActiveLable")
                    currentMarker?.let {
                        Log.d("VerifyLocation", "更新Marker的snippet")
                        it.snippet = lastActiveLable
                        Log.d("VerifyLocation", "重新显示InfoWindow")
                        it.showInfoWindow()
                    }
                    
                    // 如果有回调函数，调用它
                    if (callback != null) {
                        Log.d("VerifyLocation", "调用回调函数")
                        callback.invoke()
                    }
                    
                    if (response.success) {
                        if (response.can_publish) {
                            if (!isInitialization) {
                                // 非初始化调用，允许发布，启动编辑页面
                                Toast.makeText(this@MainActivity, response.reason, Toast.LENGTH_SHORT).show()
                                val intent = Intent(this@MainActivity, EditContentActivity::class.java)
                                // 传递定位信息
                                intent.putExtra(EditContentActivity.EXTRA_ADDRESS, address)
                                intent.putExtra(EditContentActivity.EXTRA_LATITUDE, currentLocation?.latitude ?: 0.0)
                                intent.putExtra(EditContentActivity.EXTRA_LONGITUDE, currentLocation?.longitude ?: 0.0)
                                startActivityForResult(intent, EDIT_CONTENT_REQUEST_CODE)
                            } else {
                                // 初始化调用，只更新气泡内容，不跳转到编辑页面
                                Toast.makeText(this@MainActivity, response.reason, Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            // 不允许发布，显示原因
                            Toast.makeText(this@MainActivity, response.reason, Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        // API调用成功，但验证失败
                        Toast.makeText(this@MainActivity, "验证失败：${response.reason}", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: retrofit2.HttpException) {
                // HTTP错误处理
                withContext(Dispatchers.Main) {
                    if (e.code() == 401) {
                        // 401未授权，直接跳转到登录页面，不提示信息
                        val intent = Intent(this@MainActivity, LoginActivity::class.java)
                        startActivity(intent)
                    } else {
                        // 其他HTTP错误，尝试解析响应体
                        try {
                            val errorResponse = e.response()?.errorBody()?.string()
                            if (errorResponse != null) {
                                val gson = com.google.gson.Gson()
                                val verifyResponse = gson.fromJson(errorResponse, VerifyLocationResponse::class.java)
                                
                                // 检查激活层数
                                val activeLayers = verifyResponse.active_layers ?: 0
                                val lastActiveLable = verifyResponse.last_active_lable ?: ""
                                
                                // 更新保存的激活层数、最后激活的lable、过期时间和操作用户
                    currentActiveLayers = activeLayers
                    currentLastActiveLable = lastActiveLable
                    currentLastActiveOperator = verifyResponse.last_active_operator
                    
                    // 更新过期时间
                    currentLayer1ExpireTime = verifyResponse.layer1_expire_time
                    currentLayer2ExpireTime = verifyResponse.layer2_expire_time
                    currentLayer3ExpireTime = verifyResponse.layer3_expire_time
                    
                    // 更新操作用户
                    currentLayer1Operator = verifyResponse.layer1_operator
                    currentLayer2Operator = verifyResponse.layer2_operator
                    currentLayer3Operator = verifyResponse.layer3_operator
                                
                                if (activeLayers == 3) {
                                    Toast.makeText(this@MainActivity, "该地址暂时不能发布内容", Toast.LENGTH_SHORT).show()
                                } else {
                                    // 显示具体错误信息
                                    Toast.makeText(this@MainActivity, "验证失败：${verifyResponse.reason}", Toast.LENGTH_SHORT).show()
                                }
                                
                                // 更新气泡内容并重新显示信息窗口，确保激活层数是最新的
                                currentMarker?.let {
                                    it.snippet = lastActiveLable
                                    it.showInfoWindow()
                                }
                                
                                // 调用回调函数，显示详细信息面板
                                if (callback != null) {
                                    Log.d("VerifyLocation", "HTTP错误处理中调用回调函数")
                                    callback.invoke()
                                }
                                return@withContext
                            }
                        } catch (parseException: Exception) {
                            // 解析失败，显示默认错误信息
                            Log.e("VerifyLocation", "解析响应体失败", parseException)
                        }
                        // 默认HTTP错误信息
                        Toast.makeText(this@MainActivity, "HTTP错误：${e.code()}", Toast.LENGTH_SHORT).show()
                        Log.e("VerifyLocation", "HTTP错误", e)
                    }
                }
            } catch (e: Exception) {
                // 其他网络请求失败
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "网络请求失败：${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("VerifyLocation", "网络请求失败", e)
                }
            }
        }
    }
    
    override fun onResume() {
        super.onResume()
        mapView.onResume()
        
        // 更新用户信息，确保每次回到应用时都能获取最新的用户信息
        updateUserInfo()
        
        // 检查定位服务是否已经开启
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val isGpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val isNetworkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        
        if (isGpsEnabled || isNetworkEnabled) {
            // 定位服务已开启，确保定位功能和定位按钮可用
            aMap.isMyLocationEnabled = true
            aMap.uiSettings.isMyLocationButtonEnabled = true
            
            // 如果定位客户端未初始化，重新初始化
            if (!::locationClient.isInitialized) {
                initLocation()
            }
        }
    }
    
    override fun onPause() {
        super.onPause()
        mapView.onPause()
    }
    
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mapView.onSaveInstanceState(outState)
    }
    
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == EDIT_CONTENT_REQUEST_CODE) {
            if (resultCode == RESULT_OK) {
                // 获取编辑的内容
                val editedContent = data?.getStringExtra(EditContentActivity.EXTRA_CONTENT)
                if (!editedContent.isNullOrEmpty()) {
                    // 更新当前气泡的内容
                    currentMarker?.let {
                        // 保留原有标题（地址），只更新内容
                        it.snippet = editedContent
                        // 刷新信息窗口
                        it.showInfoWindow()
                        Toast.makeText(this, "内容已更新", Toast.LENGTH_SHORT).show()
                    }
                }
                
                // 发布成功，重新调用verifyLocationWithApi获取最新的激活层数和最后激活的lable
                // isInitialization参数为true，表示只更新气泡内容，不跳转到编辑页面
                if (currentAddress.isNotEmpty()) {
                    verifyLocationWithApi(currentAddress, isInitialization = true)
                }
            }
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        mapView.onDestroy()
        locationClient.onDestroy()
    }
}