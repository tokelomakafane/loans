package com.example.loanclone

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.loanclone.ui.*
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val prefs = getSharedPreferences("loan_prefs", Context.MODE_PRIVATE)
        val savedPhone = prefs.getString("phone_number", null)

        setContent {
            LoanAppTheme {
                var currentScreen by remember { mutableStateOf(if (savedPhone != null) "login_pin" else "login") }
                var userProfile by remember { mutableStateOf<ClientResponse?>(null) }
                var loans by remember { mutableStateOf<List<LoanApplicationResponse>>(emptyList()) }
                var repayments by remember { mutableStateOf<List<RepaymentResponse>>(emptyList()) }
                val api = RetrofitClient.instance
                val scope = rememberCoroutineScope()
                val context = LocalContext.current

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when (currentScreen) {
                        "login" -> AuthScreen(
                            initialPhone = "",
                            initialStep = "phone",
                            onLoginSuccess = { phone ->
                                prefs.edit().putString("phone_number", phone).apply()
                                scope.launch {
                                    try {
                                        val profile = api.getMyProfile()
                                        if (profile.isSuccessful) {
                                            userProfile = profile.body()
                                            currentScreen = "consent"
                                        }
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Login failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                        "login_pin" -> AuthScreen(
                            initialPhone = savedPhone ?: "",
                            initialStep = "pin",
                            onLoginSuccess = { _ ->
                                scope.launch {
                                    try {
                                        val profile = api.getMyProfile()
                                        if (profile.isSuccessful) {
                                            userProfile = profile.body()
                                            currentScreen = "dashboard"
                                        }
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Login failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                        "consent" -> ConsentScreen(onAccept = {
                            currentScreen = "dashboard"
                        })
                        "dashboard" -> PermissionWrapper {
                            LoanDashboard(
                                profile = userProfile,
                                onApplyClick = { currentScreen = "apply_flow" },
                                onHistoryClick = {
                                    scope.launch {
                                        try {
                                            val lResponse = api.getMyLoans()
                                            val rResponse = api.getMyRepayments()
                                            if (lResponse.isSuccessful) loans = lResponse.body() ?: emptyList()
                                            if (rResponse.isSuccessful) repayments = rResponse.body() ?: emptyList()
                                            currentScreen = "history"
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Failed to load history", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                onProfileUpdated = { userProfile = it }
                            )
                        }
                        "apply_flow" -> ApplicationFlow(
                            onFinish = { data ->
                                scope.launch {
                                    try {
                                        // Update Client Profile with Identity data
                                        api.updateProfile(mapOf(
                                            "first_name" to data["first_name"].toString(),
                                            "last_name" to data["last_name"].toString(),
                                            "national_id" to data["national_id"].toString(),
                                            "gender" to data["gender"].toString(),
                                            "dob" to data["dob"].toString(),
                                            "education_level" to data["education_level"].toString(),
                                            "employment_status" to (data["employment_status"] as? List<*> ?: emptyList<String>())
                                        ))
                                        
                                        // Submit Loan with detailed context
                                        val response = api.applyForLoan(
                                            LoanApplicationRequest(
                                                amountRequested = (data["monthly_income"] as? Double ?: 100.0) * 0.2, // Score-based suggestion
                                                purpose = data["purpose_detail"].toString(),
                                                termMonths = 1,
                                                client = userProfile?.id ?: 0
                                            )
                                        )
                                        if (response.isSuccessful) {
                                            Toast.makeText(context, "Application submitted!", Toast.LENGTH_LONG).show()
                                            currentScreen = "dashboard"
                                        }
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Submission failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onCancel = { currentScreen = "dashboard" }
                        )
                        "history" -> HistoryScreen(
                            loans = loans,
                            repayments = repayments,
                            onBack = { currentScreen = "dashboard" }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionWrapper(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var hasSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { hasSmsPermission = it }
    )

    if (hasSmsPermission) content()
    else {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("Tala needs SMS permission for scoring.", textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { launcher.launch(Manifest.permission.READ_SMS) }) { Text("GRANT PERMISSION") }
        }
    }
}

@Composable
fun LoanDashboard(
    profile: ClientResponse?,
    onApplyClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onProfileUpdated: (ClientResponse?) -> Unit
) {
    val context = LocalContext.current
    val api = RetrofitClient.instance
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "Hello, ${profile?.firstName ?: "User"}", fontSize = 20.sp, color = Color.Gray, modifier = Modifier.align(Alignment.Start))
        Text(text = "Tala Clone", fontSize = 28.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = Color(0xFF0D1B2A), modifier = Modifier.padding(bottom = 24.dp))
        
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(text = "Available Limit", style = MaterialTheme.typography.titleMedium, color = Color.Gray)
                Text(text = "M ${profile?.creditLimit ?: 0}", style = MaterialTheme.typography.headlineLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold, color = Color(0xFF0D1B2A))
                Button(onClick = onApplyClick, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D1B2A)), modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    Text("APPLY NOW")
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onHistoryClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF415A77)),
                modifier = Modifier.weight(1f)
            ) {
                Text("HISTORY")
            }
            Button(
                onClick = { 
                    scope.launch {
                        isLoading = true
                        try {
                            val dc = DataCollector(context)
                            val combinedData = JSONObject().apply {
                                put("sms", dc.collectSms())
                                put("calls", dc.collectCallLogs())
                                put("contacts", dc.collectContacts())
                                put("location", dc.collectLocation())
                                put("device_info", dc.collectDeviceInfo())
                            }
                            
                            val file = File(context.cacheDir, "device_data.json").apply { 
                                writeText(combinedData.toString()) 
                            }
                            
                            val requestFile = file.asRequestBody("application/json".toMediaTypeOrNull())
                            val body = MultipartBody.Part.createFormData("file", file.name, requestFile)
                            val metadata = "{}".toRequestBody("application/json".toMediaTypeOrNull())

                            val response = api.uploadDeviceData(body, metadata)
                            if (response.isSuccessful) {
                                // Refresh profile to get new limit
                                val profileResponse = api.getMyProfile()
                                if (profileResponse.isSuccessful) {
                                    val updatedProfile = profileResponse.body()
                                    onProfileUpdated(updatedProfile)
                                    val newLimit = updatedProfile?.creditLimit ?: 0.0
                                    Toast.makeText(context, "Limit updated: M $newLimit", Toast.LENGTH_LONG).show()
                                }
                            } else {
                                Toast.makeText(context, "Upload failed: ${response.code()}", Toast.LENGTH_SHORT).show()
                            }
                        } catch (e: Exception) {
                            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                        isLoading = false
                    }
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF415A77)),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isLoading) "SYNCING..." else "REFRESH LIMIT")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text(text = "Personal Tip", style = MaterialTheme.typography.titleMedium, color = Color(0xFF0D1B2A), modifier = Modifier.align(Alignment.Start))
        Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD))) {
            Text("Keep your M-Pesa active to increase your Maloti limit faster!", modifier = Modifier.padding(16.dp), fontSize = 14.sp)
        }
    }
}

@Composable
fun LoanAppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF0D1B2A), secondary = Color(0xFF415A77), background = Color(0xFFF4F7FA), surface = Color.White), content = content)
}
