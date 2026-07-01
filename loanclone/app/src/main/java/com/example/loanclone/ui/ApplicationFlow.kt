package com.example.loanclone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplicationFlow(onFinish: (Map<String, Any>) -> Unit, onCancel: () -> Unit) {
    var step by remember { mutableIntStateOf(1) }
    val formData = remember { mutableStateMapOf<String, Any>() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { },
                navigationIcon = {
                    IconButton(onClick = { if (step > 1) step-- else onCancel() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (step) {
                1 -> IdentityVerificationScreen { data ->
                    formData.putAll(data)
                    step = 2
                }
                2 -> LoanPurposeScreen { category, detail ->
                    formData["purpose_category"] = category
                    formData["purpose_detail"] = detail
                    step = 3
                }
                3 -> IntroScreen(
                    title = "Education and\nEmployment History",
                    description = "In order to determine your offer we would like to learn about your education level and employment status",
                    onContinue = { step = 4 }
                )
                4 -> EducationWorkTypeScreen { edu, work ->
                    formData["education_level"] = edu
                    formData["employment_status"] = work
                    if (work.contains("Business owner")) step = 5 else step = 6
                }
                5 -> BusinessDetailsScreen { data ->
                    formData.putAll(data)
                    step = 6
                }
                6 -> IntroScreen(
                    title = "Additional Income\nSources",
                    description = "Learning about all of your income sources will give us a complete picture of your financial situation",
                    onContinue = { step = 7 }
                )
                7 -> AdditionalIncomeSourcesScreen { sources ->
                    formData["other_income_sources"] = sources
                    step = 8
                }
                8 -> FinancialCommitmentsScreen { outstanding, expenses ->
                    formData["has_outstanding_loans"] = outstanding
                    formData["monthly_expenses"] = expenses
                    onFinish(formData.toMap())
                }
            }
        }
    }
}

@Composable
fun IdentityVerificationScreen(onNext: (Map<String, String>) -> Unit) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var dob by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var idNumber by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var altPhone by remember { mutableStateOf("") }

    Column(modifier = Modifier.padding(24.dp).verticalScroll(rememberScrollState())) {
        Text("We need to verify your identity. Enter your information as seen on your National ID card.", fontSize = 18.sp, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(24.dp))

        InputField("Legal First Name", firstName) { firstName = it }
        InputField("Legal Last Name", lastName) { lastName = it }
        InputField("Date of Birth dd/mm/yyyy", dob, KeyboardType.Number) { dob = it }

        Text("Gender", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
        Row(Modifier.selectableGroup()) {
            RadioButtonOption("Male", gender == "Male") { gender = "Male" }
            RadioButtonOption("Female", gender == "Female") { gender = "Female" }
        }

        InputField("National ID Number", idNumber) { idNumber = it }
        InputField("Email Address (optional)", email, KeyboardType.Email) { email = it }
        InputField("Alternative Phone Number (optional)", altPhone, KeyboardType.Phone) { altPhone = it }

        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = { onNext(mapOf("first_name" to firstName, "last_name" to lastName, "dob" to dob, "gender" to gender, "national_id" to idNumber, "email" to email, "alternative_phone" to altPhone)) },
            modifier = Modifier.fillMaxWidth(),
            enabled = firstName.isNotBlank() && lastName.isNotBlank() && idNumber.isNotBlank()
        ) {
            Text("CONTINUE")
        }
    }
}

@Composable
fun LoanPurposeScreen(onNext: (String, String) -> Unit) {
    var category by remember { mutableStateOf("") }
    var showPersonalDetail by remember { mutableStateOf(false) }

    Column(modifier = Modifier.padding(24.dp)) {
        Text("What would you like to use your cash for?", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(24.dp))

        val options = listOf("Business Expense", "Personal Expense", "Pay Bill")
        options.forEach { option ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable {
                    category = option
                    if (option == "Personal Expense") showPersonalDetail = true else onNext(option, "")
                }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = category == option, onClick = null)
                Text(option, modifier = Modifier.padding(start = 12.dp))
            }
        }

        if (showPersonalDetail) {
            Spacer(modifier = Modifier.height(24.dp))
            Text("What kind of personal expense is this?", fontWeight = FontWeight.Bold)
            val details = listOf("Emergency", "Medical expenses", "Education expenses", "Travel", "Special occasion", "General expenses / other")
            details.forEach { detail ->
                TextButton(onClick = { onNext(category, detail) }, modifier = Modifier.fillMaxWidth()) {
                    Text(detail, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Start, color = Color.Black)
                }
            }
        }
    }
}

