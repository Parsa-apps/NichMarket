package com.parsaapps.nichmarket.ui.screens.account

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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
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

@Composable
fun AccountScreen() {
    val vm: AccountViewModel = viewModel()
    val state by vm.state.collectAsState()
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var registerMode by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "حساب کاربری نیچ‌مارکت",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "با حساب کاربری، علاقه‌مندی‌ها و کارنامه آزمون‌ها را بین دستگاه‌های خود همگام کنید.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(22.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (state.loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                    Text(
                        "در حال بررسی حساب کاربری…",
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (state.session != null) {
                    Text("خوش آمدید 👋", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(state.session!!.email, style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = vm::syncNow, modifier = Modifier.fillMaxWidth(), enabled = !state.loading) {
                        Text("همگام‌سازی علاقه‌مندی‌ها و کارنامه")
                    }
                    OutlinedButton(onClick = vm::signOut, modifier = Modifier.fillMaxWidth(), enabled = !state.loading) {
                        Text("خروج از حساب")
                    }
                } else {
                    if (registerMode) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("نام نمایشی") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it.trim() },
                        label = { Text("ایمیل") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("رمز عبور (حداقل ۸ کاراکتر)") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            if (registerMode) vm.signUp(displayName, email, password)
                            else vm.signIn(email, password)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.loading &&
                            email.matches(Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")) &&
                            password.length >= 8 &&
                            (!registerMode || displayName.isNotBlank())
                    ) {
                        Text(if (registerMode) "ساخت حساب کاربری" else "ورود به حساب")
                    }
                    OutlinedButton(
                        onClick = {
                            registerMode = !registerMode
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.loading
                    ) {
                        Text(if (registerMode) "قبلاً حساب دارم؛ ورود" else "ایجاد حساب جدید")
                    }
                    if (!registerMode) {
                        OutlinedButton(
                            onClick = { vm.recoverPassword(email) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = email.matches(Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")) && !state.loading
                        ) {
                            Text("فراموشی رمز عبور")
                        }
                    }
                }

                state.message?.let { message ->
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
                    val icon = when (state.success) {
                        true -> Icons.Filled.CheckCircle
                        false -> Icons.Filled.Warning
                        null -> Icons.Filled.Info
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = container)
                    ) {
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(icon, contentDescription = null, tint = content)
                            Text(
                                message,
                                color = content,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
