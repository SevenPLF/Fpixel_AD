from django.urls import path
from . import views

urlpatterns = [
    path('hello/', views.hello_world, name='hello_world'),
    path('device-status/', views.device_status, name='device_status'),
    path('app-info/', views.app_info, name='app_info'),
    path('register/', views.register, name='register'),
    path('login/', views.login, name='login'),
    path('user-info/', views.get_user_info, name='user_info'),
    path('location-verify/', views.verify_location, name='verify_location'),
    path('publish-content/', views.publish_content, name='publish_content'),
    path('get-active-addresses/', views.get_active_addresses, name='get_active_addresses'),
    path('extend-time/', views.extend_time, name='extend_time'),
]