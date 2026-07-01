from django.contrib import messages
from django.contrib.auth.decorators import user_passes_test
from django.db.models import Count, DecimalField, Sum, Value
from django.db.models.functions import Coalesce
from django.http import HttpResponseNotAllowed
from django.shortcuts import get_object_or_404, redirect, render
from django.urls import reverse_lazy
from django.utils import timezone
from django.views.decorators.http import require_POST
from decimal import Decimal
from urllib.parse import urlencode

from .forms import ApplicationLookupForm, CustomerDocumentUploadForm, LoanApplicationWebForm, RepaymentEntryForm, StaffDecisionForm
from .models import Client, LoanApplication, Repayment


def home(request):
    stats = {
        'clients': Client.objects.count(),
        'applications': LoanApplication.objects.count(),
        'approved': LoanApplication.objects.filter(status=LoanApplication.Status.APPROVED).count(),
        'disbursed_total': LoanApplication.objects.filter(
            status=LoanApplication.Status.DISBURSED
        ).aggregate(total=Sum('approved_amount'))['total'] or 0,
    }
    recent_applications = LoanApplication.objects.select_related('client')[:5]
    return render(request, 'loans/home.html', {'stats': stats, 'recent_applications': recent_applications})


def apply_loan(request):
    if request.method == 'POST':
        form = LoanApplicationWebForm(request.POST)
        if form.is_valid():
            client, _ = Client.objects.update_or_create(
                national_id=form.cleaned_data['national_id'],
                defaults={
                    'first_name': form.cleaned_data['first_name'],
                    'last_name': form.cleaned_data['last_name'],
                    'email': form.cleaned_data['email'],
                    'phone_number': form.cleaned_data['phone_number'],
                    'address': form.cleaned_data['address'],
                },
            )

            application = form.save(commit=False)
            application.client = client
            application.save()
            return redirect('loans:application-success', pk=application.pk)
    else:
        form = LoanApplicationWebForm()

    return render(request, 'loans/apply.html', {'form': form})


def application_success(request, pk):
    application = get_object_or_404(LoanApplication.objects.select_related('client'), pk=pk)
    return render(request, 'loans/application_success.html', {'application': application})


def application_status(request):
    form = ApplicationLookupForm(request.GET or None)
    applications = []

    if form.is_valid():
        applications = LoanApplication.objects.select_related('client').filter(
            client__email=form.cleaned_data['email'],
            client__national_id=form.cleaned_data['national_id'],
        )

    return render(request, 'loans/application_status.html', {'form': form, 'applications': applications})


def customer_dashboard(request):
    form = ApplicationLookupForm(request.GET or None)
    client = None
    applications = []
    repayments = []
    upload_form = CustomerDocumentUploadForm()
    summary = {
        'applications': 0,
        'pending': 0,
        'approved': 0,
        'more_info': 0,
        'disbursed': 0,
        'requested_total': 0,
        'repaid_total': 0,
    }

    if form.is_valid():
        client = Client.objects.filter(
            email=form.cleaned_data['email'],
            national_id=form.cleaned_data['national_id'],
        ).first()

        if client:
            applications = list(
                LoanApplication.objects.select_related('client').annotate(
                    repaid_total=Coalesce(
                        Sum('repayments__amount_paid'),
                        Value(0, output_field=DecimalField(max_digits=12, decimal_places=2)),
                        output_field=DecimalField(max_digits=12, decimal_places=2),
                    ),
                ).filter(client=client).order_by('-applied_at')
            )
            repayments = Repayment.objects.select_related('loan_application').filter(
                loan_application__client=client
            ).order_by('-paid_on', '-created_at')
            upload_form = CustomerDocumentUploadForm(initial={'email': client.email, 'national_id': client.national_id})
            summary = {
                'applications': len(applications),
                'pending': sum(1 for application in applications if application.status == LoanApplication.Status.PENDING),
                'approved': sum(1 for application in applications if application.status == LoanApplication.Status.APPROVED),
                'more_info': sum(1 for application in applications if application.status == LoanApplication.Status.MORE_INFO),
                'disbursed': sum(1 for application in applications if application.status == LoanApplication.Status.DISBURSED),
                'requested_total': sum((application.amount_requested for application in applications), start=Decimal('0.00')),
                'repaid_total': sum((repayment.amount_paid for repayment in repayments), start=Decimal('0.00')),
            }

    return render(
        request,
        'loans/customer_dashboard.html',
        {
            'form': form,
            'client': client,
            'applications': applications,
            'repayments': repayments,
            'summary': summary,
            'upload_form': upload_form,
        },
    )


