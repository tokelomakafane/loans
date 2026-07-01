from django.db import models


class Client(models.Model):
	first_name = models.CharField(max_length=100)
	last_name = models.CharField(max_length=100)
	email = models.EmailField(unique=True)
	phone_number = models.CharField(max_length=20)
	national_id = models.CharField(max_length=50, unique=True)
	id_front_image = models.ImageField(upload_to='kyc/id_front/', null=True, blank=True)
	id_back_image = models.ImageField(upload_to='kyc/id_back/', null=True, blank=True)
	address = models.TextField(blank=True)
	app_pin = models.CharField(max_length=4, blank=True, null=True) # 4-digit PIN

	# New Profile Fields from Screenshots
	dob = models.DateField(null=True, blank=True)
	gender = models.CharField(max_length=10, blank=True)
	alternative_phone = models.CharField(max_length=20, blank=True)
	education_level = models.CharField(max_length=100, blank=True)
	employment_status = models.JSONField(default=list, blank=True) # Type of work (Checkboxes)

	credit_limit = models.DecimalField(max_digits=12, decimal_places=2, default=0.00)
	created_at = models.DateTimeField(auto_now_add=True)

	class Meta:
		ordering = ['-created_at']

	def __str__(self):
		return f'{self.first_name} {self.last_name}'


class LoanApplication(models.Model):
	class Status(models.TextChoices):
		PENDING = 'pending', 'Pending'
		APPROVED = 'approved', 'Approved'
		REJECTED = 'rejected', 'Rejected'
		MORE_INFO = 'more_info', 'More Info Required'
		NEEDS_DOCUMENTS = 'needs_documents', 'Needs Documents'
		DISBURSED = 'disbursed', 'Disbursed'

	class RequiredAction(models.TextChoices):
		NONE = 'none', 'None'
		FILL_FORM = 'fill_form', 'Fill Form'
		UPLOAD_DOCUMENT = 'upload_document', 'Upload Document'

	client = models.ForeignKey(Client, on_delete=models.CASCADE, related_name='loan_applications')
	amount_requested = models.DecimalField(max_digits=12, decimal_places=2)

	# Application Specific Details from Screenshots
	purpose_category = models.CharField(max_length=50, blank=True) # Business, Personal, Pay Bill
	purpose_detail = models.CharField(max_length=100, blank=True) # Emergency, Medical etc.

	# Business Details (if self-employed)
	business_name = models.CharField(max_length=255, blank=True)
	business_industry = models.JSONField(default=list, blank=True)
	business_duration = models.CharField(max_length=100, blank=True)
	earning_frequency = models.CharField(max_length=100, blank=True)
	next_earning_date = models.DateField(null=True, blank=True)
	monthly_income = models.DecimalField(max_digits=12, decimal_places=2, default=0.00)

	# Financial Context
	other_income_sources = models.JSONField(default=list, blank=True)
	has_outstanding_loans = models.BooleanField(default=False)
	monthly_expenses = models.DecimalField(max_digits=12, decimal_places=2, default=0.00)

	purpose = models.CharField(max_length=255) # Legacy/Backup field
	term_months = models.PositiveIntegerField()
	interest_rate = models.DecimalField(max_digits=5, decimal_places=2, default=0)
	approved_amount = models.DecimalField(max_digits=12, decimal_places=2, null=True, blank=True)
	status = models.CharField(max_length=20, choices=Status.choices, default=Status.PENDING)
	decision_reason = models.TextField(blank=True)
	required_action = models.CharField(max_length=30, choices=RequiredAction.choices, default=RequiredAction.NONE)
	required_action_details = models.TextField(blank=True)
	customer_response = models.TextField(blank=True)
	customer_response_at = models.DateTimeField(null=True, blank=True)
	customer_document = models.FileField(upload_to='loan_documents/', blank=True, null=True)
	notes = models.TextField(blank=True)
	applied_at = models.DateTimeField(auto_now_add=True)
	updated_at = models.DateTimeField(auto_now=True)
	due_date = models.DateField(null=True, blank=True)
	penalty_amount = models.DecimalField(max_digits=12, decimal_places=2, default=0.00)

	class Meta:
		ordering = ['-applied_at']

	def __str__(self):
		return f'{self.client} - {self.amount_requested}'


class Repayment(models.Model):
	loan_application = models.ForeignKey(LoanApplication, on_delete=models.CASCADE, related_name='repayments')
	amount_paid = models.DecimalField(max_digits=12, decimal_places=2)
	paid_on = models.DateField()
	payment_reference = models.CharField(max_length=100, blank=True)
	created_at = models.DateTimeField(auto_now_add=True)

	class Meta:
		ordering = ['-paid_on', '-created_at']

	def __str__(self):
		return f'{self.loan_application} - {self.amount_paid}'


class MpesaTransaction(models.Model):
    loan_application = models.ForeignKey(LoanApplication, on_delete=models.CASCADE, related_name='mpesa_transactions')
    phone_number = models.CharField(max_length=15)
    amount = models.DecimalField(max_digits=12, decimal_places=2)
    checkout_request_id = models.CharField(max_length=100, unique=True)
    merchant_request_id = models.CharField(max_length=100)
    status = models.CharField(max_length=20, default='PENDING') # PENDING, SUCCESS, FAILED
    result_code = models.IntegerField(null=True, blank=True)
    result_desc = models.TextField(blank=True)
    mpesa_receipt_number = models.CharField(max_length=50, blank=True)
    transaction_date = models.DateTimeField(null=True, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)

    def __str__(self):
        return f"{self.phone_number} - {self.amount} ({self.status})"


class DeviceUpload(models.Model):
	client = models.ForeignKey(Client, on_delete=models.SET_NULL, null=True, blank=True, related_name='device_uploads')
	uploaded_by = models.ForeignKey('auth.User', on_delete=models.SET_NULL, null=True, blank=True)
	file = models.FileField(upload_to='device_uploads/', null=True, blank=True)
	metadata = models.JSONField(null=True, blank=True)
	consent_version = models.CharField(max_length=100, blank=True)
	consent_text = models.TextField(blank=True)
	created_at = models.DateTimeField(auto_now_add=True)

	class Meta:
		ordering = ['-created_at']

	def __str__(self):
		return f'DeviceUpload {self.id} for {self.client or self.uploaded_by}'


class OTPVerification(models.Model):
    phone_number = models.CharField(max_length=20)
    otp = models.CharField(max_length=6)
    is_verified = models.BooleanField(default=False)
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        ordering = ['-created_at']


class CreditReport(models.Model):
    client = models.ForeignKey(Client, on_delete=models.CASCADE, related_name='credit_reports')
    score = models.IntegerField()
    suggested_limit = models.DecimalField(max_digits=12, decimal_places=2)
    analysis_summary = models.JSONField()
    created_at = models.DateTimeField(auto_now_add=True)

    def __str__(self):
        return f"Report for {self.client} - Score: {self.score}"
