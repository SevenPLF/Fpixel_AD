from django.http import JsonResponse
from rest_framework.decorators import api_view, permission_classes
from rest_framework.permissions import IsAuthenticated, AllowAny
from rest_framework.response import Response
from rest_framework import status
from django.contrib.auth import authenticate
from rest_framework_simplejwt.tokens import RefreshToken
from django.contrib.auth.models import User
from .models import UserProfile, Pixel_addres, UserType
import os
import datetime
from django.utils import timezone
from datetime import timedelta

@api_view(['GET'])
@permission_classes([AllowAny])
def hello_world(request):
    return JsonResponse({"message": "Hello from Fpixel Django API"})

@api_view(['POST'])
@permission_classes([AllowAny])
def register(request):
    """用户注册"""
    try:
        username = request.data.get('username')
        phone = request.data.get('phone')
        password = request.data.get('password')
        
        # 验证必填字段
        if not all([username, phone, password]):
            return Response({
                "success": False,
                "message": "用户名、手机号和密码不能为空"
            }, status=status.HTTP_400_BAD_REQUEST)
        
        # 验证用户名唯一性
        if User.objects.filter(username=username).exists():
            return Response({
                "success": False,
                "message": "用户名已存在"
            }, status=status.HTTP_400_BAD_REQUEST)
        
        # 验证手机号唯一性
        if UserProfile.objects.filter(mobile_number=phone).exists():
            return Response({
                "success": False,
                "message": "手机号已注册"
            }, status=status.HTTP_400_BAD_REQUEST)
        
        # 创建用户
        user = User.objects.create_user(
            username=username,
            password=password
        )
        
        # 创建UserProfile，新用户注册赠送1000积分
        UserProfile.objects.create(
            user=user,
            mobile_number=phone,
            user_points=1000
        )
        
        return Response({
            "success": True,
            "message": "注册成功"
        }, status=status.HTTP_201_CREATED)
        
    except Exception as e:
        return Response({
            "success": False,
            "message": f"注册失败：{str(e)}"
        }, status=status.HTTP_500_INTERNAL_SERVER_ERROR)

@api_view(['POST'])
@permission_classes([AllowAny])
def login(request):
    """用户登录"""
    try:
        # 打印请求数据，调试用
        print(f"登录请求数据: {request.data}")
        print(f"请求方法: {request.method}")
        print(f"请求头: {request.headers}")
        
        # 尝试获取请求参数，支持form-data和json两种格式
        phone = request.data.get('phone')
        password = request.data.get('password')
        
        # 打印获取到的参数
        print(f"获取到的phone: {phone}")
        print(f"获取到的password: {password}")
        
        # 验证必填字段
        if not all([phone, password]):
            print("手机号或密码为空")
            return Response({
                "success": False,
                "message": "手机号和密码不能为空"
            }, status=status.HTTP_400_BAD_REQUEST)
        
        # 通过手机号查找UserProfile
        try:
            user_profile = UserProfile.objects.get(mobile_number=phone)
            print(f"找到UserProfile: {user_profile}")
        except UserProfile.DoesNotExist:
            print(f"手机号 {phone} 未注册")
            return Response({
                "success": False,
                "message": "手机号未注册"
            }, status=status.HTTP_400_BAD_REQUEST)
        
        # 认证用户
        user = authenticate(username=user_profile.user.username, password=password)
        if not user:
            print(f"密码错误，用户名: {user_profile.user.username}")
            return Response({
                "success": False,
                "message": "密码错误"
            }, status=status.HTTP_400_BAD_REQUEST)
        
        # 检查是否为每日首次登录，若是则赠送10积分
        today = datetime.date.today()
        if user_profile.last_login_date != today:
            # 每日首次登录，赠送10积分
            user_profile.user_points += 10
            user_profile.last_login_date = today
            user_profile.save(update_fields=['user_points', 'last_login_date'])
            
            # 记录日志
            print(f"[LOG] 用户 {user.username} 每日首次登录，赠送10积分，当前积分：{user_profile.user_points}")
        
        # 生成JWT令牌
        refresh = RefreshToken.for_user(user)
        
        return Response({
            "success": True,
            "message": "登录成功",
            "data": {
                "user_id": user.id,
                "username": user.username,
                "phone": user_profile.mobile_number,
                "access_token": str(refresh.access_token),
                "refresh_token": str(refresh),
                "token_type": "Bearer",
                "user_points": user_profile.user_points
            }
        }, status=status.HTTP_200_OK)
        
    except Exception as e:
        return Response({
            "success": False,
            "message": f"登录失败：{str(e)}"
        }, status=status.HTTP_500_INTERNAL_SERVER_ERROR)

@api_view(['GET'])
@permission_classes([IsAuthenticated])
def get_user_info(request):
    """获取当前用户信息"""
    try:
        user = request.user
        user_profile = user.user_profile
        
        return Response({
            "success": True,
            "data": {
                "user_id": user.id,
                "username": user.username,
                "phone": user_profile.mobile_number,
                "level": user_profile.user_level,
                "experience": user_profile.user_experience,
                "points": user_profile.user_points,
                "profile_address": user_profile.addres or '',
                "user_type": user_profile.user_type,
                "is_real_name": user_profile.is_realname_authenticated,
                "avatar_url": user_profile.avatar_url,
                "signature": user_profile.signature
            }
        }, status=status.HTTP_200_OK)
        
    except UserProfile.DoesNotExist:
        return Response({
            "success": False,
            "message": "用户资料不存在"
        }, status=status.HTTP_404_NOT_FOUND)
    except Exception as e:
        # 打印详细的错误信息和堆栈跟踪
        import traceback
        print(f"[ERROR] 获取用户信息失败：{str(e)}")
        print(f"[ERROR] 堆栈跟踪：{traceback.format_exc()}")
        return Response({
            "success": False,
            "message": f"获取用户信息失败：{str(e)}"
        }, status=status.HTTP_500_INTERNAL_SERVER_ERROR)

