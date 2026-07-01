import os
import django
import sys

os.environ.setdefault('DJANGO_SETTINGS_MODULE', 'config.settings')
django.setup()

from django.contrib.auth.models import User
from loans.models import Client

def create_user(username, password, is_staff=False):
    if User.objects.filter(username=username).exists():
        print(f"User '{username}' already exists.")
        return

    user = User.objects.create_user(username=username, password=password)
    user.is_staff = is_staff
    user.save()

    # Also create a Client profile for them
    Client.objects.get_or_create(
        phone_number=username,
        defaults={
            'first_name': 'Test',
            'last_name': 'User',
            'email': f'{username}@example.com',
            'national_id': f'ID-{username}'
        }
    )

    role = "Staff" if is_staff else "Customer"
    print(f"{role} user '{username}' created successfully with password '{password}'")

if __name__ == "__main__":
    if len(sys.argv) < 3:
        print("Usage: python3 create_user.py <username> <password> [--staff]")
    else:
        username = sys.argv[1]
        password = sys.argv[2]
        is_staff = "--staff" in sys.argv
        create_user(username, password, is_staff)
