package com.example.loanclone

import com.google.gson.annotations.SerializedName
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

interface ApiService {
    @POST("api/auth/request_otp/")
    suspend fun requestOtp(@Body data: Map<String, String>): Response<Map<String, String>>

    @POST("api/auth/verify_otp/")
    suspend fun verifyOtp(@Body data: Map<String, String>): Response<AuthResponse>

    @POST("api/auth/set_pin/")
    suspend fun setPin(@Body data: Map<String, String>): Response<Map<String, String>>

    @POST("api/auth/login_with_pin/")
    suspend fun loginWithPin(@Body data: Map<String, String>): Response<AuthResponse>

    @GET("api/clients/me/")
    suspend fun getMyProfile(): Response<ClientResponse>

    @PATCH("api/clients/update_profile/")
    suspend fun updateProfile(@Body data: Map<String, Any>): Response<ClientResponse>

    @POST("api/loan-applications/")
    suspend fun applyForLoan(@Body application: LoanApplicationRequest): Response<LoanApplicationResponse>

    @POST("api/loan-applications/{id}/pay/")
    suspend fun triggerPayment(
        @Path("id") loanId: Int,
        @Body paymentDetails: PaymentRequest,
    ): Response<MpesaResponse>

    @GET("api/loan-applications/")
    suspend fun getMyLoans(): Response<List<LoanApplicationResponse>>

    @GET("api/repayments/")
    suspend fun getMyRepayments(): Response<List<RepaymentResponse>>

    @Multipart
    @POST("api/device-uploads/")
    suspend fun uploadDeviceData(
        @Part file: MultipartBody.Part,
        @Part("metadata") metadata: RequestBody
    ): Response<Unit>
}

data class AuthResponse(
    val access: String,
    val refresh: String,
    @SerializedName("is_new_user") val isNewUser: Boolean,
    @SerializedName("has_pin") val hasPin: Boolean
)

data class LoanApplicationRequest(
    @SerializedName("amount_requested") val amountRequested: Double,
    val purpose: String,
    @SerializedName("term_months") val termMonths: Int,
    val client: Int
)

data class ClientResponse(
    val id: Int,
    @SerializedName("first_name") val firstName: String,
    @SerializedName("last_name") val lastName: String,
    @SerializedName("phone_number") val phoneNumber: String,
    @SerializedName("credit_limit") val creditLimit: Double
)

data class LoanApplicationResponse(
    val id: Int,
    val status: String,
    @SerializedName("amount_requested") val amountRequested: Double,
    @SerializedName("approved_amount") val approvedAmount: Double?,
    val purpose: String,
    @SerializedName("applied_at") val appliedAt: String,
    @SerializedName("due_date") val dueDate: String?,
    @SerializedName("penalty_amount") val penaltyAmount: Double?
)

data class RepaymentResponse(
    val id: Int,
    @SerializedName("loan_application") val loanId: Int,
    @SerializedName("amount_paid") val amountPaid: Double,
    @SerializedName("paid_on") val paidOn: String,
    @SerializedName("payment_reference") val reference: String
)

data class PaymentRequest(
    @SerializedName("phone_number") val phoneNumber: String,
    val amount: Double
)

data class MpesaResponse(
    @SerializedName("ResponseCode") val responseCode: String,
    @SerializedName("ResponseDescription") val responseDescription: String,
    @SerializedName("CheckoutRequestID") val checkoutRequestId: String
)
