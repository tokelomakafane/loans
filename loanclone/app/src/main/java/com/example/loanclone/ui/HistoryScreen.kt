package com.example.loanclone.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.loanclone.LoanApplicationResponse
import com.example.loanclone.RepaymentResponse

@Composable
fun HistoryScreen(loans: List<LoanApplicationResponse>, repayments: List<RepaymentResponse>, onBack: () -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Loans") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Repayments") })
        }

        if (selectedTab == 0) {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                items(loans) { loan ->
                    LoanItem(loan)
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                items(repayments) { repayment ->
                    RepaymentItem(repayment)
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text("BACK TO DASHBOARD")
        }
    }
}

@Composable
fun LoanItem(loan: LoanApplicationResponse) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("M ${loan.amountRequested}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(loan.status.uppercase(), color = getStatusColor(loan.status), fontWeight = FontWeight.Bold)
            }
            Text(loan.purpose, color = Color.Gray, fontSize = 14.sp)
            Text("Applied: ${loan.appliedAt}", fontSize = 12.sp)
            if (loan.dueDate != null) {
                Text("Due: ${loan.dueDate}", color = Color.Red, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun RepaymentItem(repayment: RepaymentResponse) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Repayment", fontWeight = FontWeight.Bold)
                Text("Ref: ${repayment.reference}", fontSize = 12.sp)
                Text(repayment.paidOn, fontSize = 12.sp)
            }
            Text("M ${repayment.amountPaid}", color = Color(0xFF2E7D32), fontWeight = FontWeight.Bold)
        }
    }
}

fun getStatusColor(status: String): Color {
    return when (status.lowercase()) {
        "approved", "disbursed" -> Color(0xFF2E7D32)
        "pending" -> Color(0xFFEF6C00)
        "rejected" -> Color(0xFFC62828)
        else -> Color.Black
    }
}