@require_POST
def customer_document_upload(request, pk):
    application = get_object_or_404(LoanApplication.objects.select_related('client'), pk=pk)
    form = CustomerDocumentUploadForm(request.POST, request.FILES)

    if form.is_valid():
        if (
            form.cleaned_data['email'] == application.client.email
            and form.cleaned_data['national_id'] == application.client.national_id
        ):
            application.customer_response = form.cleaned_data.get('customer_response', '') or ''
            if form.cleaned_data.get('supporting_document'):
                application.customer_document = form.cleaned_data['supporting_document']
            application.customer_response_at = timezone.now()
            application.status = LoanApplication.Status.PENDING
            application.save(
                update_fields=['customer_response', 'customer_document', 'customer_response_at', 'status', 'updated_at']
            )
            messages.success(request, f'Your response for application #{application.pk} has been submitted.')
        else:
            messages.error(request, 'The details provided do not match this application.')
    else:
        for field_errors in form.errors.values():
            for error in field_errors:
                messages.error(request, error)

    query_string = urlencode({'email': application.client.email, 'national_id': application.client.national_id})
    return redirect(f"{reverse_lazy('loans:customer-dashboard')}?{query_string}")


def staff_required(view_func):
    return user_passes_test(
        lambda user: user.is_authenticated and user.is_staff,
        login_url=reverse_lazy('loans:login'),
    )(view_func)


@staff_required
def dashboard(request):
    applications = LoanApplication.objects.select_related('client').annotate(
        repaid_total=Coalesce(
            Sum('repayments__amount_paid'),
            Value(0, output_field=DecimalField(max_digits=12, decimal_places=2)),
            output_field=DecimalField(max_digits=12, decimal_places=2),
        ),
    ).order_by('-applied_at')[:20]
    clients = Client.objects.annotate(application_count=Count('loan_applications')).order_by('-created_at')[:20]
    repayments = Repayment.objects.select_related('loan_application', 'loan_application__client').order_by('-paid_on')[:10]

    # Latest changes: Pending KYC (missing images) and Recent Credit Reports
    from .models import CreditReport, MpesaTransaction, DeviceUpload
    pending_kyc = Client.objects.filter(id_front_image__isnull=True) | Client.objects.filter(id_back_image__isnull=True)
    recent_reports = CreditReport.objects.select_related('client').order_by('-created_at')[:10]
    recent_mpesa = MpesaTransaction.objects.select_related('loan_application', 'loan_application__client').order_by('-created_at')[:10]

    repayment_form = RepaymentEntryForm()
    summary = {
        'clients': Client.objects.count(),
        'applications': LoanApplication.objects.count(),
        'pending': LoanApplication.objects.filter(status=LoanApplication.Status.PENDING).count(),
        'approved': LoanApplication.objects.filter(status=LoanApplication.Status.APPROVED).count(),
        'more_info': LoanApplication.objects.filter(status=LoanApplication.Status.MORE_INFO).count(),
        'disbursed': LoanApplication.objects.filter(status=LoanApplication.Status.DISBURSED).count(),
        'total_disbursed_amt': LoanApplication.objects.filter(status=LoanApplication.Status.DISBURSED).aggregate(Sum('approved_amount'))['approved_amount__sum'] or 0,
        'total_uploads': DeviceUpload.objects.count(),
        'total_reports': CreditReport.objects.count(),
    }
    return render(
        request,
        'loans/dashboard.html',
        {
            'summary': summary,
            'applications': applications,
            'clients': clients,
            'repayments': repayments,
            'repayment_form': repayment_form,
            'pending_kyc': pending_kyc,
            'recent_reports': recent_reports,
            'recent_mpesa': recent_mpesa,
        },
    )

@staff_required
def credit_reports_list(request):
    from .models import CreditReport
    reports = CreditReport.objects.select_related('client').order_by('-created_at')
    return render(request, 'loans/admin_credit_reports.html', {'reports': reports})

@staff_required
def clients_list(request):
    clients = Client.objects.annotate(application_count=Count('loan_applications')).order_by('-created_at')
    return render(request, 'loans/admin_clients.html', {'clients': clients})

