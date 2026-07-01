from rest_framework import viewsets
from rest_framework.permissions import IsAuthenticated, AllowAny
from rest_framework.parsers import MultiPartParser, FormParser, JSONParser
from rest_framework.response import Response
from rest_framework import status
from rest_framework.decorators import action
from django.utils import timezone
import json
import random
from django.contrib.auth.models import User
from rest_framework_simplejwt.tokens import RefreshToken

from .models import Client, LoanApplication, Repayment, MpesaTransaction, OTPVerification
from .serializers import ClientSerializer, LoanApplicationSerializer, RepaymentSerializer
from .models import DeviceUpload
from .serializers import DeviceUploadSerializer
from .mpesa import MpesaClient
from .services import CreditScoringService
from .sms_gateway import SMSGateway


class ClientViewSet(viewsets.ModelViewSet):
    queryset = Client.objects.all()
    serializer_class = ClientSerializer

    @action(detail=False, methods=['get'], permission_classes=[IsAuthenticated])
    def me(self, request):
        # In a real app, Client would be linked to User.
        # For now, we search by phone_number (which is the username)
        client = Client.objects.filter(phone_number=request.user.username).first()
        if not client:
            return Response({'error': 'Client profile not found'}, status=status.HTTP_404_NOT_FOUND)
        serializer = self.get_serializer(client)
        return Response(serializer.data)

    @action(detail=False, methods=['patch'], permission_classes=[IsAuthenticated])
    def update_profile(self, request):
        client = Client.objects.filter(phone_number=request.user.username).first()
        if not client:
            return Response({'error': 'Client profile not found'}, status=status.HTTP_404_NOT_FOUND)

        serializer = self.get_serializer(client, data=request.data, partial=True)
        if serializer.is_valid():
            serializer.save()
            return Response(serializer.data)
        return Response(serializer.errors, status=status.HTTP_400_BAD_REQUEST)


class LoanApplicationViewSet(viewsets.ModelViewSet):
    queryset = LoanApplication.objects.select_related('client').all()
    serializer_class = LoanApplicationSerializer

    def get_queryset(self):
        if self.request.user.is_staff:
            return LoanApplication.objects.select_related('client').all()
        return LoanApplication.objects.filter(client__phone_number=self.request.user.username)

    def perform_create(self, serializer):
        # Extract extra fields from the request data if they exist
        data = self.request.data
        serializer.save(
            purpose_category=data.get('purpose_category', ''),
            purpose_detail=data.get('purpose_detail', ''),
            business_name=data.get('business_name', ''),
            business_industry=data.get('business_industry', []),
            business_duration=data.get('business_duration', ''),
            earning_frequency=data.get('earning_frequency', ''),
            monthly_income=data.get('monthly_income', 0.00),
            other_income_sources=data.get('other_income_sources', []),
            has_outstanding_loans=data.get('has_outstanding_loans', False),
            monthly_expenses=data.get('monthly_expenses', 0.00),
        )

    @action(detail=True, methods=['post'], permission_classes=[IsAuthenticated])
    def approve(self, request, pk=None):
        loan = self.get_object()
        if loan.status != LoanApplication.Status.PENDING:
            return Response({'error': 'Only pending loans can be approved'}, status=status.HTTP_400_BAD_REQUEST)

        loan.status = LoanApplication.Status.APPROVED
        loan.approved_amount = loan.amount_requested # Default to full amount for now
        loan.save()

        # Trigger B2C Disbursement
        mpesa = MpesaClient()
        callback_url = "https://your-domain.com/api/disbursement-callback/"

        response = mpesa.b2c_disbursement(
            phone_number=loan.client.phone_number,
            amount=loan.approved_amount,
            callback_url=callback_url,
            occasion=f"Disbursement-{loan.id}"
        )

        if response and response.get('ResponseCode') == '0':
            loan.status = LoanApplication.Status.DISBURSED
            # Set due date based on term_months
            loan.due_date = timezone.now().date() + timezone.timedelta(days=30 * loan.term_months)
            loan.save()
            return Response({'message': 'Loan approved and disbursed', 'details': response})
        else:
            return Response({'error': 'Approval succeeded but disbursement failed', 'details': response}, status=status.HTTP_500_INTERNAL_SERVER_ERROR)

    @action(detail=True, methods=['post'], permission_classes=[IsAuthenticated])
    def pay(self, request, pk=None):
        loan = self.get_object()
        phone_number = request.data.get('phone_number')
        amount = request.data.get('amount')

        if not phone_number or not amount:
            return Response({'error': 'phone_number and amount are required'}, status=status.HTTP_400_BAD_REQUEST)

        # In a real app, you'd get the full URL from request or settings
        callback_url = "https://your-domain.com/api/mpesa-callback/"

        mpesa = MpesaClient()
        response = mpesa.stk_push(
            phone_number=phone_number,
            amount=amount,
            callback_url=callback_url,
            account_reference=f"LOAN-{loan.id}",
            transaction_desc=f"Loan Repayment {loan.id}"
        )

        if response and response.get('ResponseCode') == '0':
            MpesaTransaction.objects.create(
                loan_application=loan,
                phone_number=phone_number,
                amount=amount,
                checkout_request_id=response.get('CheckoutRequestID'),
                merchant_request_id=response.get('MerchantRequestID'),
                status='PENDING'
            )
            return Response(response)
        else:
            return Response({'error': 'STK Push failed', 'details': response}, status=status.HTTP_400_BAD_REQUEST)


