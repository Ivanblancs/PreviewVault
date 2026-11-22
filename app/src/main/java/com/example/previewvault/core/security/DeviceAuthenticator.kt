package com.example.previewvault.core.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

/**
 * Optional app-open gate using the system's own prompt (fingerprint/face/screen lock), with no extra
 * library. It protects the UI only: the Keystore keys are deliberately not auth-bound so background
 * capture keeps working while the phone is locked (docs/10 ADR-008).
 */
class DeviceAuthenticator(private val activity: Activity) {

    fun isAvailable(): Boolean = keyguard()?.isDeviceSecure == true

    /** API 30+ shows the biometric prompt with credential fallback; older versions use the credential screen. */
    fun usesBiometricPrompt(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    /** Starts the system prompt on API 30+. [onResult] is invoked on the main thread. */
    fun authenticateWithPrompt(title: String, onResult: (Boolean) -> Unit) {
        if (!usesBiometricPrompt()) {
            onResult(false)
            return
        }
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
            .build()
        prompt.authenticate(
            CancellationSignal(),
            activity.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onResult(true)
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) = onResult(false)
            },
        )
    }

    /** Intent for the legacy credential screen (API 26-29). Null when no screen lock is set. */
    @Suppress("DEPRECATION")
    fun credentialIntent(title: String): Intent? = keyguard()?.createConfirmDeviceCredentialIntent(title, null)

    private fun keyguard(): KeyguardManager? = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
}
