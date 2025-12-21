from django.db import models
from django.contrib.auth.models import User

# 用户类型枚举，供多个模型使用
class UserType(models.TextChoices):
    NORMAL_USER = 'normal', '普通用户'
    MERCHANT = 'merchant', '商家'
    MEDIA = 'media', '自媒体'
    OFFICIAL_MEDIA = 'official', '官方媒体'
    GOVERNMENT = 'government', '政府部门'
    OFFICIAL_MEDIA_OVERSEAS = 'official_overseas', '官方媒体_驻外'

# 信号处理：当用户类型从普通用户修改为其他类型时，创建变更记录
from django.db.models.signals import pre_save
from django.dispatch import receiver

@receiver(pre_save, sender='Fpixel_app.UserProfile')
def create_user_type_change_record(sender, instance, **kwargs):
    """
    当UserProfile的user_type从普通用户修改为其他类型时，创建变更记录
    """
    try:
        # 获取原始记录
        original = sender.objects.get(pk=instance.pk)
        # 检查是否从普通用户修改为其他类型
        if original.user_type == UserType.NORMAL_USER and instance.user_type != UserType.NORMAL_USER:
            # 创建变更记录
            UserTypeChangeRecord.objects.create(
                user_profile=instance,
                user_type=instance.user_type,
                address=instance.addres
            )
    except sender.DoesNotExist:
        # 新创建的记录，且用户类型不是普通用户
        if instance.user_type != UserType.NORMAL_USER:
            # 创建变更记录
            UserTypeChangeRecord.objects.create(
                user_profile=instance,
                user_type=instance.user_type,
                address=instance.addres
            )

class Pixel_addres(models.Model):
    addres = models.CharField(max_length=255, null=False, default='', verbose_name='地址')
    x = models.IntegerField(null=False, verbose_name='X坐标')
    y = models.IntegerField(null=False, verbose_name='Y坐标')
    z1 = models.CharField(max_length=22, default='4294967295', verbose_name='Z1值')
    z2 = models.CharField(max_length=22, default='4294967295', verbose_name='Z2值')
    z3 = models.CharField(max_length=22, default='4294967295', verbose_name='Z3值')
    u1 = models.CharField(max_length=25, verbose_name='U1值')
    u2 = models.CharField(max_length=25, verbose_name='U2值')
    u3 = models.CharField(max_length=25, verbose_name='U3值')
    lable1 = models.CharField(max_length=255, default='', verbose_name='标签1')
    lable2 = models.CharField(max_length=255, default='', verbose_name='标签2')
    lable3 = models.CharField(max_length=255, default='', verbose_name='标签3')
    update_time1 = models.DateTimeField(auto_now_add=True, verbose_name='更新时间1')
    update_time2 = models.DateTimeField(auto_now_add=True, verbose_name='更新时间2')
    update_time3 = models.DateTimeField(auto_now_add=True, verbose_name='更新时间3')
    del_time1 = models.BigIntegerField(default=300, verbose_name='删除时间1')
    del_time2 = models.BigIntegerField(default=300, verbose_name='删除时间2')
    del_time3 = models.BigIntegerField(default=300, verbose_name='删除时间3')
    update_time = models.DateTimeField(auto_now=True, verbose_name='最后更新时间')
    user_type = models.CharField(max_length=20, choices=UserType.choices, default=UserType.NORMAL_USER, verbose_name='用户类型')

class lable(models.Model):
    user_id = models.ForeignKey(User, on_delete=models.CASCADE, related_name='lable_user')
    pixel_id = models.IntegerField(null=False)
    index_abc = models.CharField(max_length=22)
    z = models.CharField(max_length=22, default='4294967295')
    lable_text = models.CharField(max_length=255)
    update_time = models.DateTimeField(auto_now=True)
    del_time = models.IntegerField()
    lable_url = models.CharField(max_length=255)
    add_user_id = models.ForeignKey(User, on_delete=models.CASCADE, null=True, blank=True, related_name='lable_add_user')

