package com.example.wallet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.UserProfileChangeRequest

@Composable
fun WalletAuthScreen(
    firebaseConfigured: Boolean,
    apiConfigured: Boolean,
    onSignedIn: () -> Unit
) {
    var creatingAccount by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Smart Loyalty", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("سجّل الدخول لعرض بطاقاتك الحقيقية وربطها بالمحافظ الرقمية.")

            if (!firebaseConfigured || !apiConfigured) {
                Text(
                    text = buildString {
                        append("يلزم إعداد التطبيق قبل تسجيل الدخول. ")
                        if (!firebaseConfigured) append("أضف إعدادات Firebase العامة إلى ملف .env المحلي ثم أعد بناء التطبيق. ")
                        if (!apiConfigured) append("أضف رابط HTTPS لخادم Wallet إلى WALLET_API_BASE_URL.")
                        append("لم يتم إنشاء بطاقة أو تسجيل دخول تجريبي.")
                    },
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                if (creatingAccount) {
                    OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                }
                OutlinedTextField(email, { email = it }, label = { Text("البريد الإلكتروني") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(
                    password,
                    { password = it },
                    label = { Text("كلمة المرور") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
                if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
                if (busy) CircularProgressIndicator()

                Button(
                    enabled = !busy && email.isNotBlank() && password.length >= 8 && (!creatingAccount || name.isNotBlank()),
                    onClick = {
                        busy = true
                        message = ""
                        val auth = FirebaseAuth.getInstance()
                        if (creatingAccount) {
                            auth.createUserWithEmailAndPassword(email.trim(), password)
                                .addOnCompleteListener { task ->
                                    val user = task.result?.user
                                    if (task.isSuccessful && user != null) {
                                        val profile = UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()
                                        user.updateProfile(profile).addOnCompleteListener {
                                            user.sendEmailVerification().addOnCompleteListener { verification ->
                                                auth.signOut()
                                                busy = false
                                                message = if (verification.isSuccessful) {
                                                    "أرسلنا رابط التحقق إلى بريدك. تحقّق منه ثم سجّل الدخول."
                                                } else {
                                                    "تم إنشاء الحساب، لكن تعذر إرسال رسالة التحقق. أعد المحاولة من Firebase."
                                                }
                                                creatingAccount = false
                                            }
                                        }
                                    } else {
                                        busy = false
                                        message = authError(task.exception)
                                    }
                                }
                        } else {
                            auth.signInWithEmailAndPassword(email.trim(), password)
                                .addOnCompleteListener { task ->
                                    val user = task.result?.user
                                    if (task.isSuccessful && user != null) {
                                        user.reload().addOnCompleteListener {
                                            val current = auth.currentUser
                                            if (current?.isEmailVerified == true) {
                                                onSignedIn()
                                            } else {
                                                current?.sendEmailVerification()
                                                auth.signOut()
                                                message = "تحقّق من بريدك أولاً. أرسلنا رابط تحقق جديد."
                                            }
                                            busy = false
                                        }
                                    } else {
                                        busy = false
                                        message = authError(task.exception)
                                    }
                                }
                        }
                    }
                ) {
                    Text(if (creatingAccount) "إنشاء حساب زبون" else "تسجيل الدخول")
                }
                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        creatingAccount = !creatingAccount
                        message = ""
                    }
                ) {
                    Text(if (creatingAccount) "لدي حساب بالفعل" else "إنشاء حساب جديد")
                }
                OutlinedButton(
                    enabled = !busy && email.isNotBlank(),
                    onClick = {
                        FirebaseAuth.getInstance().sendPasswordResetEmail(email.trim())
                            .addOnCompleteListener { task ->
                                message = if (task.isSuccessful) "إذا كان البريد مسجلاً، ستصلك رسالة لإعادة تعيين كلمة المرور."
                                else authError(task.exception)
                            }
                    }
                ) {
                    Text("إعادة تعيين كلمة المرور")
                }
            }
        }
    }
}

private fun authError(error: Exception?): String {
    val code = (error as? FirebaseAuthException)?.errorCode
    return when (code) {
        "ERROR_INVALID_EMAIL" -> "صيغة البريد الإلكتروني غير صحيحة."
        "ERROR_EMAIL_ALREADY_IN_USE" -> "يوجد حساب بهذا البريد بالفعل."
        "ERROR_WEAK_PASSWORD" -> "استخدم كلمة مرور أقوى."
        "ERROR_USER_NOT_FOUND", "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> "البريد أو كلمة المرور غير صحيحة."
        "ERROR_TOO_MANY_REQUESTS" -> "محاولات كثيرة. انتظر قليلاً ثم أعد المحاولة."
        else -> "تعذر إكمال الطلب. تحقق من إعداد Firebase والاتصال بالإنترنت."
    }
}