@Composable
fun IntroScreen(title: String, description: String, onContinue: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF00BFA5)).padding(32.dp)) {
        Column(modifier = Modifier.align(Alignment.CenterStart)) {
            Text(title, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 40.sp)
            Spacer(modifier = Modifier.height(24.dp))
            Text(description, color = Color.White, fontSize = 18.sp, lineHeight = 26.sp)
            Spacer(modifier = Modifier.height(48.dp))
            Button(
                onClick = onContinue,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF00BFA5)),
                shape = androidx.compose.foundation.shape.CircleShape,
                modifier = Modifier.height(56.dp).width(160.dp)
            ) {
                Text("Continue", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

@Composable
fun EducationWorkTypeScreen(onNext: (String, List<String>) -> Unit) {
    var edu by remember { mutableStateOf("College / University") }
    val workTypes = remember { mutableStateListOf<String>() }
    val options = listOf("Full time job", "Part time job", "App based job / Gig", "Business owner / Market stall / Street vendor", "Student", "Not working / Unemployed")

    Column(modifier = Modifier.padding(24.dp)) {
        Text("What is your highest level of education?", fontWeight = FontWeight.Bold)
        // Simple Dropdown placeholder
        OutlinedCard(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(edu)
                Icon(Icons.Default.ArrowDropDown, null)
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
        Text("What type of work do you do? (check all that apply)", fontWeight = FontWeight.Bold)
        options.forEach { type ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable {
                if (workTypes.contains(type)) workTypes.remove(type) else workTypes.add(type)
            }.padding(vertical = 4.dp)) {
                Checkbox(checked = workTypes.contains(type), onCheckedChange = null)
                Text(type)
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        Button(onClick = { onNext(edu, workTypes.toList()) }, modifier = Modifier.fillMaxWidth(), enabled = workTypes.isNotEmpty()) {
            Text("CONTINUE")
        }
    }
}

@Composable
fun BusinessDetailsScreen(onNext: (Map<String, Any>) -> Unit) {
    var name by remember { mutableStateOf("") }
    var income by remember { mutableStateOf("") }

    Column(modifier = Modifier.padding(24.dp).verticalScroll(rememberScrollState())) {
        Text("Fantastic, you're your own boss! Tell us more about your self-employed job/ business", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(24.dp))
        InputField("What is the name of your business?", name) { name = it }

        Text("What industry is your business in?", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
        // Simplified selection
        listOf("Groceries", "Retail", "Transport", "Restaurant").forEach { Text(it, modifier = Modifier.padding(vertical = 4.dp)) }

        InputField("How much money in total did you earn from your business in the last 30 days in Maloti?", income, KeyboardType.Number) { income = it }

        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = { onNext(mapOf("business_name" to name, "monthly_income" to (income.toDoubleOrNull() ?: 0.0))) }, modifier = Modifier.fillMaxWidth()) {
            Text("CONTINUE")
        }
    }
}

@Composable
fun AdditionalIncomeSourcesScreen(onNext: (List<String>) -> Unit) {
    val sources = remember { mutableStateListOf<String>() }
    val options = listOf("International remittances", "Friends or family", "Rental income", "Pension", "None")

    Column(modifier = Modifier.padding(24.dp)) {
        Text("What other source(s) of income do you have?", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        options.forEach { option ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable {
                if (sources.contains(option)) sources.remove(option) else sources.add(option)
            }.padding(vertical = 8.dp)) {
                Checkbox(checked = sources.contains(option), onCheckedChange = null)
                Text(option)
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        Button(onClick = { onNext(sources.toList()) }, modifier = Modifier.fillMaxWidth()) {
            Text("CONTINUE")
        }
    }
}

@Composable
fun FinancialCommitmentsScreen(onFinish: (Boolean, Double) -> Unit) {
    var hasLoans by remember { mutableStateOf<Boolean?>(null) }
    var spending by remember { mutableStateOf("") }

    Column(modifier = Modifier.padding(24.dp)) {
        Text("Do you have any outstanding loans?", fontWeight = FontWeight.Bold)
        Row {
            RadioButtonOption("Yes", hasLoans == true) { hasLoans = true }
            RadioButtonOption("No", hasLoans == false) { hasLoans = false }
        }

        Spacer(modifier = Modifier.height(24.dp))
        InputField("How much in total did you spend on basic needs, rent, and bills in the last 30 days in Maloti?", spending, KeyboardType.Number) { spending = it }

        Spacer(modifier = Modifier.weight(1f))
        Button(onClick = { onFinish(hasLoans ?: false, spending.toDoubleOrNull() ?: 0.0) }, modifier = Modifier.fillMaxWidth()) {
            Text("SUBMIT APPLICATION")
        }
    }
}

@Composable
fun InputField(label: String, value: String, keyboardType: KeyboardType = KeyboardType.Text, onValueChange: (String) -> Unit) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                errorContainerColor = Color.Transparent
            )
        )
    }
}

@Composable
fun RadioButtonOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onClick() }.padding(12.dp)) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 8.dp))
    }
}
