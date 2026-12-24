package com.zei3d.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ZeiAccountScreen(
    dark: Boolean,
    accent: Color,
    onBack: () -> Unit
) {
    var mode by remember { mutableStateOf("Login") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    val fg = if (dark) Color.White else Color(0xFF20313A)
    val muted = fg.copy(alpha = .68f)
    val panel = if (dark) Color(0xFF303030) else Color.White

    Column(
        Modifier.fillMaxSize().background(if (dark) Color(0xFF282828) else Color(0xFFD6D6D6)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(color = panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp)) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Zei3D Account", color = accent, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Sign in to sync your account and projects when the account service becomes available.", color = muted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Login", "Make Account", "Forgot Password").forEach { item ->
                        TextButton(onClick = { mode = item }) {
                            Text(item, color = if (mode == item) accent else muted, fontSize = 11.sp)
                        }
                    }
                }
                Text(if (mode == "Login") "Email" else "Email address", color = fg, fontSize = 11.sp)
                OutlinedTextField(value = email, onValueChange = { email = it.trim() }, singleLine = true, modifier = Modifier.fillMaxWidth(), placeholder = { Text("name@example.com") })
                if (mode != "Forgot Password") {
                    Text("Password", color = fg, fontSize = 11.sp)
                    OutlinedTextField(value = password, onValueChange = { password = it }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), placeholder = { Text("Password") })
                }
                if (mode == "Make Account") {
                    Text("Confirm password", color = fg, fontSize = 11.sp)
                    OutlinedTextField(value = confirmPassword, onValueChange = { confirmPassword = it }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), placeholder = { Text("Repeat password") })
                }
                Surface(color = if (dark) Color(0xFF3B3427) else Color(0xFFFFF3D8), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        "Secure authentication is not connected yet. This form does not send or store your email or password. Do not enter a password used for another account.",
                        color = if (dark) Color(0xFFFFD99A) else Color(0xFF694B13),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                    Text(when (mode) { "Make Account" -> "Create Account"; "Forgot Password" -> "Send Reset Link"; else -> "Login" })
                }
                TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Not now · Back to Zei3D", color = accent)
                }
            }
        }
    }
}
