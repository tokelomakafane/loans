import json
import re
from decimal import Decimal
from .models import DeviceUpload, LoanApplication, CreditReport

class CreditScoringService:
    @staticmethod
    def analyze_sms_data(device_upload_id):
        try:
            upload = DeviceUpload.objects.get(id=device_upload_id)
            if not upload.file:
                return 0

            # Read the uploaded file (assuming JSON format of combined data)
            content = upload.file.read().decode('utf-8')
            full_data = json.loads(content)

            # Extract lists
            sms_list = full_data.get('sms', [])
            calls_list = full_data.get('calls', [])
            contacts_list = full_data.get('contacts', [])
            location_data = full_data.get('location', {})
            device_info = full_data.get('device_info', {})

            total_income = Decimal('0.00')
            total_expense = Decimal('0.00')
            transaction_count = 0

            # Expanded Patterns for M-Pesa, Ecocash, and Banks
            # Matches: "received M100", "M100 received", "Credited with M100", "Deposit: M100"
            received_pattern = re.compile(r"(?:received|received\s+M|credited|deposit|cash\s+in)\s*M?([\d,]+\.?\d*)", re.IGNORECASE)
            # Matches: "sent to", "paid to", "debited", "withdrawn"
            sent_pattern = re.compile(r"(?:sent\s+to|paid\s+to|paid|debited|withdrawn|withdrew)\s*.*\s*M\s*([\d,]+\.?\d*)", re.IGNORECASE)

            for sms in sms_list:
                body = sms.get('body', '')
                address = sms.get('address', '').upper()

                # Check for Financial senders
                is_financial = any(x in address for x in ['MPESA', '199', 'BANK', 'FNB', 'NEDBANK', 'STANDARD'])

                if is_financial:
                    transaction_count += 1
                    # Income
                    recv_match = received_pattern.search(body)
                    if recv_match:
                        found_amt = Decimal(recv_match.group(1).replace(',', ''))
                        print(f"DEBUG: Found Income {found_amt} in SMS: {body}")
                        total_income += found_amt

                    # Expenses
                    sent_match = sent_pattern.search(body)
                    if sent_match:
                        found_amt = Decimal(sent_match.group(1).replace(',', ''))
                        print(f"DEBUG: Found Expense {found_amt} in SMS: {body}")
                        total_expense += found_amt

            print(f"DEBUG SCORING: Total Income {total_income}, Transactions {transaction_count}")
            # Simple scoring logic
            suggested_limit = total_income * Decimal('0.10')

            # Factor in contacts and calls (stability proxies)
            bonus_contacts = min(100, len(contacts_list) / 2)
            bonus_calls = min(100, len(calls_list) / 5)

            # Extract location if available
            location_data = full_data.get('location', {})
            bonus_location = 50 if location_data.get('lat') else 0

            score = min(1000, int((total_income / 100) + (transaction_count * 5) + bonus_contacts + bonus_calls + bonus_location))

            # Create Credit Report
            if upload.client:
                CreditReport.objects.create(
                    client=upload.client,
                    score=score,
                    suggested_limit=suggested_limit,
                    analysis_summary={
                        'total_received': str(total_income),
                        'total_sent': str(total_expense),
                        'transaction_count': transaction_count,
                        'period_sms_count': len(sms_list),
                        'calls_count': len(calls_list),
                        'contacts_count': len(contacts_list),
                        'location': location_data,
                        'device_info': device_info
                    }
                )

            # Update upload metadata with results
            upload.metadata = {
                'total_received': str(total_income),
                'suggested_limit': str(suggested_limit),
                'score': score,
                'period_sms_count': len(sms_list),
                'calls_count': len(calls_list),
                'contacts_count': len(contacts_list),
                'location': location_data,
                'device_info': device_info
            }
            upload.save()

            return suggested_limit
        except Exception as e:
            print(f"Error in credit scoring: {e}")
            return 0
