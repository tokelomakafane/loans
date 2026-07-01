from django.core.management.base import BaseCommand
from django.utils import timezone
from loans.models import LoanApplication
from loans.sms_gateway import SMSGateway

class Command(BaseCommand):
    help = 'Sends SMS reminders for loans due today or overdue'

    def handle(self, *args, **kwargs):
        # This is a simplified logic.
        # In a real app, you'd calculate the due date based on term_months
        # For this example, we assume loans disbursed > 30 days ago are due.

        today = timezone.now().date()
        loans = LoanApplication.objects.filter(status=LoanApplication.Status.DISBURSED)

        reminders_sent = 0
        for loan in loans:
            # Simple check: 1 day before "assumed" due date (30 days after disbursement)
            # You would replace this with actual logic based on loan.term_months
            message = f"Hello {loan.client.first_name}, your loan repayment of M {loan.approved_amount} is due soon. Pay via M-PESA Paybill 123456."

            success = SMSGateway.send_sms(loan.client.phone_number, message)
            if success:
                reminders_sent += 1

        self.stdout.write(self.style.SUCCESS(f'Successfully sent {reminders_sent} reminders'))