@api_view(['GET'])
def app_info(request):
    """获取C:\File\Fpixel下app的信息"""
    app_path = "C:\File\Fpixel\app"
    
    # 获取app名称和版本信息
    try:
        # 尝试从AndroidManifest.xml或其他配置文件获取信息
        # 这里简化处理，返回基本文件信息
        app_info = {
            "app_name": "Fpixel App",
            "app_path": app_path,
            "last_modified": datetime.datetime.fromtimestamp(
                os.path.getmtime(app_path)
            ).strftime("%Y-%m-%d %H:%M:%S"),
            "status": "active"
        }
        return JsonResponse(app_info)
    except Exception as e:
        return JsonResponse({"error": str(e)}, status=500)

@api_view(['GET'])
def device_status(request):
    """获取设备状态信息"""
    return JsonResponse({
        "device_name": "Android Device",
        "device_id": "unknown",
        "status": "online",
        "battery": 100,
        "last_sync": datetime.datetime.now().strftime("%Y-%m-%d %H:%M:%S")
    })

def udzl(addres_info, insert_flag=False, insert_flag2=False): 
    # 使用用户提供的代码片段获取当前时间
    current_system_time = datetime.datetime.now() 
    update_list = [] 
    value_list = [] 
    lable_list = [] 
    user_list = [] 
    deltime_list = [] 
    index = 0 
    for u, d, z, l, i in zip([addres_info.update_time1, addres_info.update_time2, addres_info.update_time3], 
                             [addres_info.del_time1, addres_info.del_time2, addres_info.del_time3], 
                             [addres_info.z1, addres_info.z2, addres_info.z3], 
                             [addres_info.lable1, addres_info.lable2, addres_info.lable3], 
                             [addres_info.u1, addres_info.u2, addres_info.u3] 
                             ): 

        new_datetime = u + timedelta(seconds=d) 
        if current_system_time > new_datetime: 
            if insert_flag: 
                return index 
            continue 
        elif u not in update_list: 
            update_list.append(u) 
            value_list.append(z) 
            lable_list.append(l) 
            user_list.append(i) 
            deltime_list.append(d) 
        index += 1 
    if insert_flag and insert_flag2: 
        return index 
    if value_list == []: 
        value_list.append(4294967295) 
        update_list.append(0) 
        lable_list.append('') 
        user_list.append('a') 
        deltime_list.append(0) 
    return update_list, value_list, lable_list, user_list, deltime_list

@api_view(['GET'])
@permission_classes([AllowAny]) 
def get_active_addresses(request):
    """
    获取所有激活的地址信息
    1. 查询所有Pixel_addres记录
    2. 检查每层是否处于激活状态
    3. 计算每个地址的激活层数和最后激活的标签
    4. 返回所有激活地址的信息
    """
    from .models import Pixel_addres
    from datetime import datetime, timedelta
    
    try:
        # 查询所有Pixel_addres记录
        all_addresses = Pixel_addres.objects.all()
        
        # 准备返回结果
        active_addresses = []
        
        # 获取当前时间，使用timezone.now()确保与时区相关的时间比较正确
        from django.utils import timezone
        current_system_time = timezone.now()
        
        # 遍历所有地址
        for address in all_addresses:
            # 检查每层是否处于激活状态
            try:
                # 检查第一层是否激活
                layer1_active = False
                if address.u1 and address.z1 != "4294967295":
                    try:
                        # 计算第一层的过期时间
                        layer1_expire_time = address.update_time1 + timedelta(seconds=address.del_time1)
                        layer1_active = layer1_expire_time > current_system_time
                        print(f"[DEBUG] 第一层激活状态：u1={address.u1}, z1={address.z1}, update_time1={address.update_time1}, del_time1={address.del_time1}, expire_time={layer1_expire_time}, current_time={current_system_time}, active={layer1_active}")
                    except Exception as e:
                        print(f"[ERROR] 计算第一层过期时间失败：{str(e)}")
                        layer1_active = False
                
                # 检查第二层是否激活
                layer2_active = False
                if address.u2 and address.z2 != "4294967295":
                    try:
                        # 计算第二层的过期时间
                        layer2_expire_time = address.update_time2 + timedelta(seconds=address.del_time2)
                        layer2_active = layer2_expire_time > current_system_time
                        print(f"[DEBUG] 第二层激活状态：u2={address.u2}, z2={address.z2}, update_time2={address.update_time2}, del_time2={address.del_time2}, expire_time={layer2_expire_time}, current_time={current_system_time}, active={layer2_active}")
                    except Exception as e:
                        print(f"[ERROR] 计算第二层过期时间失败：{str(e)}")
                        layer2_active = False
                
                # 检查第三层是否激活
                layer3_active = False
                if address.u3 and address.z3 != "4294967295":
                    try:
                        # 计算第三层的过期时间
                        layer3_expire_time = address.update_time3 + timedelta(seconds=address.del_time3)
                        layer3_active = layer3_expire_time > current_system_time
                        print(f"[DEBUG] 第三层激活状态：u3={address.u3}, z3={address.z3}, update_time3={address.update_time3}, del_time3={address.del_time3}, expire_time={layer3_expire_time}, current_time={current_system_time}, active={layer3_active}")
                    except Exception as e:
                        print(f"[ERROR] 计算第三层过期时间失败：{str(e)}")
                        layer3_active = False
            except Exception as e:
                print(f"[ERROR] 检查激活状态失败：{str(e)}")
                layer1_active = False
                layer2_active = False
                layer3_active = False
            
            # 计算激活的层数
            active_layers = sum([int(layer1_active), int(layer2_active), int(layer3_active)])
            print(f"[DEBUG] 地址 {address.addres} 的激活层数：{active_layers}")
            
            # 如果没有激活的层，跳过
            if active_layers == 0:
                print(f"[DEBUG] 地址 {address.addres} 没有激活的层，跳过")
                continue
            
            # 获取最后激活一层的标签（取最晚更新的激活层）
            active_layers_info = []
            if layer1_active:
                active_layers_info.append((address.update_time1.replace(tzinfo=None), address.lable1))
            if layer2_active:
                active_layers_info.append((address.update_time2.replace(tzinfo=None), address.lable2))
            if layer3_active:
                active_layers_info.append((address.update_time3.replace(tzinfo=None), address.lable3))
            
            last_active_lable = ""
            if active_layers_info:
                # 按update_time降序排序
                active_layers_info.sort(key=lambda x: x[0], reverse=True)
                # 取最晚更新的标签
                last_active_lable = active_layers_info[0][1]
            
            # 转换坐标（x, y是整数，需要转换为浮点数）
            latitude = address.x / 1000000.0
            longitude = address.y / 1000000.0
            
            # 调试信息
            print(f"[DEBUG] 地址：{address.addres}")
            print(f"[DEBUG] X坐标：{address.x}, Y坐标：{address.y}")
            print(f"[DEBUG] 转换后的纬度：{latitude}, 转换后的经度：{longitude}")
            print(f"[DEBUG] 激活层数：{active_layers}")
            print(f"[DEBUG] 最后激活标签：{last_active_lable}")
            
            # 添加到结果列表
            active_addresses.append({
                "address": address.addres,
                "latitude": latitude,
                "longitude": longitude,
                "active_layers": active_layers,
                "last_active_lable": last_active_lable
            })
        
        return Response({
            "success": True,
            "data": active_addresses
        }, status=status.HTTP_200_OK)
    
    except Exception as e:
        # 打印详细的错误信息和堆栈跟踪
        import traceback
        print(f"[ERROR] 获取激活地址失败：{str(e)}")
        print(f"[ERROR] 堆栈跟踪：{traceback.format_exc()}")
        return Response({
            "success": False,
            "message": f"获取激活地址失败：{str(e)}",
            "error_details": traceback.format_exc()
        }, status=status.HTTP_500_INTERNAL_SERVER_ERROR)

