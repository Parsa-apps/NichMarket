package com.parsaapps.nichmarket.ui.screens.account

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.parsaapps.nichmarket.R
import com.parsaapps.nichmarket.Graph
import com.parsaapps.nichmarket.auth.AuthSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

data class AccountUiState(
    val loading: Boolean = true,
    val session: AuthSession? = null,
    val message: String? = null,
    val success: Boolean? = null
)

class AccountViewModel : ViewModel() {
    private val _state = MutableStateFlow(AccountUiState())
    val state = _state
    private var authSubmissionInProgress = false

    init {
        viewModelScope.launch {
            val session = Graph.auth.currentSession()
            _state.value = AccountUiState(loading = false, session = session)
        }
    }

    fun signIn(email: String, password: String) = submit { Graph.auth.signIn(email, password) }
    fun signUp(name: String, email: String, password: String) =
        submit { Graph.auth.signUp(email, password, name) }

    fun syncNow() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null, success = null)
            val result = runCatching { Graph.sync.sync() }
                .getOrElse { com.parsaapps.nichmarket.sync.SyncResult(false, "همگام‌سازی انجام نشد؛ اتصال اینترنت را بررسی کنید.") }
            _state.value = _state.value.copy(
                loading = false,
                message = result.message,
                success = result.success
            )
        }
    }

    fun recoverPassword(email: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null, success = null)
            val result = Graph.auth.recoverPassword(email)
            _state.value = _state.value.copy(
                loading = false,
                message = result.message,
                success = result.success
            )
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null, success = null)
            val result = Graph.auth.signOut()
            _state.value = AccountUiState(
                loading = false,
                message = result.message,
                success = result.success
            )
        }
    }

    private fun submit(action: suspend () -> com.parsaapps.nichmarket.auth.AuthOperationResult) {
        // Guard at ViewModel level as well as disabling the button in Compose;
        // rapid taps must never launch concurrent signup/sign-in requests.
        if (authSubmissionInProgress) return
        authSubmissionInProgress = true
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null, success = null)
            try {
                val result = runCatching { action() }.getOrElse {
                    com.parsaapps.nichmarket.auth.AuthOperationResult(
                        message = "ارتباط با سرور برقرار نشد. اینترنت را بررسی و دوباره تلاش کنید.",
                        success = false
                    )
                }
                val currentSession = result.session ?: runCatching { Graph.auth.currentSession() }.getOrNull()
                _state.value = AccountUiState(
                    loading = false,
                    session = currentSession,
                    message = result.message,
                    success = result.success
                )
            } finally {
                authSubmissionInProgress = false
            }
        }
    }
}

private val AccountNavy = Color(0xFF0B1730)
private val AccountNavyLight = Color(0xFF162E4B)
private val AccountGold = Color(0xFFF1CA78)
private val AccountEmerald = Color(0xFF087F65)
private val AccountMint = Color(0xFFA8F0D8)
private val AccountEmail = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

