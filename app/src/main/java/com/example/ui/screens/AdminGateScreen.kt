package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassLoadingView
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.GlassSecondaryButton
import com.example.ui.components.GlassWaterBackground
import com.example.ui.theme.BorderGrey
import com.example.ui.theme.BorderGreyStrong
import com.example.ui.theme.DarkGrey
import com.example.ui.theme.DeepBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.viewmodel.AdminSessionState

@Composable
fun AdminGateScreen(
    sessionState: AdminSessionState,
    feedback: String?,
    busy: Boolean,
    onRetryCheck: () -> Unit,
    onInitializePassword: (String, String) -> Unit,
    onUnlock: (String) -> Unit,
    onRotatePassword: (String, String) -> Unit,
    onExit: () -> Unit
) {
    BackHandler { onExit() }

    GlassWaterBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            // Back button
            IconButton(
                onClick = onExit,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .clip(CircleShape)
                    .background(PureWhite)
                    .border(1.dp, BorderGrey, CircleShape)
                    .testTag("admin_gate_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Return to app",
                    tint = ElectricBlue
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (sessionState) {
                    AdminSessionState.Checking -> {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            GlassLoadingView(label = "Verifying administrator clearance...")
                        }
                    }

                    AdminSessionState.Unauthorized -> {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            accentGlow = DeepBlack
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Block,
                                    contentDescription = "Restricted",
                                    tint = DeepBlack,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Administrator Access Restricted",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = DeepBlack,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Your signed-in Google account is not registered in the Max Task administrator list. Access is enforced by Cloud Firestore security rules.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DarkGrey,
                                    textAlign = TextAlign.Center
                                )
                                GlassSecondaryButton(
                                    text = "Return to Dashboard",
                                    accentColor = ElectricBlue,
                                    onClick = onExit,
                                    testTagName = "unauthorized_return_button",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    is AdminSessionState.Error -> {
                        GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = DeepBlack) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Verification Error",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = DeepBlack
                                )
                                Text(
                                    text = sessionState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DarkGrey,
                                    textAlign = TextAlign.Center
                                )
                                GlassPrimaryButton(
                                    text = "Retry Verification",
                                    onClick = onRetryCheck,
                                    testTagName = "admin_retry_button",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    AdminSessionState.NeedsInitialPasswordSetup -> {
                        var pass by remember { mutableStateOf("") }
                        var confirm by remember { mutableStateOf("") }
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            accentGlow = ElectricBlue
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = "Initial Admin Vault Setup",
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "Initialize Admin Vault",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = DeepBlack
                                )
                                Text(
                                    text = "First-run administrator setup. Set your initial vault password (stored strictly as a salted PBKDF2-HMAC-SHA256 hash in Cloud Firestore, never inside the APK). First login will require rotating to a permanent password.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkGrey,
                                    textAlign = TextAlign.Center
                                )
                                FeedbackBox(feedback)
                                PasswordGlassInput(
                                    value = pass,
                                    onValueChange = { pass = it },
                                    label = "Initial Vault Password (min 6 chars)",
                                    testTag = "admin_init_pass_input"
                                )
                                PasswordGlassInput(
                                    value = confirm,
                                    onValueChange = { confirm = it },
                                    label = "Confirm Initial Password",
                                    testTag = "admin_init_confirm_input"
                                )
                                GlassPrimaryButton(
                                    text = "Save Hashed Credential",
                                    icon = Icons.Rounded.Key,
                                    loading = busy,
                                    enabled = pass.length >= 6 && confirm == pass && !busy,
                                    testTagName = "admin_init_save_button",
                                    onClick = { onInitializePassword(pass, confirm) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    is AdminSessionState.Locked -> {
                        var pass by remember { mutableStateOf("") }
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            accentGlow = ElectricBlue
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Admin Vault Locked",
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "Secret Admin Vault",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = DeepBlack
                                )
                                Text(
                                    text = "Authorized administrator account verified. Enter your vault passphrase to decrypt Command Center.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkGrey,
                                    textAlign = TextAlign.Center
                                )
                                FeedbackBox(feedback)
                                PasswordGlassInput(
                                    value = pass,
                                    onValueChange = { pass = it },
                                    label = "Admin Passphrase",
                                    testTag = "admin_unlock_pass_input"
                                )
                                GlassPrimaryButton(
                                    text = "Unlock Command Center",
                                    icon = Icons.Rounded.AdminPanelSettings,
                                    loading = busy,
                                    enabled = pass.isNotBlank() && !busy,
                                    testTagName = "admin_unlock_button",
                                    onClick = { onUnlock(pass) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    is AdminSessionState.MustChangePassword -> {
                        var newPass by remember { mutableStateOf("") }
                        var confirmPass by remember { mutableStateOf("") }
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            elevated = true,
                            accentGlow = ElectricBlue
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = "Password Rotation Required",
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "Mandatory Password Change",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = DeepBlack,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Security Policy: Replace the initial admin password with a new permanent passphrase (at least 8 characters) before accessing the Admin Dashboard.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkGrey,
                                    textAlign = TextAlign.Center
                                )
                                FeedbackBox(feedback)
                                PasswordGlassInput(
                                    value = newPass,
                                    onValueChange = { newPass = it },
                                    label = "New Permanent Password (min 8 chars)",
                                    testTag = "admin_rotate_pass_input"
                                )
                                PasswordGlassInput(
                                    value = confirmPass,
                                    onValueChange = { confirmPass = it },
                                    label = "Confirm New Password",
                                    testTag = "admin_rotate_confirm_input"
                                )
                                GlassPrimaryButton(
                                    text = "Update Password & Enter",
                                    icon = Icons.Rounded.Key,
                                    loading = busy,
                                    enabled = newPass.length >= 8 && confirmPass == newPass && !busy,
                                    testTagName = "admin_rotate_save_button",
                                    onClick = { onRotatePassword(newPass, confirmPass) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    AdminSessionState.Unlocked -> Unit
                }
            }
        }
    }
}

@Composable
private fun FeedbackBox(feedback: String?) {
    if (!feedback.isNullOrBlank()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SoftWhite)
                .border(1.dp, DeepBlack.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Text(
                text = feedback,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = DeepBlack
            )
        }
    }
}

@Composable
private fun PasswordGlassInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    testTag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = DarkGrey) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ElectricBlue,
            unfocusedBorderColor = BorderGreyStrong,
            focusedContainerColor = PureWhite,
            unfocusedContainerColor = SoftWhite,
            focusedTextColor = DeepBlack,
            unfocusedTextColor = DeepBlack,
            focusedLabelColor = ElectricBlue,
            unfocusedLabelColor = DarkGrey,
            cursorColor = ElectricBlue
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}