class UserProfile(models.Model):
    user = models.OneToOneField(User, on_delete=models.CASCADE, related_name='user_profile', verbose_name='关联用户')
    user_type = models.CharField(max_length=20, choices=UserType.choices, default=UserType.NORMAL_USER, verbose_name='用户类型')
    user_level = models.IntegerField(default=1, verbose_name='用户等级')
    user_experience = models.IntegerField(default=0, verbose_name='用户经验值')
    user_points = models.IntegerField(default=0, verbose_name='用户积分')
    is_realname_authenticated = models.BooleanField(default=False, verbose_name='是否实名认证')
    id_number = models.CharField(max_length=20, blank=True, null=True, verbose_name='身份证号码')
    mobile_number = models.CharField(max_length=15, unique=True, null=False, blank=False, verbose_name='手机号码')
    avatar_url = models.URLField(blank=True, null=True, verbose_name='头像URL')
    signature = models.TextField(blank=True, verbose_name='个性签名')
    addres = models.CharField(max_length=255, blank=True, null=True, verbose_name='地址')
    last_login_date = models.DateField(blank=True, null=True, verbose_name='最后登录日期')

    def clean(self):
        """
        条件验证：当用户类型是官方媒体或政府部门时，地址字段必填
        """
        super().clean()
        
        # 需要地址必填的用户类型
        required_address_types = [
            UserType.OFFICIAL_MEDIA,
            UserType.GOVERNMENT
        ]
        
        # 如果用户类型在必填列表中，但地址为空，则抛出验证错误
        if self.user_type in required_address_types and not self.addres:
            from django.core.exceptions import ValidationError
            raise ValidationError({'addres': '官方媒体和政府部门类型的用户必须填写地址'})

    def __str__(self):
        return self.user.username
    
    class Meta:
        verbose_name = '用户资料'
        verbose_name_plural = '用户资料'


class lable(models.Model):
    user_id = models.ForeignKey(User, on_delete=models.CASCADE, related_name='lable_user', verbose_name='关联用户')
    pixel_id = models.IntegerField(null=False, verbose_name='像素ID')
    index_abc = models.CharField(max_length=22, verbose_name='索引ABC')
    z = models.CharField(max_length=22, default='4294967295', verbose_name='Z值')
    lable_text = models.CharField(max_length=255, verbose_name='标签文本')
    update_time = models.DateTimeField(auto_now=True, verbose_name='更新时间')
    del_time = models.IntegerField(verbose_name='删除时间')
    lable_url = models.CharField(max_length=255, verbose_name='标签URL')
    add_user_id = models.ForeignKey(User, on_delete=models.CASCADE, null=True, blank=True, related_name='lable_add_user', verbose_name='添加用户ID')
    
    def __str__(self):
        return f"Label for pixel {self.pixel_id}"
    
    class Meta:
        verbose_name = '标签'
        verbose_name_plural = '标签'


class UserTypeChangeRecord(models.Model):
    """
    用户类型变更记录
    用于记录当用户类型从普通用户修改为其他类型时的信息
    """
    # 关联用户
    user_profile = models.ForeignKey(UserProfile, on_delete=models.CASCADE, related_name='type_change_records', verbose_name='关联用户资料')
    # 用户类型
    user_type = models.CharField(max_length=20, choices=UserType.choices, verbose_name='用户类型')
    # 地址信息
    address = models.CharField(max_length=255, blank=True, null=True, verbose_name='地址')
    # 创建时间（记录创建的时间）
    create_time = models.DateTimeField(auto_now_add=True, verbose_name='创建时间')
    # 修改时间（记录被修改的时间）
    update_time = models.DateTimeField(auto_now=True, verbose_name='修改时间')
    
    def __str__(self):
        return f"{self.user_profile.user.username} - {self.get_user_type_display()} ({self.create_time.strftime('%Y-%m-%d %H:%M:%S')})"
    
    class Meta:
        verbose_name = '用户类型变更记录'
        verbose_name_plural = '用户类型变更记录'
        # 按创建时间倒序排列
        ordering = ['-create_time']
