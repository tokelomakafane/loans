# Loan Management System

Django-based loan management system with REST APIs for a future Android app.

## Features

- Client management
- Loan applications
- Repayment tracking
- REST API endpoints under `/api/`
- M-Pesa STK Push integration for Kenyan payments
- Automated M-Pesa B2C Loan Disbursement
- KYC ID Document Upload & Credit Scoring
- Admin Dashboard for KYC approval & One-click disbursement
- Automated SMS Repayment Reminders
- Android App (Tala Clone) structure in `/android/`

## Local setup

1. Create and activate the virtual environment.
2. Install dependencies with `pip install -r requirements.txt`.
3. Run migrations with `python manage.py migrate`.
4. Start the server with `python manage.py runserver`.