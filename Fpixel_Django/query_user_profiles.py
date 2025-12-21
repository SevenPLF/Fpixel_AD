#!/usr/bin/env python3
"""
查询UserProfile表中的所有信息并展示
"""

import os
import sys

# 添加Django项目根目录到Python路径
sys.path.append(os.path.dirname(os.path.abspath(__file__)))

# 设置Django环境变量
os.environ.setdefault('DJANGO_SETTINGS_MODULE', 'Fpixel.settings')

# 导入Django设置
import django
django.setup()

# 导入模型
from Fpixel_app.models import UserProfile

# 查询所有UserProfile记录
profiles = UserProfile.objects.all()

# 打印结果
print('=' * 80)
print('UserProfile表中的信息')
print('=' * 80)

if profiles:
    for profile in profiles:
        print(f"ID: {profile.id}")
        print(f"用户名: {profile.user.username}")
        print(f"用户类型: {profile.user_type}")
        print(f"等级: {profile.user_level}")
        print(f"经验值: {profile.user_experience}")
        print(f"积分: {profile.user_points}")
        print(f"手机号: {profile.mobile_number}")
        print(f"头像: {profile.avatar_url}")
        print(f"签名: {profile.signature}")
        print(f"是否认证: {profile.is_realname_authenticated}")
        print('-' * 80)
else:
    print('UserProfile表中暂无数据')

print('=' * 80)
