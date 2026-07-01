package com.example.loanclone.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ConsentScreen(onAccept: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "To provide you with our services, we need your consent to collect, process, and store your personal information.",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 24.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Tala needs access to certain device permissions including:",
            fontSize = 14.sp,
            color = Color.Gray
        )

        Spacer(modifier = Modifier.height(32.dp))

        ConsentItem(
            title = "Manage calls",
            description = "We use and collect call data to securely link your account to your device and to help us prevent fraud.",
            icon = Icons.Default.Phone
        )

        ConsentItem(
            title = "SMS",
            description = "We use SMS data to understand your financial activity and to help us determine your eligibility for our services.",
            icon = Icons.Default.Sms
        )

        ConsentItem(
            title = "Contacts",
            description = "We use aspects of your phonebook data to help us prevent fraud and determine your eligibility for our services. Tala will never use phonebook data to contact your friends or family.",
            icon = Icons.Default.Contacts
        )

        ConsentItem(
            title = "Location",
            description = "We use and collect your location, device and usage data for research purposes and to help us prevent fraud.",
            icon = Icons.Default.LocationOn
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onAccept,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00BFA5)) // Teal color like Tala
        ) {
            Text("I AGREE", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ConsentItem(title: String, description: String, icon: ImageVector) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                fontSize = 14.sp,
                color = Color.DarkGray,
                lineHeight = 20.sp
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF00BFA5),
            modifier = Modifier.size(32.dp).padding(top = 4.dp)
        )
    }
}
