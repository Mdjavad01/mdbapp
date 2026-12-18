package com.mrdastbaaf.mdbapp.features.auth.presentation.otp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.google.android.gms.auth.api.phone.SmsRetriever
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Status
import com.mrdastbaaf.mdbapp.core.util.PersianFormat

/**
 * v1.7.8 — «کد پیامکی خودکار پر شود»: Android SMS Retriever API.
 *
 * The system (Play services) watches incoming SMS only for the seconds the OTP
 * screen is open, and only for messages that end with this app's 11-character
 * hash. When one arrives the broadcast below carries the full text and the code
 * is filled in — no SMS permission, no notification access, no tap needed.
 *
 * The hash is a property of the signing key, so it lives in the gateway's SMS
 * template (Melipayamak pattern), not here. A message without the hash simply
 * never triggers this path: the user types the code as before, and the
 * keyboard's own OTP suggestion (the `SmsOtpCode` content type on the field)
 * still works.
 *
 * The retriever window is five minutes and starts on every entry to the screen;
 * that is the same window the user has to type the code anyway.
 */
@Composable
fun rememberSmsOtpAutoFill(onCode: (String) -> Unit) {
    val context = LocalContext.current
    // The lambda is captured once in the receiver; the state keeps it current
    // if the caller ever passes a different one.
    val currentOnCode by rememberUpdatedState(onCode)

    DisposableEffect(context) {
        val appContext = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != SmsRetriever.SMS_RETRIEVED_ACTION) return
                val extras = intent.extras ?: return
                @Suppress("DEPRECATION")
                val status = extras.get(SmsRetriever.EXTRA_STATUS) as? Status ?: return
                if (status.statusCode == CommonStatusCodes.SUCCESS) {
                    val message = extras.getString(SmsRetriever.EXTRA_SMS_MESSAGE).orEmpty()
                    extractOtpCode(message)?.let(currentOnCode)
                }
            }
        }
        val filter = IntentFilter(SmsRetriever.SMS_RETRIEVED_ACTION)
        // The broadcast comes from Play services — another app — so the receiver
        // is exported and restricted to the sender permission the API defines.
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            SmsRetriever.SEND_PERMISSION,
            null,
            ContextCompat.RECEIVER_EXPORTED,
        )
        // A device without Play services fails this task; that is not an error
        // worth showing — typing the code still works.
        runCatching {
            SmsRetriever.getClient(appContext)
                .startSmsRetriever()
                .addOnFailureListener { /* no Play services — fall back to typing */ }
        }

        onDispose {
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }
}

/**
 * The six-digit code inside the SMS body.
 *
 * Persian digits are normalised first (some gateways send ۱۲۳۴۵۶), and the last
 * six-digit run wins: the hash suffix is alphanumeric, but a template that
 * repeats the code for a link would put the real one last.
 */
internal fun extractOtpCode(message: String): String? {
    val ascii = PersianFormat.toAsciiDigits(message)
    return Regex("(?<!\\d)\\d{6}(?!\\d)").findAll(ascii).lastOrNull()?.value
}
