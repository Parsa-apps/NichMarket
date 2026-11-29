package com.parsaapps.nichmarket.ui.screens.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
    val message: String? = null
)

class AccountViewModel : ViewModel() {
    private val _state = MutableStateFlow(AccountUiState())
    val state = _state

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
            _state.value = _state.value.copy(loading = true, message = null)
            val result = Graph.sync.sync()
            _state.value = _state.value.copy(loading = false, message = result.message)
        }
    }

    fun recoverPassword(email: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null)
            val result = Graph.auth.recoverPassword(email)
            _state.value = _state.value.copy(loading = false, message = result.message)
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null)
            Graph.auth.signOut()
            _state.value = AccountUiState(loading = false, message = "از حساب خارج شدید.")
        }
    }

    private fun submit(action: suspend () -> com.parsaapps.nichmarket.auth.AuthOperationResult) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null)
            val result = action()
            _state.value = AccountUiState(
                loading = false,
                session = result.session ?: Graph.auth.currentSession(),
                message = result.message
            )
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
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("حساب کاربری نیچ‌مارکت", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "با حساب کاربری، در مراحل بعدی می‌توانید اطلاعات آزمون‌ها و علاقه‌مندی‌ها را بین دستگاه‌ها همگام کنید.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.loading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                } else if (state.session != null) {
                    Text("خوش آمدید", style = MaterialTheme.typography.titleLarge)
                    Text(state.session!!.email, style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = vm::syncNow, modifier = Modifier.fillMaxWidth()) {
                        Text("همگام‌سازی بوکمارک و کارنامه")
                    }
                    OutlinedButton(onClick = vm::signOut, modifier = Modifier.fillMaxWidth()) {
                        Text("خروج از حساب")
                    }
                } else {
                    if (registerMode) {
                        OutlinedTextField(
                            value = displayName, onValueChange = { displayName = it },
                            label = { Text("نام نمایشی") }, modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = email, onValueChange = { email = it },
                        label = { Text("ایمیل") }, modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = password, onValueChange = { password = it },
                        label = { Text("رمز عبور (حداقل ۸ کاراکتر)") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(), singleLine = true
                    )
                    Button(
                        onClick = {
                            if (registerMode) vm.signUp(displayName, email, password)
                            else vm.signIn(email, password)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.loading
                    ) {
                        Text(if (registerMode) "ساخت حساب" else "ورود")
                    }
                    OutlinedButton(
                        onClick = { registerMode = !registerMode },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (registerMode) "قبلاً حساب دارم؛ ورود" else "حساب جدید بساز")
                    }
                    if (!registerMode) {
                        OutlinedButton(
                            onClick = { vm.recoverPassword(email) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = email.contains("@") && !state.loading
                        ) {
                            Text("فراموشی رمز عبور")
                        }
                    }
                }
                state.message?.let {
                    Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
