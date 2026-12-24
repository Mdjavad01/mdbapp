package com.mrdastbaaf.mdbapp.features.auth.presentation.login

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mrdastbaaf.mdbapp.R
import com.mrdastbaaf.mdbapp.core.ui.component.AuthHeader
import com.mrdastbaaf.mdbapp.core.ui.component.GradientButton
import com.mrdastbaaf.mdbapp.core.ui.state.UiMessage
import com.mrdastbaaf.mdbapp.core.ui.theme.MdbTheme
import com.mrdastbaaf.mdbapp.core.ui.theme.Spacing

/**
 * Step one of sign-in.
 *
 * Two methods share this screen (v1.7.11):
 *  - **OTP** (default): the phone number. The field never rewrites what the user
 *    types — Persian digits are accepted as-is and normalised on submit by
 *    `PhoneNormalizer`, which is the same conversion the server requires
 *    (`^09[0-9]{9}$`, ASCII only).
 *  - **Password**: for overseas students whose number cannot receive Iranian
 *    SMS. Identifier (phone with any country code / email / username) + the
 *    password they set on the site. The password field has a show/hide toggle.
 *
 * The `contentType = PhoneNumber` hint lets the platform offer the user's own
 * number from the autofill sheet instead of making them type it.
 */
@Composable
fun LoginScreen(
    onOtpRequested: (phone: String, isRegistered: Boolean, smsWarning: String?) -> Unit,
    onSignedIn: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is LoginEvent.OtpRequested -> {
                    keyboard?.hide()
                    onOtpRequested(event.phone, event.isRegistered, event.smsWarning)
                }
                is LoginEvent.SignedIn -> {
                    keyboard?.hide()
                    onSignedIn()
                }
            }
        }
    }

    LoginContent(
        state = state,
        onMethodChange = viewModel::onMethodChange,
        onPhoneChange = viewModel::onPhoneChange,
        onIdentifierChange = viewModel::onIdentifierChange,
        onPasswordChange = viewModel::onPasswordChange,
        onSubmit = {
            keyboard?.hide()
            viewModel.onSubmit()
        },
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun LoginContent(
    state: LoginUiState,
    onMethodChange: (LoginMethod) -> Unit,
    onPhoneChange: (String) -> Unit,
    onIdentifierChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    // One entrance animation, played once. The card rises into place rather
    // than appearing, which is what makes the first frame feel finished.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val isPassword = state.method == LoginMethod.PASSWORD

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .imePadding(),
    ) {
        AuthHeader(
            title = stringResource(R.string.auth_brand_name),
            subtitle = stringResource(
                if (isPassword) R.string.auth_password_subtitle else R.string.auth_login_subtitle,
            ),
        )

        AnimatedVisibility(
            visible = entered,
            enter = fadeIn(tween(durationMillis = 320)) +
                slideInVertically(tween(durationMillis = 420)) { height -> height / 8 },
        ) {
            Column(
                modifier = Modifier
                    .offset(y = (-Spacing.xxl))
                    .padding(horizontal = Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        Text(
                            text = stringResource(
                                if (isPassword) R.string.auth_password_title else R.string.auth_login_title,
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )

                        LoginMethodToggle(selected = state.method, onSelect = onMethodChange)

                        if (isPassword) {
                            PasswordLoginFields(
                                state = state,
                                onIdentifierChange = onIdentifierChange,
                                onPasswordChange = onPasswordChange,
                                onSubmit = onSubmit,
                            )
                        } else {
                            OutlinedTextField(
                                value = state.phoneInput,
                                onValueChange = onPhoneChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentType = ContentType.PhoneNumber },
                                label = { Text(stringResource(R.string.auth_phone_label)) },
                                placeholder = { Text(stringResource(R.string.auth_phone_hint)) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                isError = state.errorMessage != null,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.Normal,
                                ),
                                colors = authFieldColors(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                            )
                        }

                        AnimatedVisibility(visible = state.errorMessage != null) {
                            Text(
                                text = state.errorMessage?.asString().orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        GradientButton(
                            text = stringResource(
                                if (isPassword) R.string.auth_password_submit else R.string.auth_request_code,
                            ),
                            onClick = onSubmit,
                            enabled = state.canSubmit,
                            isLoading = state.isSubmitting,
                        )
                    }
                }

                Text(
                    text = stringResource(
                        if (isPassword) R.string.auth_password_forgot else R.string.auth_login_note,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.sm),
                )

                Spacer(Modifier.height(Spacing.xl))
            }
        }
    }
}

/** v1.7.11: انتخاب روش ورود — کد پیامکی یا رمز عبور. */
@Composable
private fun LoginMethodToggle(
    selected: LoginMethod,
    onSelect: (LoginMethod) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LoginMethodToggleItem(
            text = stringResource(R.string.auth_method_otp),
            selected = selected == LoginMethod.OTP,
            onClick = { onSelect(LoginMethod.OTP) },
            modifier = Modifier.weight(1f),
        )
        LoginMethodToggleItem(
            text = stringResource(R.string.auth_method_password),
            selected = selected == LoginMethod.PASSWORD,
            onClick = { onSelect(LoginMethod.PASSWORD) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LoginMethodToggleItem(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent,
            )
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
        )
    }
}

/** v1.7.11: دو فیلد ورود با رمز — شناسه (موبایل/ایمیل/نام کاربری) و رمز عبور. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun PasswordLoginFields(
    state: LoginUiState,
    onIdentifierChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    var passwordVisible by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = state.identifierInput,
        onValueChange = onIdentifierChange,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentType = ContentType.Username },
        label = { Text(stringResource(R.string.auth_identifier_label)) },
        placeholder = { Text(stringResource(R.string.auth_identifier_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        isError = state.errorMessage != null,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Normal),
        colors = authFieldColors(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next,
        ),
    )

    OutlinedTextField(
        value = state.passwordInput,
        onValueChange = onPasswordChange,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentType = ContentType.Password },
        label = { Text(stringResource(R.string.auth_password_label)) },
        placeholder = { Text(stringResource(R.string.auth_password_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        isError = state.errorMessage != null,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Normal),
        colors = authFieldColors(),
        visualTransformation = if (passwordVisible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        trailingIcon = {
            TextButton(onClick = { passwordVisible = !passwordVisible }) {
                Text(
                    text = stringResource(
                        if (passwordVisible) R.string.auth_password_hide else R.string.auth_password_show,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
    )
}

@Composable
private fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    // The example is a hint, not content.
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Preview(name = "ورود", showBackground = true, locale = "fa")
@Composable
private fun LoginPreview() {
    MdbTheme {
        LoginContent(
            state = LoginUiState(phoneInput = "09123456789"),
            onMethodChange = {},
            onPhoneChange = {},
            onIdentifierChange = {},
            onPasswordChange = {},
            onSubmit = {},
        )
    }
}

@Preview(name = "ورود — خطا", showBackground = true, locale = "fa")
@Composable
private fun LoginErrorPreview() {
    MdbTheme {
        LoginContent(
            state = LoginUiState(
                phoneInput = "123",
                errorMessage = UiMessage.Res(R.string.auth_phone_invalid),
            ),
            onMethodChange = {},
            onPhoneChange = {},
            onIdentifierChange = {},
            onPasswordChange = {},
            onSubmit = {},
        )
    }
}

@Preview(name = "ورود با رمز عبور", showBackground = true, locale = "fa")
@Composable
private fun LoginPasswordPreview() {
    MdbTheme {
        LoginContent(
            state = LoginUiState(
                method = LoginMethod.PASSWORD,
                identifierInput = "name@example.com",
                passwordInput = "secret",
            ),
            onMethodChange = {},
            onPhoneChange = {},
            onIdentifierChange = {},
            onPasswordChange = {},
            onSubmit = {},
        )
    }
}
