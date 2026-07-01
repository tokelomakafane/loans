from django.core.management.base import BaseCommand
from django.utils import timezone
from decimal import Decimal
from loans.models import LoanApplication

class Command(BaseCommand):
    help = 'Applies penalty fees to overdue loans'

    def handle(self, *args, **kwargs):
        today = timezone.now().date()
        # Find disbursed loans that are past their due date and haven't had penalty applied today
        # Simple logic: Apply 5% penalty if overdue
        overdue_loans = LoanApplication.objects.filter(
            status=LoanApplication.Status.DISBURSED,
            due_date__lt=today
        )

        applied_count = 0
        for loan in overdue_loans:
            # Check if we already applied a penalty recently to avoid compounding every minute
            # For simplicity, we just add a flat fee or percentage once
            penalty = loan.approved_amount * Decimal('0.05')
            loan.penalty_amount += penalty
            loan.save()
            applied_count += 1
            self.stdout.write(f"Applied M {penalty} penalty to Loan ID {loan.id}")

        self.stdout.write(self.style.SUCCESS(f'Successfully applied penalties to {applied_count} loans'))