@Composable
private fun ParsaAccountHero(signedIn: Boolean) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(AccountNavy, AccountNavyLight, AccountNavy)))
            .border(1.dp, AccountGold.copy(alpha = 0.35f), shape)
            .padding(horizontal = 24.dp, vertical = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.parsa_apps_logo),
                contentDescription = "لوگوی پارسا اپس",
                modifier = Modifier.size(112.dp)
            )
            Text(
                text = "حساب پارسا اپس",
                color = AccountGold,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (signedIn) "حساب نیچ‌مارکت شما" else "به نیچ‌مارکت خوش آمدید",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "علاقه‌مندی‌ها و کارنامه‌هایتان، همراه شما در هر دستگاه.",
                color = Color(0xFFD8E3F0),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "پارسا اپس  •  تجربه یادگیری شخصی",
                color = AccountMint,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun AccountScreen(accountLoginRequest: Int = 0) {
    val vm: AccountViewModel = viewModel()
    val state by vm.state.collectAsState()
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var registerMode by remember { mutableStateOf(false) }
    var recoveryMode by remember { mutableStateOf(false) }
    LaunchedEffect(accountLoginRequest) {
        if (accountLoginRequest > 0) {
            registerMode = false
            recoveryMode = false
            password = ""
            confirmation = ""
            showPassword = false
        }
    }
    val session = state.session
    val isEmailValid = email.matches(AccountEmail)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AccountEmerald,
        cursorColor = AccountEmerald
    )

    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ParsaAccountHero(signedIn = session != null)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (state.loading) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                        Text("لطفاً کمی صبر کنید…", modifier = Modifier.align(Alignment.CenterHorizontally),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else if (session != null) {
                        Text("خوش آمدید", style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold)
                        Text(session.email, style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = vm::syncNow, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = AccountEmerald, contentColor = Color.White)) {
                            Text("همگام‌سازی کارنامه و علاقه‌مندی‌ها")
                        }
                        OutlinedButton(onClick = vm::signOut, modifier = Modifier.fillMaxWidth()) {
                            Text("خروج از حساب")
                        }
                    } else {
                        if (!recoveryMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!registerMode) {
                                    Button(onClick = {}, modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = AccountEmerald, contentColor = Color.White)) {
                                        Text("ورود")
                                    }
                                    OutlinedButton(onClick = { registerMode = true; showPassword = false },
                                        modifier = Modifier.weight(1f)) { Text("ثبت‌نام") }
                                } else {
                                    OutlinedButton(onClick = { registerMode = false; confirmation = ""; showPassword = false },
                                        modifier = Modifier.weight(1f)) { Text("ورود") }
                                    Button(onClick = {}, modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = AccountEmerald, contentColor = Color.White)) {
                                        Text("ثبت‌نام")
                                    }
                                }
                            }
                        }
                        Text(
                            if (recoveryMode) "بازیابی رمز عبور" else if (registerMode) "حساب جدید بسازید" else "وارد حساب خود شوید",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (recoveryMode) "نشانی ایمیل حساب خود را وارد کنید تا لینک تنظیم رمز جدید برایتان ارسال شود."
                            else if (registerMode) "برای شروع، نام و ایمیل خود را وارد کنید."
                            else "برای ادامه، اطلاعات حساب خود را وارد کنید.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (registerMode && !recoveryMode) {
                            OutlinedTextField(
                                value = displayName, onValueChange = { displayName = it },
                                label = { Text("نام و نام خانوادگی یا نام نمایشی") },
                                modifier = Modifier.fillMaxWidth(), singleLine = true,
                                shape = RoundedCornerShape(16.dp), colors = fieldColors
                            )
                        }
                        OutlinedTextField(
                            value = email, onValueChange = { email = it.trim() },
                            label = { Text("نشانی ایمیل") },
                            placeholder = { Text("name@example.com") },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            shape = RoundedCornerShape(16.dp), colors = fieldColors,
                            isError = email.isNotEmpty() && !isEmailValid
                        )
                        if (!recoveryMode) {
                            OutlinedTextField(
                                value = password, onValueChange = { password = it },
                                label = { Text("رمز عبور") },
                                supportingText = { Text("حداقل ۸ کاراکتر") },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    TextButton(onClick = { showPassword = !showPassword }) {
                                        Text(if (showPassword) "پنهان" else "نمایش")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(), singleLine = true,
                                shape = RoundedCornerShape(16.dp), colors = fieldColors
                            )
                            if (registerMode) {
                                OutlinedTextField(
                                    value = confirmation, onValueChange = { confirmation = it },
                                    label = { Text("تکرار رمز عبور") },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    visualTransformation = PasswordVisualTransformation(),
                                    isError = confirmation.isNotEmpty() && confirmation != password,
                                    supportingText = { if (confirmation.isNotEmpty() && confirmation != password) Text("رمزها یکسان نیستند.") },
                                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                                    shape = RoundedCornerShape(16.dp), colors = fieldColors
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (recoveryMode) vm.recoverPassword(email)
                                else if (registerMode) vm.signUp(displayName, email, password)
                                else vm.signIn(email, password)
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccountEmerald, contentColor = Color.White),
                            enabled = !state.loading && isEmailValid &&
                                (recoveryMode || (password.length >= 8 &&
                                    (!registerMode || (displayName.isNotBlank() && confirmation == password))))
                        ) {
                            Text(if (recoveryMode) "ارسال لینک بازیابی"
                                else if (registerMode) "ساخت حساب پارسا اپس"
                                else "ورود به حساب",
                                fontWeight = FontWeight.Bold)
                        }
                        if (recoveryMode) {
                            TextButton(onClick = { recoveryMode = false; registerMode = false },
                                modifier = Modifier.fillMaxWidth()) { Text("بازگشت به ورود") }
                        } else if (!registerMode) {
                            TextButton(onClick = { recoveryMode = true; password = ""; confirmation = ""; showPassword = false },
                                modifier = Modifier.fillMaxWidth()) { Text("رمز عبور را فراموش کرده‌اید؟") }
                        }
                    }

                    state.message?.let { message ->
                        val successful = state.success == true
                        val container = when (state.success) {
                            true -> MaterialTheme.colorScheme.primaryContainer
                            false -> MaterialTheme.colorScheme.errorContainer
                            null -> MaterialTheme.colorScheme.secondaryContainer
                        }
                        val content = when (state.success) {
                            true -> MaterialTheme.colorScheme.onPrimaryContainer
                            false -> MaterialTheme.colorScheme.onErrorContainer
                            null -> MaterialTheme.colorScheme.onSecondaryContainer
                        }
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = container)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (successful) Icons.Filled.CheckCircle else if (state.success == false) Icons.Filled.Warning else Icons.Filled.Info,
                                    contentDescription = null, tint = content)
                                Text(message, modifier = Modifier.weight(1f), color = content,
                                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            Text("طراحی و توسعه توسط پارسا اپس", modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
        }
    }
}