@api_view(['POST'])
@permission_classes([AllowAny]) 
def verify_location(request):
    """
    验证位置是否允许发布内容
    1. 在UserTypeChangeRecord中查询当前地址是否是政府部门，官方媒体对应的地址
    2. 查询当前用户的user_type类型，用户类型是官方媒体、政府部门的话，要查看UserProfile中存储的地址是否和当前的定位地址相同
    3. 根据验证结果返回是否允许发布内容
    """
    from .models import UserTypeChangeRecord, UserProfile, Pixel_addres
    
    try:
        # 获取请求参数
        current_address = request.data.get('current_address')
        user = request.user
        print(current_address)
        if not current_address:
            return Response({
                "success": False,
                "message": "当前地址不能为空"
            }, status=status.HTTP_400_BAD_REQUEST)
        
        # 步骤0：检查地址是否已经发布了3层内容
        existing_address = Pixel_addres.objects.filter(addres=current_address).first()
        if existing_address:
            # 检查三层是否都处于激活状态
            # 调用udzl函数，判断是否有可用层级
            print(f"[DEBUG] 检查地址是否已满3层，现有地址：{existing_address}")
            
            # 获取当前时间（offset-naive，不带时区信息）
            current_system_time = datetime.datetime.now() 
            
            # 检查三层是否都处于激活状态
            # 激活状态的条件：1. 有实际内容 2. 未过期
            # 注意：existing_address.update_time1等是offset-aware（带时区信息），需要转换为offset-naive后再比较
            try:
                layer1_active = bool(existing_address.u1 and existing_address.z1 != "4294967295" and (existing_address.update_time1.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time1)) > current_system_time)
                layer2_active = bool(existing_address.u2 and existing_address.z2 != "4294967295" and (existing_address.update_time2.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time2)) > current_system_time)
                layer3_active = bool(existing_address.u3 and existing_address.z3 != "4294967295" and (existing_address.update_time3.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time3)) > current_system_time)
            except Exception as e:
                print(f"[ERROR] 检查激活状态失败：{str(e)}")
                layer1_active = False
                layer2_active = False
                layer3_active = False
            
            print(f"[DEBUG] 三层激活状态：layer1={layer1_active}, layer2={layer2_active}, layer3={layer3_active}")
            
            # 计算激活的层数
            active_layers = sum([int(layer1_active), int(layer2_active), int(layer3_active)])
            print(f"[DEBUG] 激活的层数：{active_layers}")
            
            if layer1_active and layer2_active and layer3_active:
                # 三层都处于激活状态，不能发布
                # 计算各层的过期时间
                layer1_expire_time = (existing_address.update_time1 + timedelta(seconds=existing_address.del_time1)).strftime("%Y-%m-%d %H:%M:%S")
                layer2_expire_time = (existing_address.update_time2 + timedelta(seconds=existing_address.del_time2)).strftime("%Y-%m-%d %H:%M:%S")
                layer3_expire_time = (existing_address.update_time3 + timedelta(seconds=existing_address.del_time3)).strftime("%Y-%m-%d %H:%M:%S")
                
                # 获取最后激活一层的lable和操作用户（取最晚更新的激活层）
                active_layers_info = []
                if layer1_active:
                    active_layers_info.append((existing_address.update_time1.replace(tzinfo=None), existing_address.lable1, existing_address.u1))
                if layer2_active:
                    active_layers_info.append((existing_address.update_time2.replace(tzinfo=None), existing_address.lable2, existing_address.u2))
                if layer3_active:
                    active_layers_info.append((existing_address.update_time3.replace(tzinfo=None), existing_address.lable3, existing_address.u3))
                
                # 如果有激活层，按update_time排序，取最晚的
                last_active_lable = ""
                last_active_operator = None
                if active_layers_info:
                    # 按update_time降序排序
                    active_layers_info.sort(key=lambda x: x[0], reverse=True)
                    # 取最晚更新的lable和操作用户
                    last_active_lable = active_layers_info[0][1]
                    last_active_operator = active_layers_info[0][2]
                
                # 获取各层的操作用户信息
                layer1_operator = existing_address.u1
                layer2_operator = existing_address.u2
                layer3_operator = existing_address.u3
                
                return Response({
                    "success": False,
                    "message": "当前地址已经发布3层，无法继续发布",
                    "can_publish": False,
                    "reason": "当前地址已经发布3层，无法继续发布",
                    "active_layers": active_layers,
                    "layer1_expire_time": layer1_expire_time,
                    "layer2_expire_time": layer2_expire_time,
                    "layer3_expire_time": layer3_expire_time,
                    "layer1_operator": layer1_operator,
                    "layer2_operator": layer2_operator,
                    "layer3_operator": layer3_operator,
                    "last_active_lable": last_active_lable,
                    "last_active_operator": last_active_operator
                }, status=status.HTTP_400_BAD_REQUEST)
        
        # 步骤1：判断当前地址是否是政府部门或官方媒体地址
        # 查询UserTypeChangeRecord表中是否有对应的官方地址
        try:
            is_official_address = UserTypeChangeRecord.objects.filter(
                address__icontains=current_address,
                user_type__in=['official', 'government']
            ).exists()
        except Exception as e:
            print(f"[ERROR] 查询UserTypeChangeRecord失败：{str(e)}")
            is_official_address = False
        
        # 步骤2：查询当前用户的user_type类型
        user_type = 'normal'
        profile_address = ''
        if user.is_authenticated:
            try:
                user_profile = UserProfile.objects.get(user=user)
                user_type = user_profile.user_type
                profile_address = user_profile.addres or ''
            except UserProfile.DoesNotExist:
                # 处理用户没有UserProfile的情况
                user_type = 'normal'
                profile_address = ''
        
        can_publish = True
        reason = "可以发布内容"
        
        if is_official_address:
            # 步骤3：检查用户类型是否为官方媒体或政府部门
            if user_type in ['official', 'government']:
                # 步骤4：检查UserProfile地址与当前定位地址是否相同
                if profile_address and current_address not in profile_address and profile_address not in current_address:
                    # 地址不相同，不允许发布
                    can_publish = False
                    reason = "当前用户只能在固定位置发布信息"
        
        # 步骤5：不属于政府部门、官方媒体的地址，不用验证用户类型，可以直接输入内容并且发布
        # 已经在前面的逻辑中处理
        
        # 计算当前地址激活的层数
        active_layers = 0
        layer1_expire_time = None
        layer2_expire_time = None
        layer3_expire_time = None
        layer1_lable = None
        layer2_lable = None
        layer3_lable = None
        layer1_operator = None
        layer2_operator = None
        layer3_operator = None
        last_active_lable = ""
        last_active_operator = None
        
        if existing_address:
            # 获取当前时间（offset-naive，不带时区信息）
            current_system_time = datetime.datetime.now() 
            
            # 检查每层是否处于激活状态
            # 注意：existing_address.update_time1等是offset-aware（带时区信息），需要转换为offset-naive后再比较
            try:
                layer1_active = bool(existing_address.u1 and existing_address.z1 != "4294967295" and (existing_address.update_time1.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time1)) > current_system_time)
                layer2_active = bool(existing_address.u2 and existing_address.z2 != "4294967295" and (existing_address.update_time2.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time2)) > current_system_time)
                layer3_active = bool(existing_address.u3 and existing_address.z3 != "4294967295" and (existing_address.update_time3.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time3)) > current_system_time)
            except Exception as e:
                print(f"[ERROR] 计算激活层数失败：{str(e)}")
                layer1_active = False
                layer2_active = False
                layer3_active = False
            
            active_layers = sum([int(layer1_active), int(layer2_active), int(layer3_active)])
            
            # 检查是否达到最大激活层数
            if active_layers == 3:
                can_publish = False
                reason = "当前地址已达到最大发布层数，暂时不能发布内容"
            
            # 获取各层的lable和操作用户信息
            if layer1_active:
                layer1_lable = existing_address.lable1
                layer1_expire_time = (existing_address.update_time1 + timedelta(seconds=existing_address.del_time1)).strftime("%Y-%m-%d %H:%M:%S")
                layer1_operator = existing_address.u1
            if layer2_active:
                layer2_lable = existing_address.lable2
                layer2_expire_time = (existing_address.update_time2 + timedelta(seconds=existing_address.del_time2)).strftime("%Y-%m-%d %H:%M:%S")
                layer2_operator = existing_address.u2
            if layer3_active:
                layer3_lable = existing_address.lable3
                layer3_expire_time = (existing_address.update_time3 + timedelta(seconds=existing_address.del_time3)).strftime("%Y-%m-%d %H:%M:%S")
                layer3_operator = existing_address.u3
            
            # 获取最后激活一层的lable和操作用户（取最晚更新的激活层）
            active_layers_info = []
            if layer1_active:
                active_layers_info.append((existing_address.update_time1.replace(tzinfo=None), existing_address.lable1, existing_address.u1))
            if layer2_active:
                active_layers_info.append((existing_address.update_time2.replace(tzinfo=None), existing_address.lable2, existing_address.u2))
            if layer3_active:
                active_layers_info.append((existing_address.update_time3.replace(tzinfo=None), existing_address.lable3, existing_address.u3))
            
            # 如果有激活层，按update_time排序，取最晚的
            print(active_layers_info)
            if active_layers_info:
                # 按update_time降序排序
                active_layers_info.sort(key=lambda x: x[0], reverse=True)
                # 取最晚更新的lable和操作用户
                last_active_lable = active_layers_info[0][1]
                last_active_operator = active_layers_info[0][2]
        print(last_active_operator)
        print(1111111111111111111111111111111111111)
        return Response({
            "success": True,
            "can_publish": can_publish,
            "reason": reason,
            "active_layers": active_layers,
            "layer1_expire_time": layer1_expire_time,
            "layer2_expire_time": layer2_expire_time,
            "layer3_expire_time": layer3_expire_time,
            "layer1_operator": layer1_operator,
            "layer2_operator": layer2_operator,
            "layer3_operator": layer3_operator,
            "last_active_lable": last_active_lable,
            "last_active_operator": last_active_operator
        }, status=status.HTTP_200_OK)
        
    except UserProfile.DoesNotExist:
        return Response({
            "success": False,
            "message": "用户信息不存在"
        }, status=status.HTTP_404_NOT_FOUND)
    except Exception as e:
        # 打印详细的错误信息和堆栈跟踪
        import traceback
        print(f"[ERROR] 验证失败：{str(e)}")
        print(f"[ERROR] 堆栈跟踪：{traceback.format_exc()}")
        return Response({
            "success": False,
            "message": f"验证失败：{str(e)}",
            "error_details": traceback.format_exc()
        }, status=status.HTTP_500_INTERNAL_SERVER_ERROR)

