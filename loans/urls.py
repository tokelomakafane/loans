from django.contrib.auth import views as auth_views
from django.urls import path

from . import web_views

app_name = 'loans'

urlpatterns = [
    path('accounts/login/', auth_views.LoginView.as_view(template_name='registration/login.html'), name='login'),
    path('accounts/logout/', auth_views.LogoutView.as_view(), name='logout'),
    path('', web_views.home, name='home'),
    path('apply/', web_views.apply_loan, name='apply'),
    path('apply/success/<int:pk>/', web_views.application_success, name='application-success'),
    path('customer/dashboard/', web_views.customer_dashboard, name='customer-dashboard'),
    path('customer/dashboard/upload/<int:pk>/', web_views.customer_document_upload, name='customer-document-upload'),
    path('status/', web_views.application_status, name='status'),
    path('dashboard/', web_views.dashboard, name='dashboard'),
    path('dashboard/applications/', web_views.loan_applications_list, name='admin-applications'),
    # Use a different name from the API view to avoid confusion if needed,
    # but since it's in a different URL space and using web_views, it's fine.
    path('dashboard/clients/', web_views.clients_list, name='admin-clients'),
    path('dashboard/credit-reports/', web_views.credit_reports_list, name='admin-credit-reports'),
    path('dashboard/mpesa-logs/', web_views.mpesa_logs_list, name='admin-mpesa-logs'),
    path('dashboard/uploads/', web_views.uploads_list, name='admin-uploads'),
    path('dashboard/uploads/<int:pk>/view/', web_views.view_upload_content, name='admin-view-upload'),
    path('dashboard/application/<int:pk>/<str:action>/', web_views.application_action, name='application-action'),
    path('dashboard/repayments/create/', web_views.repayment_create, name='repayment-create'),
]