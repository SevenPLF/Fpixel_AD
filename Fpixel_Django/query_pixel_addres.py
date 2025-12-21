#!/usr/bin/env python3
"""
查询Pixel_addres表的数据并输出结果
"""

import os
import sys

# 添加项目路径到Python路径
project_path = os.path.dirname(os.path.abspath(__file__))
sys.path.append(project_path)

# 配置Django环境
os.environ.setdefault("DJANGO_SETTINGS_MODULE", "Fpixel.settings")

import django
django.setup()

# 导入模型和时区模块
from Fpixel_app.models import Pixel_addres
from django.utils import timezone
from django.conf import settings

# 查询所有数据
pixel_addresses = Pixel_addres.objects.all()

# 输出结果
print(f"当前项目时区：{settings.TIME_ZONE}")
print("Pixel_addres表数据：")
print("=" * 120)
print(f"{'ID':<5} {'地址':<50} {'X坐标':<10} {'Y坐标':<10} {'用户类型':<15} {'Z1':<15} {'U1':<10} {'标签1':<30} {'更新时间(北京时间)':<25} {'原始更新时间(UTC)':<25}")
print("-" * 120)

for pixel in pixel_addresses:
    # 将update_time转换为北京时间
    beijing_time = pixel.update_time.astimezone(timezone.get_current_timezone())
    print(f"{pixel.id:<5} {pixel.addres:<50} {pixel.x:<10} {pixel.y:<10} {pixel.user_type:<15} {pixel.z1:<15} {pixel.u1:<10} {pixel.lable1:<30} {beijing_time.strftime('%Y-%m-%d %H:%M:%S'):<25} {pixel.update_time.strftime('%Y-%m-%d %H:%M:%S'):<25}")
    
    # 输出第二层信息
    if pixel.u2 or pixel.z2 != "4294967295":
        beijing_time2 = pixel.update_time2.astimezone(timezone.get_current_timezone())
        print(f"{'':<5} {'':<50} {'':<10} {'':<10} {'':<15} {pixel.z2:<15} {pixel.u2:<10} {pixel.lable2:<30} {beijing_time2.strftime('%Y-%m-%d %H:%M:%S'):<25} {pixel.update_time2.strftime('%Y-%m-%d %H:%M:%S'):<25}")
    
    # 输出第三层信息
    if pixel.u3 or pixel.z3 != "4294967295":
        beijing_time3 = pixel.update_time3.astimezone(timezone.get_current_timezone())
        print(f"{'':<5} {'':<50} {'':<10} {'':<10} {'':<15} {pixel.z3:<15} {pixel.u3:<10} {pixel.lable3:<30} {beijing_time3.strftime('%Y-%m-%d %H:%M:%S'):<25} {pixel.update_time3.strftime('%Y-%m-%d %H:%M:%S'):<25}")
    
    print("-" * 120)

print(f"\n总共有 {pixel_addresses.count()} 条记录")
