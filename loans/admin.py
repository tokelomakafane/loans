from django.contrib import admin
from django.utils.html import format_html
from django.urls import path
from django.shortcuts import redirect
from django.contrib import messages
from .models import Client, LoanApplication, Repayment, MpesaTransaction, DeviceUpload, OTPVerification, CreditReport

@admin.register(CreditReport)
class CreditReportAdmin(admin.ModelAdmin):
    list_display = ('client', 'score', 'suggested_limit', 'created_at')
    list_filter = ('created_at', 'score')
    readonly_fields = ('client', 'score', 'suggested_limit', 'analysis_summary', 'created_at')

@admin.register(Client)
class ClientAdmin(admin.ModelAdmin):
    list_display = ('first_name', 'last_name', 'phone_number', 'national_id', 'credit_limit', 'id_images_preview')
    search_fields = ('phone_number', 'national_id', 'first_name', 'last_name')

    def id_images_preview(self, obj):
        if obj.id_front_image:
            return format_html('<img src="{}" style="width: 50px; height: auto; margin-right: 5px;" />', obj.id_front_image.url)
        return "No ID uploaded"
    id_images_preview.short_description = 'ID Preview'

@admin.register(LoanApplication)
class LoanApplicationAdmin(admin.ModelAdmin):
    list_display = ('client', 'amount_requested', 'status', 'applied_at', 'approve_button')
    list_filter = ('status', 'applied_at')
    actions = ['approve_selected_loans']

    def approve_button(self, obj):
        if obj.status == LoanApplication.Status.PENDING:
            return format_html(
                '<a class="button" href="{}">Approve & Disburse</a>',
                f'/admin/loans/loanapplication/{obj.pk}/approve-loan/'
            )
        return obj.get_status_display()
    approve_button.short_description = 'Action'

    def get_urls(self):
        urls = super().get_urls()
        custom_urls = [
            path('<int:loan_id>/approve-loan/', self.admin_site.admin_view(self.approve_loan), name='approve-loan'),
        ]
        return custom_urls + urls

    def approve_loan(self, request, loan_id):
        # We can call the viewset logic or re-implement here
        from .views import LoanApplicationViewSet
        from rest_framework.request import Request

        loan = self.get_object(request, loan_id)
        # Manually trigger the approve action from our ViewSet
        viewset = LoanApplicationViewSet()
        viewset.kwargs = {'pk': loan_id}
        viewset.action = 'approve'

        # Simple internal redirect logic for the admin
        try:
            # We call the logic directly instead of a full request cycle for simplicity in admin
            from .mpesa import MpesaClient
            mpesa = MpesaClient()
            loan.status = LoanApplication.Status.APPROVED
            loan.approved_amount = loan.amount_requested
            loan.save()

            response = mpesa.b2c_disbursement(
                phone_number=loan.client.phone_number,
                amount=loan.approved_amount,
                callback_url="https://your-domain.com/api/disbursement-callback/",
                occasion=f"Disbursement-{loan.id}"
            )

            if response and response.get('ResponseCode') == '0':
                loan.status = LoanApplication.Status.DISBURSED
                loan.save()
                self.message_user(request, f"Loan {loan_id} disbursed successfully via M-Pesa.")
            else:
                self.message_user(request, f"Error disbursing loan {loan_id}: {response}", level=messages.ERROR)
        except Exception as e:
            self.message_user(request, f"System error: {str(e)}", level=messages.ERROR)

        return redirect('/admin/loans/loanapplication/')

admin.site.register(Repayment)
admin.site.register(MpesaTransaction)
admin.site.register(DeviceUpload)
admin.site.register(OTPVerification)