@staff_required
def loan_applications_list(request):
    applications = LoanApplication.objects.select_related('client').annotate(
        repaid_total=Coalesce(
            Sum('repayments__amount_paid'),
            Value(0, output_field=DecimalField(max_digits=12, decimal_places=2)),
            output_field=DecimalField(max_digits=12, decimal_places=2),
        ),
    ).order_by('-applied_at')
    return render(request, 'loans/admin_applications.html', {'applications': applications})

@staff_required
def mpesa_logs_list(request):
    from .models import MpesaTransaction
    logs = MpesaTransaction.objects.select_related('loan_application', 'loan_application__client').order_by('-created_at')
    return render(request, 'loans/admin_mpesa_logs.html', {'logs': logs})

@staff_required
def uploads_list(request):
    from .models import DeviceUpload
    uploads = DeviceUpload.objects.select_related('client', 'uploaded_by').order_by('-created_at')
    return render(request, 'loans/admin_uploads.html', {'uploads': uploads})

@staff_required
def view_upload_content(request, pk):
    from .models import DeviceUpload
    import json
    upload = get_object_or_404(DeviceUpload, pk=pk)
    content = ""
    if upload.file:
        try:
            content = upload.file.read().decode('utf-8')
            # Try to pretty print if it's JSON
            data = json.loads(content)
            content = json.dumps(data, indent=4)
        except Exception as e:
            content = f"Error reading file: {str(e)}"

    return render(request, 'loans/admin_view_upload.html', {'upload': upload, 'content': content})


@staff_required
@require_POST
def application_action(request, pk, action):
    application = get_object_or_404(LoanApplication, pk=pk)
    form = StaffDecisionForm(request.POST)

    if not form.is_valid():
        for field_errors in form.errors.values():
            for error in field_errors:
                messages.error(request, error)
        return redirect('loans:dashboard')

    decision_note = form.cleaned_data.get('decision_note', '').strip()
    required_action = form.cleaned_data.get('required_action') or LoanApplication.RequiredAction.NONE
    required_action_details = form.cleaned_data.get('required_action_details', '').strip()

    if action == 'approve':
        application.status = LoanApplication.Status.APPROVED
        if application.approved_amount is None:
            application.approved_amount = application.amount_requested
        application.decision_reason = ''
        application.required_action = LoanApplication.RequiredAction.NONE
        application.required_action_details = ''
        messages.success(request, f'Application #{application.pk} approved.')
    elif action == 'reject':
        application.status = LoanApplication.Status.REJECTED
        application.approved_amount = None
        application.decision_reason = decision_note or 'Rejected by the loan team.'
        application.required_action = LoanApplication.RequiredAction.NONE
        application.required_action_details = ''
        messages.success(request, f'Application #{application.pk} rejected.')
    elif action == 'more_info':
        application.status = LoanApplication.Status.MORE_INFO
        application.approved_amount = None
        application.decision_reason = decision_note or 'Additional information is required.'
        application.required_action = required_action if required_action != LoanApplication.RequiredAction.NONE else LoanApplication.RequiredAction.FILL_FORM
        application.required_action_details = required_action_details
        messages.success(request, f'Application #{application.pk} marked for additional information.')
    elif action == 'disburse':
        if application.status != LoanApplication.Status.APPROVED:
            messages.error(request, f'Application #{application.pk} must be approved before disbursement.')
            return redirect('loans:dashboard')

        application.status = LoanApplication.Status.DISBURSED
        if application.approved_amount is None:
            application.approved_amount = application.amount_requested
        application.decision_reason = ''
        application.required_action = LoanApplication.RequiredAction.NONE
        application.required_action_details = ''
        messages.success(request, f'Application #{application.pk} marked as disbursed.')
    else:
        return HttpResponseNotAllowed(['POST'])

    application.save(
        update_fields=[
            'status',
            'approved_amount',
            'decision_reason',
            'required_action',
            'required_action_details',
            'updated_at',
        ]
    )
    return redirect('loans:dashboard')


@staff_required
@require_POST
def repayment_create(request):
    form = RepaymentEntryForm(request.POST)

    if form.is_valid():
        repayment = form.save()
        messages.success(request, f'Repayment for application #{repayment.loan_application_id} saved.')
    else:
        for field_errors in form.errors.values():
            for error in field_errors:
                messages.error(request, error)

    return redirect('loans:dashboard')