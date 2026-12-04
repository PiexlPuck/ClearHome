package com.seniorenlauncher.util

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Process
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import androidx.core.content.IntentCompat
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

object SecurityUtils {
    private const val HASH_PREFIX = "sha256:"
    private const val DEFAULT_PIN = "1234"
    private const val EXTRA_INTERNAL_CALLER = "com.seniorenlauncher.EXTRA_INTERNAL_CALLER"
    private const val ACTION_INTERNAL_TOKEN = "com.seniorenlauncher.INTERNAL_TOKEN"

    private const val SECURITY_PREFS = "security_state"
    private const val KEY_FAILED_ATTEMPTS = "pin_failed_attempts"
    private const val KEY_LOCKOUT_UNTIL = "pin_lockout_until"
    private const val MAX_PIN_ATTEMPTS = 5
    private const val LOCKOUT_DURATION_MS = 30_000L

    private val secureRandom = SecureRandom()

    fun isHashedPin(value: String?): Boolean = value != null && value.startsWith(HASH_PREFIX)

    fun isValidPinFormat(pin: String): Boolean =
        pin.length in 4..8 && pin.all { it.isDigit() }

    fun hashPin(plainPin: String): String {
        if (isHashedPin(plainPin)) return plainPin
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        val digest = sha256(salt, plainPin.toByteArray(Charsets.UTF_8))
        return "$HASH_PREFIX${salt.toHex()}:${digest.toHex()}"
    }

    fun verifyPin(inputPin: String, storedPinOrHash: String?): Boolean {
        val target = storedPinOrHash?.takeIf { it.isNotBlank() } ?: DEFAULT_PIN
        if (!target.startsWith(HASH_PREFIX)) {
            return MessageDigest.isEqual(
                inputPin.toByteArray(Charsets.UTF_8),
                target.toByteArray(Charsets.UTF_8)
            )
        }
        val parts = target.removePrefix(HASH_PREFIX).split(":")
        if (parts.size != 2) return false
        val salt = parts[0].hexToBytesOrNull() ?: return false
        val expectedHash = parts[1].hexToBytesOrNull() ?: return false
        val actualHash = sha256(salt, inputPin.toByteArray(Charsets.UTF_8))
        return MessageDigest.isEqual(actualHash, expectedHash)
    }

    fun getPinLockoutRemainingSeconds(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(SECURITY_PREFS, Context.MODE_PRIVATE)
        val until = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        val remainingMs = until - System.currentTimeMillis()
        return if (remainingMs > 0L) ((remainingMs + 999L) / 1000L).toInt() else 0
    }