class RepaymentViewSet(viewsets.ModelViewSet):
    queryset = Repayment.objects.select_related('loan_application', 'loan_application__client').all()
    serializer_class = RepaymentSerializer

    def get_queryset(self):
        if self.request.user.is_staff:
            return Repayment.objects.select_related('loan_application', 'loan_application__client').all()
        return Repayment.objects.filter(loan_application__client__phone_number=self.request.user.username)


class DeviceUploadViewSet(viewsets.ModelViewSet):
    queryset = DeviceUpload.objects.select_related('client').all()
    serializer_class = DeviceUploadSerializer
    permission_classes = [IsAuthenticated]
    parser_classes = [MultiPartParser, FormParser]

    def perform_create(self, serializer):
        # Find client linked to the user's phone number (username)
        client = Client.objects.filter(phone_number=self.request.user.username).first()

        # attach the authenticated user and client
        instance = serializer.save(uploaded_by=self.request.user, client=client)

        # Trigger analysis
        limit = CreditScoringService.analyze_sms_data(instance.id)

        # If client is linked, update their limit
        if client:
            client.credit_limit = limit
            client.save()


class MpesaCallbackView(viewsets.ViewSet):
    permission_classes = [AllowAny]
    parser_classes = [JSONParser]

    def create(self, request):
        data = request.data.get('Body', {}).get('stkCallback', {})
        checkout_request_id = data.get('CheckoutRequestID')
        result_code = data.get('ResultCode')
        result_desc = data.get('ResultDesc')

        try:
            transaction = MpesaTransaction.objects.get(checkout_request_id=checkout_request_id)
            transaction.result_code = result_code
            transaction.result_desc = result_desc

            if result_code == 0:
                transaction.status = 'SUCCESS'
                # Extract items
                callback_items = data.get('CallbackMetadata', {}).get('Item', [])
                for item in callback_items:
                    if item.get('Name') == 'MpesaReceiptNumber':
                        transaction.mpesa_receipt_number = item.get('Value')
                    elif item.get('Name') == 'TransactionDate':
                        # Example: 20230101120000
                        date_str = str(item.get('Value'))
                        transaction.transaction_date = timezone.datetime.strptime(date_str, '%Y%m%d%H%M%S')

                transaction.save()

                # Create a Repayment record
                Repayment.objects.create(
                    loan_application=transaction.loan_application,
                    amount_paid=transaction.amount,
                    paid_on=timezone.now().date(),
                    payment_reference=transaction.mpesa_receipt_number
                )
            else:
                transaction.status = 'FAILED'
                transaction.save()

            return Response({"ResultCode": 0, "ResultDesc": "Accepted"})
        except MpesaTransaction.DoesNotExist:
            return Response({"ResultCode": 1, "ResultDesc": "Transaction not found"}, status=status.HTTP_404_NOT_FOUND)

