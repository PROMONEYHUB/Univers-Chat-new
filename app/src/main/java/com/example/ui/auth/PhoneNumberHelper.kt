package com.example.ui.auth

import android.content.Context
import android.telephony.TelephonyManager
import com.google.i18n.phonenumbers.PhoneNumberUtil
import java.util.Locale

/**
 * libphonenumber-backed helpers + SIM/Network/Locale default country detection.
 */
object PhoneNumberHelper {

    private val util: PhoneNumberUtil by lazy { PhoneNumberUtil.getInstance() }

    /**
     * Resolves the default country in strict priority:
     * 1. SIM country ISO (TelephonyManager.simCountryIso)
     * 2. Network country ISO (TelephonyManager.networkCountryIso)
     * 3. Device Locale (Locale.getDefault().country)
     * 4. India (IN) fallback
     */
    fun resolveDefaultCountryDialCode(
        context: Context?,
        locale: Locale = Locale.getDefault()
    ): CountryDialCode {
        val tm = runCatching {
            context?.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        }.getOrNull()

        val candidates = listOf(
            runCatching { tm?.simCountryIso }.getOrNull(),
            runCatching { tm?.networkCountryIso }.getOrNull(),
            locale.country
        )

        for (rawIso in candidates) {
            val iso = rawIso?.trim()?.uppercase(Locale.US).orEmpty()
            if (iso.length == 2) {
                val match = AllCountryCodes.firstOrNull { it.iso == iso }
                if (match != null) return match
            }
        }

        return AllCountryCodes.firstOrNull { it.iso == "IN" } ?: AllCountryCodes.first()
    }

    /**
     * Returns an example national phone string from libphonenumber for [countryIso],
     * formatted the same way as AsYouTypeFormatter.
     */
    fun examplePhoneHint(countryIso: String, fallbackSample: String): String {
        val iso = countryIso.uppercase(Locale.US)
        return runCatching {
            val example = util.getExampleNumberForType(iso, PhoneNumberUtil.PhoneNumberType.MOBILE)
                ?: util.getExampleNumber(iso)
            if (example != null) {
                val nationalDigits = example.nationalNumber.toString()
                formatAsYouType(iso, nationalDigits).ifBlank { fallbackSample }
            } else {
                fallbackSample
            }
        }.getOrDefault(fallbackSample)
    }

    /**
     * Formats raw input digits progressively using libphonenumber's AsYouTypeFormatter.
     */
    fun formatAsYouType(countryIso: String, rawInput: String): String {
        val digits = rawInput.filter(Char::isDigit).take(15)
        if (digits.isEmpty()) return ""
        return runCatching {
            val formatter = util.getAsYouTypeFormatter(countryIso.uppercase(Locale.US))
            formatter.clear()
            var formatted = digits
            for (ch in digits) {
                formatted = formatter.inputDigit(ch)
            }
            formatted
        }.getOrDefault(digits)
    }

    /**
     * If a pasted string begins with '+', attempts to parse it and resolve its CountryDialCode
     * and formatted national digits. Returns null if not an international paste or unparseable.
     */
    fun parseInternationalPaste(rawInput: String): Pair<CountryDialCode, String>? {
        val trimmed = rawInput.trim()
        if (!trimmed.startsWith("+")) return null
        val normalized = "+" + trimmed.drop(1).filter(Char::isDigit)
        if (normalized.length < 4) return null

        return runCatching {
            val parsed = util.parse(normalized, null)
            val region = util.getRegionCodeForNumber(parsed)?.uppercase(Locale.US)
            val country = region?.let { r -> AllCountryCodes.firstOrNull { it.iso == r } }
                ?: AllCountryCodes.firstOrNull {
                    it.dialCode.drop(1) == parsed.countryCode.toString()
                }
            if (country != null) {
                val nationalDigits = util.getNationalSignificantNumber(parsed)
                country to formatAsYouType(country.iso, nationalDigits)
            } else {
                null
            }
        }.getOrNull()
    }

    /**
     * Validates a national or international input against [countryIso] using libphonenumber.
     */
    fun isValidPhoneNumber(countryIso: String, rawInput: String): Boolean {
        val digits = rawInput.filter(Char::isDigit)
        if (digits.length < 4) return false
        val iso = countryIso.uppercase(Locale.US)
        return runCatching {
            val parsed = util.parse(rawInput, iso)
            util.isValidNumber(parsed)
        }.getOrDefault(false)
    }

    /**
     * Converts the user's input to strict E.164 format using libphonenumber.
     */
    fun toE164(countryIso: String, dialCode: String, rawInput: String): String {
        val iso = countryIso.uppercase(Locale.US)
        val digits = rawInput.filter(Char::isDigit)
        if (digits.isEmpty()) return dialCode
        return runCatching {
            val parsed = util.parse(rawInput, iso)
            util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.E164)
        }.getOrElse {
            formatE164PhoneNumber(dialCode, rawInput)
        }
    }

    /**
     * Formats an E.164 phone number nicely in international form (e.g. "+91 98765 43210").
     */
    fun formatInternationalDisplay(e164: String): String {
        val clean = e164.trim()
        if (clean.isBlank()) return ""
        return runCatching {
            val parsed = util.parse(clean, null)
            util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL)
        }.getOrDefault(clean)
    }
}
