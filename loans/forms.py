from django import forms

from .models import LoanApplication, Repayment


class LoanApplicationWebForm(forms.ModelForm):
    first_name = forms.CharField(max_length=100)
    last_name = forms.CharField(max_length=100)
    email = forms.EmailField()
    phone_number = forms.CharField(max_length=20)
    national_id = forms.CharField(max_length=50)
    address = forms.CharField(widget=forms.Textarea, required=False)

    class Meta:
        model = LoanApplication
        fields = ['amount_requested', 'purpose', 'term_months', 'interest_rate', 'notes']
        widgets = {
            'purpose': forms.TextInput(attrs={'placeholder': 'Business expansion, school fees, equipment...'}),
            'notes': forms.Textarea(attrs={'rows': 4}),
        }


class ApplicationLookupForm(forms.Form):
    email = forms.EmailField()
    national_id = forms.CharField(max_length=50)


class CustomerDocumentUploadForm(forms.Form):
    email = forms.EmailField(widget=forms.HiddenInput)
    national_id = forms.CharField(widget=forms.HiddenInput)
    supporting_document = forms.FileField(required=False)
    customer_response = forms.CharField(required=False, widget=forms.Textarea(attrs={'rows': 4}))

    def clean(self):
        cleaned_data = super().clean()
        if not cleaned_data.get('supporting_document') and not cleaned_data.get('customer_response'):
            raise forms.ValidationError('Provide a written response or upload a document.')
        return cleaned_data


class StaffDecisionForm(forms.Form):
    decision_note = forms.CharField(required=False, widget=forms.Textarea(attrs={'rows': 2}))
    required_action = forms.ChoiceField(required=False, choices=LoanApplication.RequiredAction.choices)
    required_action_details = forms.CharField(required=False, widget=forms.Textarea(attrs={'rows': 2}))


class RepaymentEntryForm(forms.ModelForm):
    class Meta:
        model = Repayment
        fields = ['loan_application', 'amount_paid', 'paid_on', 'payment_reference']
        widgets = {
            'paid_on': forms.DateInput(attrs={'type': 'date'}),
            'payment_reference': forms.TextInput(attrs={'placeholder': 'Optional payment reference'}),
        }