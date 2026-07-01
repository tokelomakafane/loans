from rest_framework import serializers

from .models import Client, LoanApplication, Repayment
from .models import DeviceUpload


class ClientSerializer(serializers.ModelSerializer):
    class Meta:
        model = Client
        fields = [
            'id', 'first_name', 'last_name', 'email', 'phone_number', 'national_id',
            'dob', 'gender', 'alternative_phone', 'education_level', 'employment_status',
            'id_front_image', 'id_back_image', 'address', 'credit_limit'
        ]


class LoanApplicationSerializer(serializers.ModelSerializer):
    client_name = serializers.StringRelatedField(source='client', read_only=True)

    class Meta:
        model = LoanApplication
        fields = [
            'id',
            'client',
            'client_name',
            'amount_requested',
            'purpose_category',
            'purpose_detail',
            'business_name',
            'business_industry',
            'business_duration',
            'earning_frequency',
            'next_earning_date',
            'monthly_income',
            'other_income_sources',
            'has_outstanding_loans',
            'monthly_expenses',
            'purpose',
            'term_months',
            'interest_rate',
            'approved_amount',
            'status',
            'notes',
            'applied_at',
            'updated_at',
        ]


class RepaymentSerializer(serializers.ModelSerializer):
    class Meta:
        model = Repayment
        fields = '__all__'


class DeviceUploadSerializer(serializers.ModelSerializer):
    class Meta:
        model = DeviceUpload
        fields = ['id', 'client', 'uploaded_by', 'file', 'metadata', 'consent_version', 'consent_text', 'created_at']
        read_only_fields = ['id', 'uploaded_by', 'created_at']