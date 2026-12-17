package `in`.onekosh.app

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Everything the user adds on the phone (answers, rules, claims, phone number, address, name) is encrypted
 * with AES-256-GCM using a key that lives in the Android Keystore and never leaves the device.
 */
object Secure {
    private const val ALIAS = "onekosh_local_v1"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        return g.generateKey()
    }

    fun enc(plain: String): String = runCatching {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val ct = c.doFinal(plain.toByteArray(Charsets.UTF_8))
        "v1:" + Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP)
    }.getOrElse { plain }

    fun dec(s: String?): String? {
        if (s == null || !s.startsWith("v1:")) return s           // older plain values still read, and are re-saved encrypted
        return runCatching {
            val (_, iv, ct) = s.split(":", limit = 3)
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP))) }
            String(c.doFinal(Base64.decode(ct, Base64.NO_WRAP)), Charsets.UTF_8)
        }.getOrNull()
    }

    /** Copies text; codes are marked sensitive (hidden from clipboard previews) and wiped after a minute. */
    fun copy(ctx: Context, text: String, sensitive: Boolean) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("OneKosh", text)
        if (sensitive && Build.VERSION.SDK_INT >= 33) clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        cm.setPrimaryClip(clip)
        if (sensitive) Handler(Looper.getMainLooper()).postDelayed({
            val now = cm.primaryClip?.getItemAt(0)?.text?.toString()
            if (now == text && Build.VERSION.SDK_INT >= 28) cm.clearPrimaryClip()
        }, 60_000)
    }
}

/**
 * Optional app lock with fingerprint or the phone's PIN / pattern / password. Face unlock is never used: Android's face
 * recognition is an AI model, and Param 2 must be the only model in OneKosh. On phones that have face unlock, the lock
 * uses only the PIN, because Android doesn't let an app ask for fingerprint while excluding face.
 */
object Lock {
    var locked by mutableStateOf(false)
    private var lastHidden = 0L
    private val prefs get() = Store.app.getSharedPreferences("onekosh", Context.MODE_PRIVATE)
    var enabled: Boolean
        get() = prefs.getBoolean("app_lock", false)
        set(v) { prefs.edit().putBoolean("app_lock", v).apply() }
    var hideScreens by mutableStateOf(false)

    fun init() { hideScreens = prefs.getBoolean("hide_screens", false) }
    fun setHide(v: Boolean) { hideScreens = v; prefs.edit().putBoolean("hide_screens", v).apply() }

    private fun hasFace(ctx: Context) = ctx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_FACE) ||
        ctx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_IRIS)
    private fun authenticators(ctx: Context) =
        if (!hasFace(ctx) && ctx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_FINGERPRINT)) BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        else DEVICE_CREDENTIAL
    fun available(ctx: Context) = BiometricManager.from(ctx).canAuthenticate(authenticators(ctx)) == BiometricManager.BIOMETRIC_SUCCESS
    fun method(ctx: Context) = if (authenticators(ctx) == DEVICE_CREDENTIAL) "your phone's PIN, pattern or password" else "your fingerprint or PIN"
    fun onHidden() { lastHidden = System.currentTimeMillis() }
    /** Locks on a fresh start, or after the app has been in the background for 30 seconds. */
    fun onShown() { if (enabled && (lastHidden == 0L || System.currentTimeMillis() - lastHidden > 30_000)) locked = true }

    fun prompt(activity: FragmentActivity, onDone: (Boolean) -> Unit = {}) {
        val p = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { locked = false; onDone(true) }
            override fun onAuthenticationError(code: Int, msg: CharSequence) { onDone(false) }
        })
        p.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Unlock OneKosh")
            .setSubtitle("Use ${method(activity)}").setAllowedAuthenticators(authenticators(activity)).build())
    }
}
