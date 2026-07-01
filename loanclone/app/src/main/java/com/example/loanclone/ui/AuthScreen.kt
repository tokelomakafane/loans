package com.example.loanclone.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.loanclone.RetrofitClient
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    initialPhone: String = "",
    initialStep: String = "phone",
    onLoginSuccess: (String) -> Unit
) {
    var phoneNumber by remember { mutableStateOf(initialPhone) }
    var otp by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var step by remember { mutableStateOf(initialStep) } // phone, otp, pin, setup_pin
    
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.instance
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = "Tala Clone", fontSize = 32.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 32.dp))

        when (step) {
            "phone" -> {
                Text("Enter your phone number", modifier = Modifier.align(Alignment.Start))
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text("Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                val response = api.requestOtp(mapOf("phone_number" to phoneNumber))
                                if (response.isSuccessful) {
                                    step = "otp"
                                } else {
                                    Toast.makeText(context, "Error: ${response.code()}", Toast.LENGTH_SHORT).show()
                                }
                            } catch (e: Exception) {
                                Toast.makeText(context, "Failed to connect", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("GET OTP")
                }
            }
            "otp" -> {
                Text("Verify Phone", fontWeight = FontWeight.Bold)
                Text("Enter code sent to $phoneNumber", fontSize = 14.sp)
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = otp,
                    onValueChange = { otp = it },
                    label = { Text("6-Digit OTP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                val response = api.verifyOtp(mapOf("phone_number" to phoneNumber, "otp" to otp))
                                if (response.isSuccessful) {
                                    val auth = response.body()
                                    auth?.access?.let { RetrofitClient.setToken(it) }
                                    
                                    if (auth?.hasPin == true) {
                                        step = "pin"
                                    } else {
                                        step = "setup_pin"
                                    }
                                } else {
                                    Toast.makeText(context, "Invalid OTP", Toast.LENGTH_SHORT).show()
                                }
                            } catch (e: Exception) {
                                Toast.makeText(context, "Failed to verify", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("VERIFY")
                }
            }
            "setup_pin" -> {
                Text("Create your PIN", fontWeight = FontWeight.Bold)
                Text("Set a 4-digit code for fast login", fontSize = 14.sp)
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4) pin = it },
                    label = { Text("New 4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (pin.length == 4) {
                            scope.launch {
                                try {
                                    val response = api.setPin(mapOf("pin" to pin))
                                    if (response.isSuccessful) {
                                        onLoginSuccess(phoneNumber)
                                    }
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Failed to set PIN", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            Toast.makeText(context, "PIN must be 4 digits", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("SET PIN & CONTINUE")
                }
            }
            "pin" -> {
                Text("Welcome Back!", fontWeight = FontWeight.Bold)
                Text("Phone: $phoneNumber", color = MaterialTheme.colorScheme.secondary)
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4) pin = it },
                    label = { Text("4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        scope.launch {
                            try {
                                val response = api.loginWithPin(mapOf("phone_number" to phoneNumber, "pin" to pin))
                                if (response.isSuccessful) {
                                    response.body()?.access?.let { RetrofitClient.setToken(it) }
                                    onLoginSuccess(phoneNumber)
                                } else {
                                    Toast.makeText(context, "Invalid PIN", Toast.LENGTH_SHORT).show()
                                }
                            } catch (e: Exception) {
                                Toast.makeText(context, "Login failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("LOG IN")
                }
                TextButton(onClick = { step = "phone" }) {
                    Text("Switch Account")
                }
            }
        }
    }
}
