import requests
from django.conf import settings

class SMSGateway:
    @staticmethod
    def send_sms(phone_number, message):
        """
        Integration for Africa's Talking (Standard in Kenya)
        """
        username = getattr(settings, 'AT_USERNAME', 'sandbox')
        api_key = getattr(settings, 'AT_API_KEY', '')

        if not api_key:
            print(f"DEBUG (No API Key): Sending SMS to {phone_number}: {message}")
            return True

        url = "https://api.africastalking.com/version1/messaging"
        headers = {
            "ApiKey": api_key,
            "Accept": "application/json",
            "Content-Type": "application/x-www-form-urlencoded"
        }
        data = {
            "username": username,
            "to": phone_number,
            "message": message
        }

        try:
            response = requests.post(url, data=data, headers=headers)
            # In sandbox/production, response status 201 means success
            return response.status_code == 201
        except Exception as e:
            print(f"SMS Gateway Error: {e}")
            return False