@api_view(['POST'])
@permission_classes([AllowAny]) 
def publish_content(request):
    """
    发布内容API
    1. 验证当前地址在Pixel_addres表中是否存在
    2. 地址不存在，创建新记录
    3. 地址存在，通过udzl函数判断层级，更新对应信息
    """
    print(f"[DEBUG] 发布内容请求参数：{request.data}")
    try:
        # 获取请求参数
        current_address = request.data.get('current_address')
        content = request.data.get('content')
        latitude = request.data.get('latitude')
        longitude = request.data.get('longitude')
        user = request.user
        
        # 参数验证
        if not all([current_address, content, latitude, longitude]):
            return Response({
                "success": False,
                "message": "缺少必要参数"
            }, status=status.HTTP_400_BAD_REQUEST)
        
        # 积分计算规则：每小时消耗1积分，最低1积分，最高720积分
        def calculate_required_points(expire_time_hours):
            return min(max(expire_time_hours, 1), 720)
        
        # 获取用户类型和积分
        user_type = 'normal'
        user_points = 0
        user_profile = None
        
        if user.is_authenticated:
            try:
                user_profile = UserProfile.objects.get(user=user)
                user_type = user_profile.user_type
                user_points = user_profile.user_points
            except UserProfile.DoesNotExist:
                # 处理用户没有UserProfile的情况
                user_type = 'normal'
        
        # 获取前端传递的expire_time
        expire_time_hours = request.data.get('expire_time', 1)
        
        # 计算所需积分
        required_points = calculate_required_points(expire_time_hours)
        
        # 检查积分是否足够
        if user.is_authenticated and required_points > user_points:
            return Response({
                "success": False,
                "message": f"积分不足，发布该气泡需要{required_points}积分，您当前有{user_points}积分",
                "can_publish": False,
                "reason": f"积分不足，发布该气泡需要{required_points}积分，您当前有{user_points}积分",
                "active_layers": 0
            }, status=status.HTTP_400_BAD_REQUEST)
        
        # 步骤1：验证地址是否存在
        existing_address = Pixel_addres.objects.filter(addres=current_address).first()
        
        if existing_address:
            # 步骤3：地址存在，检查当前激活层数
            print(f"[DEBUG] 检查当前地址激活层数，现有地址：{existing_address}")
            
            # 获取当前时间（offset-naive，不带时区信息）
            current_system_time = datetime.datetime.now()
            
            # 检查每层是否处于激活状态
            # 注意：existing_address.update_time1等是offset-aware（带时区信息），需要转换为offset-naive后再比较
            try:
                layer1_active = bool(existing_address.u1 and existing_address.z1 != "4294967295" and (existing_address.update_time1.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time1)) > current_system_time)
                layer2_active = bool(existing_address.u2 and existing_address.z2 != "4294967295" and (existing_address.update_time2.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time2)) > current_system_time)
                layer3_active = bool(existing_address.u3 and existing_address.z3 != "4294967295" and (existing_address.update_time3.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time3)) > current_system_time)
            except Exception as e:
                print(f"[ERROR] 检查激活状态失败：{str(e)}")
                layer1_active = False
                layer2_active = False
                layer3_active = False
            
            # 计算激活的层数
            active_layers = sum([int(layer1_active), int(layer2_active), int(layer3_active)])
            print(f"[DEBUG] 当前地址激活层数：{active_layers}")
            
            # 获取各层的lable和操作用户信息
            layer1_lable = existing_address.lable1 if layer1_active else None
            layer2_lable = existing_address.lable2 if layer2_active else None
            layer3_lable = existing_address.lable3 if layer3_active else None
            layer1_expire_time = (existing_address.update_time1 + timedelta(seconds=existing_address.del_time1)).strftime("%Y-%m-%d %H:%M:%S") if layer1_active else None
            layer2_expire_time = (existing_address.update_time2 + timedelta(seconds=existing_address.del_time2)).strftime("%Y-%m-%d %H:%M:%S") if layer2_active else None
            layer3_expire_time = (existing_address.update_time3 + timedelta(seconds=existing_address.del_time3)).strftime("%Y-%m-%d %H:%M:%S") if layer3_active else None
            layer1_operator = existing_address.u1 if layer1_active else None
            layer2_operator = existing_address.u2 if layer2_active else None
            layer3_operator = existing_address.u3 if layer3_active else None
            
            # 获取最后激活一层的lable和操作用户（取最晚更新的激活层）
            active_layers_info = []
            if layer1_active:
                active_layers_info.append((existing_address.update_time1.replace(tzinfo=None), existing_address.lable1, existing_address.u1))
            if layer2_active:
                active_layers_info.append((existing_address.update_time2.replace(tzinfo=None), existing_address.lable2, existing_address.u2))
            if layer3_active:
                active_layers_info.append((existing_address.update_time3.replace(tzinfo=None), existing_address.lable3, existing_address.u3))
            
            # 如果有激活层，按update_time排序，取最晚的
            last_active_lable = ""
            last_active_operator = None
            if active_layers_info:
                # 按update_time降序排序
                active_layers_info.sort(key=lambda x: x[0], reverse=True)
                # 取最晚更新的lable和操作用户
                last_active_lable = active_layers_info[0][1]
                last_active_operator = active_layers_info[0][2]
            
            # 如果3层全部激活，返回错误信息，但包含完整的激活层信息
            if active_layers == 3:
                return Response({
                    "success": False,
                    "message": "当前地址已达到最大发布层数，暂时不能发布内容",
                    "active_layers": active_layers,
                    "layer1_expire_time": layer1_expire_time,
                    "layer2_expire_time": layer2_expire_time,
                    "layer3_expire_time": layer3_expire_time,
                    "layer1_operator": layer1_operator,
                    "layer2_operator": layer2_operator,
                    "layer3_operator": layer3_operator,
                    "last_active_lable": last_active_lable,
                    "last_active_operator": last_active_operator
                }, status=status.HTTP_400_BAD_REQUEST)
            
            # 调用udzl函数判断层级
            print(f"[DEBUG] 调用udzl函数，现有地址：{existing_address}")
            index = udzl(existing_address, insert_flag=True, insert_flag2=True)
            
            print(f"[DEBUG] udzl函数返回的索引：{index}")
            
            # 获取前端传递的expire_time，转换为秒
            expire_time_seconds = request.data.get('expire_time', 1) * 3600
            # 根据层级更新对应字段
            update_fields = []
            # 获取用户名，匿名用户使用'guest'
            username = user.username if user.is_authenticated else 'guest'
            
            if index == 0:
                # 更新第一层
                existing_address.u1 = username
                existing_address.z1 = "0000000001"
                existing_address.del_time1 = expire_time_seconds
                existing_address.lable1 = content
                existing_address.update_time1 = datetime.datetime.now()
                update_fields.extend(['u1', 'z1', 'del_time1', 'lable1', 'update_time1'])
            elif index == 1:
                # 更新第二层
                existing_address.u2 = username
                existing_address.z2 = "0000000001"
                existing_address.del_time2 = expire_time_seconds
                existing_address.lable2 = content
                existing_address.update_time2 = datetime.datetime.now()
                update_fields.extend(['u2', 'z2', 'del_time2', 'lable2', 'update_time2'])
            elif index == 2:
                # 更新第三层
                existing_address.u3 = username
                existing_address.z3 = "0000000001"
                existing_address.del_time3 = expire_time_seconds
                existing_address.lable3 = content
                existing_address.update_time3 = datetime.datetime.now()
                update_fields.extend(['u3', 'z3', 'del_time3', 'lable3', 'update_time3'])
            
            # 更新最后更新时间
            existing_address.update_time = datetime.datetime.now()
            update_fields.append('update_time')
            
            # 保存更新
            existing_address.save(update_fields=update_fields)
            
            # 扣除用户积分（如果是认证用户）
            if user.is_authenticated and user_profile:
                user_profile.user_points -= required_points
                user_profile.save()
            
            # 重新获取current_system_time，确保是最新的
            current_system_time = datetime.datetime.now()
            
            # 重新计算激活层数，确保获取到最新的激活层信息
            try:
                layer1_active = existing_address.u1 and existing_address.z1 != "4294967295" and (existing_address.update_time1.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time1)) > current_system_time
                layer2_active = existing_address.u2 and existing_address.z2 != "4294967295" and (existing_address.update_time2.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time2)) > current_system_time
                layer3_active = existing_address.u3 and existing_address.z3 != "4294967295" and (existing_address.update_time3.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time3)) > current_system_time
            except Exception as e:
                print(f"[ERROR] 重新计算激活状态失败：{str(e)}")
                layer1_active = False
                layer2_active = False
                layer3_active = False
            
            # 获取最后激活一层的lable和操作用户（取最晚更新的激活层）
            active_layers_info = []
            if layer1_active:
                active_layers_info.append((existing_address.update_time1.replace(tzinfo=None), existing_address.lable1, existing_address.u1))
            if layer2_active:
                active_layers_info.append((existing_address.update_time2.replace(tzinfo=None), existing_address.lable2, existing_address.u2))
            if layer3_active:
                active_layers_info.append((existing_address.update_time3.replace(tzinfo=None), existing_address.lable3, existing_address.u3))
            
            # 如果有激活层，按update_time排序，取最晚的
            last_active_lable = ""
            last_active_operator = None
            if active_layers_info:
                # 按update_time降序排序
                active_layers_info.sort(key=lambda x: x[0], reverse=True)
                # 取最晚更新的lable和操作用户
                last_active_lable = active_layers_info[0][1]
                last_active_operator = active_layers_info[0][2]
            
            # 计算各层的过期时间和操作用户
            layer1_expire_time = (existing_address.update_time1 + timedelta(seconds=existing_address.del_time1)).strftime("%Y-%m-%d %H:%M:%S") if layer1_active else None
            layer2_expire_time = (existing_address.update_time2 + timedelta(seconds=existing_address.del_time2)).strftime("%Y-%m-%d %H:%M:%S") if layer2_active else None
            layer3_expire_time = (existing_address.update_time3 + timedelta(seconds=existing_address.del_time3)).strftime("%Y-%m-%d %H:%M:%S") if layer3_active else None
            
            layer1_operator = existing_address.u1 if layer1_active else None
            layer2_operator = existing_address.u2 if layer2_active else None
            layer3_operator = existing_address.u3 if layer3_active else None
            
            return Response({
                "success": True,
                "message": "内容发布成功",
                "data": {
                    "address": current_address,
                    "level": index + 1,
                    "pixel_id": existing_address.id,
                    "last_active_lable": last_active_lable
                },
                "active_layers": sum([int(layer1_active), int(layer2_active), int(layer3_active)]),
                "layer1_expire_time": layer1_expire_time,
                "layer2_expire_time": layer2_expire_time,
                "layer3_expire_time": layer3_expire_time,
                "layer1_operator": layer1_operator,
                "layer2_operator": layer2_operator,
                "layer3_operator": layer3_operator,
                "last_active_lable": last_active_lable,
                "last_active_operator": last_active_operator
            }, status=status.HTTP_200_OK)
        else:
            # 步骤2：地址不存在，创建新记录
            # 获取用户名，匿名用户使用'guest'
            username = user.username if user.is_authenticated else 'guest'
            
            # 获取前端传递的expire_time，转换为秒
            expire_time_seconds = request.data.get('expire_time', 1) * 3600
            
            pixel_addres = Pixel_addres.objects.create(
                addres=current_address,
                x=int(float(latitude) * 1000000),  # 转换为整数格式
                y=int(float(longitude) * 1000000), # 转换为整数格式
                z1="0000000001",
                u1=username,
                lable1=content,
                del_time1=expire_time_seconds,
                user_type=user_type
            )
            
            # 扣除用户积分（如果是认证用户）
            if user.is_authenticated and user_profile:
                user_profile.user_points -= required_points
                user_profile.save()
            
            # 地址不存在，创建新记录后，last_active_lable就是刚创建的lable1
            # 计算第一层的过期时间
            layer1_expire_time = (pixel_addres.update_time1 + timedelta(seconds=pixel_addres.del_time1)).strftime("%Y-%m-%d %H:%M:%S")
            
            return Response({
                "success": True,
                "message": "内容发布成功",
                "data": {
                    "address": current_address,
                    "level": 1,
                    "pixel_id": pixel_addres.id,
                    "last_active_lable": content
                },
                "active_layers": 1,
                "layer1_expire_time": layer1_expire_time,
                "layer2_expire_time": None,
                "layer3_expire_time": None,
                "layer1_operator": username,
                "layer2_operator": None,
                "layer3_operator": None,
                "last_active_lable": content,
                "last_active_operator": username
            }, status=status.HTTP_201_CREATED)
            
    except UserProfile.DoesNotExist:
        return Response({
            "success": False,
            "message": "用户信息不存在"
        }, status=status.HTTP_404_NOT_FOUND)
    except Exception as e:
        return Response({
            "success": False,
            "message": f"发布失败：{str(e)}"
        }, status=status.HTTP_500_INTERNAL_SERVER_ERROR)