    fun recordPinAttempt(context: Context, success: Boolean): Int {
        val prefs = context.applicationContext.getSharedPreferences(SECURITY_PREFS, Context.MODE_PRIVATE)
        if (success) {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL, 0L)
                .apply()
            return 0
        }
        val attempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
        if (attempts >= MAX_PIN_ATTEMPTS) {
            val lockoutUntil = System.currentTimeMillis() + LOCKOUT_DURATION_MS
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL, lockoutUntil)
                .apply()
            return (LOCKOUT_DURATION_MS / 1000L).toInt()
        } else {
            prefs.edit().putInt(KEY_FAILED_ATTEMPTS, attempts).apply()
            return 0
        }
    }

    /**
     * Attaches an unforgeable OS-verified PendingIntent token proving this Intent
     * originated from our own UID/package rather than a browser intent:// link or 3rd-party app.
     */
    fun signInternalIntent(context: Context, intent: Intent): Intent {
        val appCtx = context.applicationContext
        val token = PendingIntent.getBroadcast(
            appCtx,
            0,
            Intent(ACTION_INTERNAL_TOKEN).setPackage(appCtx.packageName),
            PendingIntent.FLAG_IMMUTABLE
        )
        intent.putExtra(EXTRA_INTERNAL_CALLER, token)
        return intent
    }

    fun isTrustedInternalIntent(context: Context, intent: Intent?): Boolean {
        if (intent == null) return false
        val token = try {
            IntentCompat.getParcelableExtra(intent, EXTRA_INTERNAL_CALLER, PendingIntent::class.java)
        } catch (_: Exception) {
            null
        } ?: return false
        return token.creatorPackage == context.packageName && token.creatorUid == Process.myUid()
    }

    /**
     * Country-aware E.164 phone comparison that prevents cross-country suffix collisions
     * (e.g., +1-248-712-3456 matching Belgian 0487123456) and empty-handle wildcards,
     * while seamlessly matching local (0487...) and international (+32487... / 0032487...) formats.
     */
    fun phoneNumbersMatch(context: Context, firstRaw: String?, secondRaw: String?): Boolean {
        if (firstRaw.isNullOrBlank() || secondRaw.isNullOrBlank()) return false

        val a = canonicalizePhone(firstRaw) ?: return false
        val b = canonicalizePhone(secondRaw) ?: return false

        val aIntl = a.startsWith("+")
        val bIntl = b.startsWith("+")

        if (aIntl && bIntl) {
            return a == b
        }
        if (!aIntl && !bIntl) {
            return a == b
        }

        // Exactly one is international (+...) and the other is national/local (e.g. 0487123456)
        val intl = if (aIntl) a else b
        val local = if (aIntl) b else a

        val candidateIsos = resolveLocalCountryIsos(context)
        for (iso in candidateIsos) {
            val formatted = try {
                PhoneNumberUtils.formatNumberToE164(local, iso)
            } catch (_: Exception) {
                null
            }
            if (formatted != null && canonicalizePhone(formatted) == intl) {
                return true
            }
        }

        // Deterministic fallback for SIM-less devices in BE/NL/FR/DE when local starts with single '0'
        if (local.startsWith("0") && !local.startsWith("00")) {
            val national = local.drop(1)
            if (national.length >= 8) {
                for (cc in candidateDialingCodes(context)) {
                    if (intl == "+$cc$national") return true
                }
            }
        }

        return false
    }

    private fun canonicalizePhone(raw: String): String? {
        val trimmed = raw.trim()
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length < 6) return null

        val normalized = when {
            hasPlus -> "+$digits"
            digits.startsWith("00") && digits.length > 7 -> "+${digits.drop(2)}"
            else -> digits
        }

        // Strip accidental '(0)' trunk prefix after common European country codes (e.g. +320487... -> +32487...)
        for (cc in listOf("+32", "+31", "+33", "+49", "+44")) {
            if (normalized.startsWith("${cc}0") && normalized.length > cc.length + 7) {
                return cc + normalized.substring(cc.length + 1)
            }
        }
        return normalized
    }

    private fun resolveLocalCountryIsos(context: Context): List<String> {
        val isos = linkedSetOf<String>()
        try {
            val tm = context.applicationContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            tm?.simCountryIso?.takeIf { it.length == 2 }?.uppercase(Locale.ROOT)?.let { isos.add(it) }
            tm?.networkCountryIso?.takeIf { it.length == 2 }?.uppercase(Locale.ROOT)?.let { isos.add(it) }
        } catch (_: Exception) {
        }
        if (isos.isEmpty()) {
            Locale.getDefault().country.takeIf { it.length == 2 }?.uppercase(Locale.ROOT)?.let { isos.add(it) }
            isos.add("BE")
            isos.add("NL")
        }
        return isos.toList()
    }

    private fun candidateDialingCodes(context: Context): List<String> {
        val map = mapOf("BE" to "32", "NL" to "31", "FR" to "33", "DE" to "49", "GB" to "44", "TR" to "90", "MA" to "212")
        val codes = resolveLocalCountryIsos(context).mapNotNull { map[it] }.toMutableList()
        if (codes.isEmpty()) {
            codes.add("32")
            codes.add("31")
        }
        return codes.distinct()
    }

    fun redactSensitiveSmsCommands(body: String): String {
        return body
            .replace(Regex("(#PIN\\s+)(\\S+)", RegexOption.IGNORE_CASE), "$1****")
            .replace(Regex("(#CODE\\s+)(\\S+)", RegexOption.IGNORE_CASE), "$1****")
    }

    fun constantTimeEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))

    private fun sha256(salt: ByteArray, data: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        return md.digest(data)
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToBytesOrNull(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { i ->
                substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }
}