class AuthViewSet(viewsets.ViewSet):
    permission_classes = [AllowAny]

    @action(detail=False, methods=['post'])
    def request_otp(self, request):
        phone_number = request.data.get('phone_number')
        if not phone_number:
            return Response({'error': 'phone_number is required'}, status=status.HTTP_400_BAD_REQUEST)

        otp = str(random.randint(100000, 999999))
        OTPVerification.objects.create(phone_number=phone_number, otp=otp)

        # Send via Real Gateway
        message = f"Your Tala Clone verification code is: {otp}"
        success = SMSGateway.send_sms(phone_number, message)

        if success:
            return Response({'message': 'OTP sent successfully'})
        else:
            return Response({'error': 'Failed to send SMS'}, status=status.HTTP_500_INTERNAL_SERVER_ERROR)

    @action(detail=False, methods=['post'])
    def verify_otp(self, request):
        phone_number = request.data.get('phone_number')
        otp = request.data.get('otp')

        if not phone_number or not otp:
            return Response({'error': 'phone_number and otp are required'}, status=status.HTTP_400_BAD_REQUEST)

        verification = OTPVerification.objects.filter(
            phone_number=phone_number,
            otp=otp,
            is_verified=False,
            created_at__gte=timezone.now() - timezone.timedelta(minutes=10)
        ).first()

        if verification:
            verification.is_verified = True
            verification.save()

            user, created = User.objects.get_or_create(username=phone_number)
            client, _ = Client.objects.get_or_create(
                phone_number=phone_number,
                defaults={
                    'first_name': 'New',
                    'last_name': 'User',
                    'email': f'{phone_number}@example.com',
                    'national_id': f'TEMP-{phone_number}'
                }
            )

            refresh = RefreshToken.for_user(user)
            return Response({
                'refresh': str(refresh),
                'access': str(refresh.access_token),
                'is_new_user': created or not client.app_pin,
                'has_pin': bool(client.app_pin)
            })
        else:
            return Response({'error': 'Invalid or expired OTP'}, status=status.HTTP_400_BAD_REQUEST)

    @action(detail=False, methods=['post'], permission_classes=[IsAuthenticated])
    def set_pin(self, request):
        pin = request.data.get('pin')
        if not pin or len(pin) != 4:
            return Response({'error': 'A 4-digit PIN is required'}, status=status.HTTP_400_BAD_REQUEST)

        client = Client.objects.filter(phone_number=request.user.username).first()
        if not client:
            return Response({'error': 'Client not found'}, status=status.HTTP_404_NOT_FOUND)

        client.app_pin = pin
        client.save()
        return Response({'message': 'PIN set successfully'})

    @action(detail=False, methods=['post'])
    def login_with_pin(self, request):
        phone_number = request.data.get('phone_number')
        pin = request.data.get('pin')

        if not phone_number or not pin:
            return Response({'error': 'phone_number and pin are required'}, status=status.HTTP_400_BAD_REQUEST)

        client = Client.objects.filter(phone_number=phone_number, app_pin=pin).first()
        if client:
            user = User.objects.get(username=phone_number)
            refresh = RefreshToken.for_user(user)
            return Response({
                'refresh': str(refresh),
                'access': str(refresh.access_token),
                'user_id': user.id
            })
        else:
            return Response({'error': 'Invalid phone number or PIN'}, status=status.HTTP_401_UNAUTHORIZED)