@api_view(['POST'])
@permission_classes([IsAuthenticated])
def extend_time(request):
    """
    为当前激活层加时API
    1. 验证当前地址在Pixel_addres表中是否存在
    2. 检查当前激活层是否为请求的层级
    3. 检查当前激活层是否已失效
    4. 为当前激活层增加1小时（3600秒）
    5. 扣除操作用户1积分
    """
    print(f"[DEBUG] 加时请求参数：{request.data}")
    try:
        # 获取请求参数
        address = request.data.get('address')
        layer_index = request.data.get('layer_index')
        current_time = request.data.get('current_time')
        user = request.user
        
        # 参数验证
        if not all([address, layer_index, current_time]):
            return Response({
                "success": False,
                "message": "缺少必要参数"
            }, status=status.HTTP_400_BAD_REQUEST)
        
        # 步骤1：验证地址是否存在
        existing_address = Pixel_addres.objects.filter(addres=address).first()
        if not existing_address:
            return Response({
                "success": False,
                "message": "地址不存在"
            }, status=status.HTTP_404_NOT_FOUND)
        
        # 步骤2：获取当前时间（offset-naive，不带时区信息）
        current_system_time = datetime.datetime.now()
        
        # 步骤3：检查每层是否处于激活状态
        # 注意：existing_address.update_time1等是offset-aware（带时区信息），需要转换为offset-naive后再比较
        try:
            layer1_active = bool(existing_address.u1 and existing_address.z1 != "4294967295" and (existing_address.update_time1.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time1)) > current_system_time)
            layer2_active = bool(existing_address.u2 and existing_address.z2 != "4294967295" and (existing_address.update_time2.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time2)) > current_system_time)
            layer3_active = bool(existing_address.u3 and existing_address.z3 != "4294967295" and (existing_address.update_time3.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time3)) > current_system_time)
        except Exception as e:
            print(f"[ERROR] 检查激活状态失败：{str(e)}")
            layer1_active = False
            layer2_active = False
            layer3_active = False
        
        # 计算激活的层数
        active_layers = sum([int(layer1_active), int(layer2_active), int(layer3_active)])
        
        # 步骤4：判断当前激活的是哪一层
        current_active_layer = None
        if layer3_active:
            current_active_layer = 3
        elif layer2_active:
            current_active_layer = 2
        elif layer1_active:
            current_active_layer = 1
        
        print(f"[DEBUG] 当前激活层：{current_active_layer}")
        print(f"[DEBUG] 请求加时层：{layer_index}")
        
        # 步骤5：检查请求的层级是否为当前激活层
        if current_active_layer != layer_index:
            return Response({
                "success": False,
                "message": "请求的层级不是当前激活层，无法加时"
            }, status=status.HTTP_400_BAD_REQUEST)
        
        # 步骤6：检查用户积分是否足够
        user_profile = UserProfile.objects.filter(user=user).first()
        if not user_profile:
            return Response({
                "success": False,
                "message": "用户信息不存在"
            }, status=status.HTTP_404_NOT_FOUND)
        
        if user_profile.user_points < 1:
            return Response({
                "success": False,
                "message": "积分不足，加时需要1积分"
            }, status=status.HTTP_400_BAD_REQUEST)
        
        # 步骤7：为当前激活层增加1小时（3600秒）
        update_fields = []
        
        if layer_index == 1:
            existing_address.del_time1 += 3600
            update_fields.append('del_time1')
        elif layer_index == 2:
            existing_address.del_time2 += 3600
            update_fields.append('del_time2')
        elif layer_index == 3:
            existing_address.del_time3 += 3600
            update_fields.append('del_time3')
        
        # 更新最后更新时间
        existing_address.update_time = datetime.datetime.now()
        update_fields.append('update_time')
        
        # 保存更新
        existing_address.save(update_fields=update_fields)
        
        # 步骤8：扣除用户1积分
        user_profile.user_points -= 1
        user_profile.save()
        
        # 步骤9：重新计算激活层信息，确保获取到最新的激活层信息
        layer1_active = bool(existing_address.u1 and existing_address.z1 != "4294967295" and (existing_address.update_time1.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time1)) > current_system_time)
        layer2_active = bool(existing_address.u2 and existing_address.z2 != "4294967295" and (existing_address.update_time2.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time2)) > current_system_time)
        layer3_active = bool(existing_address.u3 and existing_address.z3 != "4294967295" and (existing_address.update_time3.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time3)) > current_system_time)
        
        # 计算各层的过期时间
        layer1_expire_time = (existing_address.update_time1.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time1)).strftime("%Y-%m-%d %H:%M:%S") if layer1_active else None
        layer2_expire_time = (existing_address.update_time2.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time2)).strftime("%Y-%m-%d %H:%M:%S") if layer2_active else None
        layer3_expire_time = (existing_address.update_time3.replace(tzinfo=None) + timedelta(seconds=existing_address.del_time3)).strftime("%Y-%m-%d %H:%M:%S") if layer3_active else None
        
        # 获取各层的操作用户
        layer1_operator = existing_address.u1 if layer1_active else None
        layer2_operator = existing_address.u2 if layer2_active else None
        layer3_operator = existing_address.u3 if layer3_active else None
        
        # 获取最后激活一层的lable和操作用户（取最晚更新的激活层）
        active_layers_info = []
        if layer1_active:
            active_layers_info.append((existing_address.update_time1.replace(tzinfo=None), existing_address.lable1, existing_address.u1))
        if layer2_active:
            active_layers_info.append((existing_address.update_time2.replace(tzinfo=None), existing_address.lable2, existing_address.u2))
        if layer3_active:
            active_layers_info.append((existing_address.update_time3.replace(tzinfo=None), existing_address.lable3, existing_address.u3))
        
        # 如果有激活层，按update_time排序，取最晚的
        last_active_lable = ""
        last_active_operator = None
        if active_layers_info:
            # 按update_time降序排序
            active_layers_info.sort(key=lambda x: x[0], reverse=True)
            # 取最晚更新的lable和操作用户
            last_active_lable = active_layers_info[0][1]
            last_active_operator = active_layers_info[0][2]
        
        # 步骤10：返回响应
        return Response({
            "success": True,
            "message": "加时成功",
            "data": {
                "address": address,
                "layer_index": layer_index,
                "new_expire_time": layer1_expire_time if layer_index == 1 else layer2_expire_time if layer_index == 2 else layer3_expire_time
            },
            "active_layers": sum([int(layer1_active), int(layer2_active), int(layer3_active)]),
            "layer1_expire_time": layer1_expire_time,
            "layer2_expire_time": layer2_expire_time,
            "layer3_expire_time": layer3_expire_time,
            "layer1_operator": layer1_operator,
            "layer2_operator": layer2_operator,
            "layer3_operator": layer3_operator,
            "last_active_lable": last_active_lable,
            "last_active_operator": last_active_operator
        }, status=status.HTTP_200_OK)
        
    except UserProfile.DoesNotExist:
        return Response({
            "success": False,
            "message": "用户信息不存在"
        }, status=status.HTTP_404_NOT_FOUND)
    except Exception as e:
        print(f"[ERROR] 加时失败：{str(e)}")
        return Response({
            "success": False,
            "message": f"加时失败：{str(e)}"
        }, status=status.HTTP_500_INTERNAL_SERVER_ERROR)

