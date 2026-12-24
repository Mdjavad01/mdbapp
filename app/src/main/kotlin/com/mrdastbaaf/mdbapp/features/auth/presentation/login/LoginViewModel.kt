package com.mrdastbaaf.mdbapp.features.auth.presentation.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mrdastbaaf.mdbapp.R
import com.mrdastbaaf.mdbapp.core.error.Failure
import com.mrdastbaaf.mdbapp.core.ui.state.UiMessage
import com.mrdastbaaf.mdbapp.core.ui.state.toUiMessage
import com.mrdastbaaf.mdbapp.core.util.PersianFormat
import com.mrdastbaaf.mdbapp.core.util.PhoneNormalizer
import com.mrdastbaaf.mdbapp.features.auth.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Sign-in entry point — two methods share the screen:
 *
 *  - **OTP** (default): the phone number. Holds the **raw** input rather than a
 *    normalised value. A Persian keyboard produces `۰۹۱۲…` and rewriting the field
 *    under the user's cursor as they type is worse than accepting it and
 *    normalising on submit — which is exactly what [PhoneNormalizer] exists for.
 *    The button's enabled state is driven by the normalised result.
 *
 *  - **Password** (v1.7.11 — bridge 1.7.30+): for overseas students whose number
 *    cannot receive Iranian SMS. The identifier is a phone (any country code),
 *    email or username and is passed through untouched apart from trimming; the
 *    server matches every phone shape itself. The password is never trimmed or
 *    normalised.
 */
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    private val _events = Channel<LoginEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun onMethodChange(method: LoginMethod) {
        if (_state.value.method == method) return
        _state.update { it.copy(method = method, errorMessage = null) }
    }

    fun onPhoneChange(raw: String) {
        // Cap the length so a paste of something enormous cannot be typed into
        // the field; the real validation happens on submit.
        val capped = raw.take(MAX_PHONE_LENGTH)
        _state.update { it.copy(phoneInput = capped, errorMessage = null) }
    }

    /** v1.7.11: شناسهٔ ورود با رمز (موبایل/ایمیل/نام کاربری) — فقط طول سقف‌دار می‌شود. */
    fun onIdentifierChange(raw: String) {
        val capped = raw.take(MAX_IDENTIFIER_LENGTH)
        _state.update { it.copy(identifierInput = capped, errorMessage = null) }
    }

    /** v1.7.11: رمز عبور خام — هیچ دستکاری/trim‌ای اینجا انجام نمی‌شود. */
    fun onPasswordChange(raw: String) {
        val capped = raw.take(MAX_PASSWORD_LENGTH)
        _state.update { it.copy(passwordInput = capped, errorMessage = null) }
    }

    fun onSubmit() {
        val current = _state.value
        if (current.isSubmitting) return

        when (current.method) {
            LoginMethod.OTP -> submitOtp(current)
            LoginMethod.PASSWORD -> submitPassword(current)
        }
    }

    private fun submitOtp(current: LoginUiState) {
        val normalized = PhoneNormalizer.normalize(current.phoneInput)
        if (normalized == null) {
            _state.update { it.copy(errorMessage = UiMessage.Res(R.string.auth_phone_invalid)) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true, errorMessage = null) }

            authRepository.requestOtp(normalized)
                .onSuccess { result ->
                    _state.update { it.copy(isSubmitting = false) }
                    _events.send(
                        LoginEvent.OtpRequested(
                            phone = normalized,
                            isRegistered = result.isRegistered,
                            message = result.message,
                            smsWarning = result.smsWarning,
                        ),
                    )
                }
                .onFailure { throwable ->
                    val failure = throwable as? Failure ?: Failure.Unknown(cause = throwable)
                    _state.update {
                        it.copy(
                            isSubmitting = false,
                            // The bridge's Persian rate-limit and role messages are
                            // far more specific than anything we could synthesise,
                            // so they are shown verbatim.
                            errorMessage = failure.toUiMessage(),
                        )
                    }
                }
        }
    }

    private fun submitPassword(current: LoginUiState) {
        val identifier = current.identifierInput.trim()
        val password = current.passwordInput
        if (identifier.isEmpty() || password.isEmpty()) {
            _state.update { it.copy(errorMessage = UiMessage.Res(R.string.auth_password_required)) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true, errorMessage = null) }

            authRepository.loginWithPassword(identifier, password)
                .onSuccess { profile ->
                    _state.update { it.copy(isSubmitting = false) }
                    _events.send(LoginEvent.SignedIn(profile.fullName))
                }
                .onFailure { throwable ->
                    val failure = throwable as? Failure ?: Failure.Unknown(cause = throwable)
                    _state.update {
                        it.copy(
                            isSubmitting = false,
                            // invalid_credentials / rate_limited / role_not_allowed همه
                            // پیام فارسی مشخص از بریج دارند و عیناً نمایش داده می‌شوند.
                            errorMessage = failure.toUiMessage(),
                        )
                    }
                }
        }
    }

    /** Clears the error once the user starts correcting the input. */
    fun onErrorShown() {
        _state.update { it.copy(errorMessage = null) }
    }

    private companion object {
        const val MAX_PHONE_LENGTH = 20
        const val MAX_IDENTIFIER_LENGTH = 120
        const val MAX_PASSWORD_LENGTH = 128
    }
}

/** v1.7.11: روش ورود در صفحهٔ نخست. */
enum class LoginMethod { OTP, PASSWORD }

data class LoginUiState(
    val method: LoginMethod = LoginMethod.OTP,
    val phoneInput: String = "",
    val identifierInput: String = "",
    val passwordInput: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: UiMessage? = null,
) {
    /** Drives the submit button's enabled state. */
    val canSubmit: Boolean
        get() = when (method) {
            LoginMethod.OTP -> PhoneNormalizer.isValid(phoneInput) && !isSubmitting
            LoginMethod.PASSWORD ->
                identifierInput.isNotBlank() && passwordInput.isNotEmpty() && !isSubmitting
        }

    /** The number as it will be displayed on the next screen, with Persian digits. */
    val displayPhone: String get() = PersianFormat.toPersianDigits(phoneInput)
}

sealed interface LoginEvent {
    data class OtpRequested(
        val phone: String,
        val isRegistered: Boolean,
        val message: String?,
        val smsWarning: String?,
    ) : LoginEvent

    /** v1.7.11: ورود با رمز موفق — نشست ذخیره شده؛ صفحه باید به MAIN برود. */
    data class SignedIn(val fullName: String) : LoginEvent
}
