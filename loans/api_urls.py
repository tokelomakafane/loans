from django.urls import include, path
from rest_framework.routers import DefaultRouter

from .views import ClientViewSet, LoanApplicationViewSet, RepaymentViewSet
from .views import DeviceUploadViewSet, MpesaCallbackView, AuthViewSet


router = DefaultRouter()
router.register(r'clients', ClientViewSet)
router.register(r'loan-applications', LoanApplicationViewSet)
router.register(r'repayments', RepaymentViewSet)
router.register(r'device-uploads', DeviceUploadViewSet)
router.register(r'mpesa-callback', MpesaCallbackView, basename='mpesa-callback')
router.register(r'auth', AuthViewSet, basename='auth')

urlpatterns = [
    path('', include(router.urls)),
]