package com.example.loanclone.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ApplyLoanScreen(maxLimit: Double, onApply: (Double, String) -> Unit, onCancel: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    var purpose by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text("Apply for a Loan", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("Maximum available: M $maxLimit", color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(bottom = 24.dp))

        OutlinedTextField(
            value = amount,
            onValueChange = { 
                amount = it
                error = null
            },
            label = { Text("Amount (M)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            isError = error != null
        )
        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = purpose,
            onValueChange = { purpose = it },
            label = { Text("Purpose (e.g. Business, School Fees)") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                val amt = amount.toDoubleOrNull()
                if (amt == null || amt <= 0) {
                    error = "Enter a valid amount"
                } else if (amt > maxLimit) {
                    error = "Amount exceeds your limit"
                } else if (purpose.isBlank()) {
                    error = "Please state the purpose"
                } else {
                    onApply(amt, purpose)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("SUBMIT APPLICATION")
        }

        TextButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("CANCEL")
        }
    }
}
