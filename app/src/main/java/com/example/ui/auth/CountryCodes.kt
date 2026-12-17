package com.example.ui.auth

import androidx.compose.runtime.Immutable
import java.util.Locale

@Immutable
data class CountryDialCode(
    val iso: String,
    val name: String,
    val dialCode: String,
    val minDigits: Int = 7,
    val maxDigits: Int = 11,
    val sampleNumber: String = "555 010 2030",
    val leadingDigitsPattern: String? = null
) {
    val flag: String
        get() = isoToFlagEmoji(iso)

    fun normalizeNationalDigits(raw: String): String {
        val digits = raw.filter(Char::isDigit)
        val dialDigits = dialCode.filter(Char::isDigit)
        // Strip leading country dial code if pasted with full number (e.g. +919876543210 or 919876543210)
        val withoutDial = if (
            dialDigits.isNotEmpty() &&
            digits.startsWith(dialDigits) &&
            (digits.length - dialDigits.length) in minDigits..maxDigits
        ) {
            digits.removePrefix(dialDigits)
        } else {
            digits
        }
        // Strip single trunk '0' prefix when the remaining length fits this country's national length
        return if (
            withoutDial.startsWith("0") &&
            iso !in TRUNK_ZERO_SIGNIFICANT_ISOS &&
            (withoutDial.length - 1) in minDigits..maxDigits
        ) {
            withoutDial.drop(1)
        } else {
            withoutDial
        }
    }

    fun isValidNationalNumber(raw: String): Boolean {
        val national = normalizeNationalDigits(raw)
        if (national.length !in minDigits..maxDigits) return false
        val e164TotalDigits = dialCode.filter(Char::isDigit).length + national.length
        if (e164TotalDigits !in 7..15) return false
        val pattern = leadingDigitsPattern ?: return true
        return Regex(pattern).containsMatchIn(national)
    }

    fun formatE164(raw: String): String {
        val national = normalizeNationalDigits(raw)
        return if (national.isEmpty()) dialCode else "$dialCode$national"
    }

    private companion object {
        // Countries where trunk '0' is part of the dialled subscriber number (e.g. Italy landlines)
        val TRUNK_ZERO_SIGNIFICANT_ISOS = setOf("IT", "SM", "VA", "CI")
    }
}

fun isoToFlagEmoji(iso: String): String {
    val upper = iso.uppercase(Locale.US)
    if (upper.length != 2 || upper.any { it !in 'A'..'Z' }) return "🌐"
    val first = Character.codePointAt(upper, 0) - 'A'.code + 0x1F1E6
    val second = Character.codePointAt(upper, 1) - 'A'.code + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
}

fun defaultCountryDialCode(locale: Locale = Locale.getDefault()): CountryDialCode {
    val iso = locale.country.uppercase(Locale.US)
    val match = AllCountryCodes.firstOrNull { it.iso == iso }
    if (match != null && iso != "US") return match
    return match ?: AllCountryCodes.firstOrNull { it.iso == "IN" }
        ?: AllCountryCodes.first { it.iso == "US" }
}

private fun cc(
    iso: String,
    name: String,
    dialCode: String,
    minDigits: Int = 7,
    maxDigits: Int = 11,
    sample: String? = null,
    pattern: String? = null
): CountryDialCode {
    val resolvedSample = sample ?: when {
        minDigits == 10 && maxDigits == 10 -> "98765 43210"
        minDigits == 9 && maxDigits == 9 -> "712 345 678"
        minDigits == 8 && maxDigits == 8 -> "8123 4567"
        minDigits == 7 && maxDigits == 7 -> "555 0199"
        else -> "98765432".take(maxDigits.coerceAtMost(10))
    }
    return CountryDialCode(
        iso = iso,
        name = name,
        dialCode = dialCode,
        minDigits = minDigits,
        maxDigits = maxDigits,
        sampleNumber = resolvedSample,
        leadingDigitsPattern = pattern
    )
}

val AllCountryCodes: List<CountryDialCode> = listOf(
    cc("AF", "Afghanistan", "+93", 9, 9, "70 123 4567", "^[2-7]"),
    cc("AX", "Åland Islands", "+358", 6, 10, "457 123 4567"),
    cc("AL", "Albania", "+355", 8, 9, "67 212 3456"),
    cc("DZ", "Algeria", "+213", 9, 9, "551 23 45 67", "^[5-7]"),
    cc("AS", "American Samoa", "+1684", 7, 7, "733 1234", "^[2-9]"),
    cc("AD", "Andorra", "+376", 6, 9, "312 345"),
    cc("AO", "Angola", "+244", 9, 9, "923 123 456", "^9"),
    cc("AI", "Anguilla", "+1264", 7, 7, "235 1234", "^[2-9]"),
    cc("AG", "Antigua and Barbuda", "+1268", 7, 7, "464 1234", "^[2-9]"),
    cc("AR", "Argentina", "+54", 10, 11, "11 2345 6789"),
    cc("AM", "Armenia", "+374", 8, 8, "77 123456"),
    cc("AW", "Aruba", "+297", 7, 7, "560 1234"),
    cc("AU", "Australia", "+61", 9, 9, "412 345 678", "^[23478]"),
    cc("AT", "Austria", "+43", 7, 13, "664 123456"),
    cc("AZ", "Azerbaijan", "+994", 9, 9, "40 123 45 67"),
    cc("BS", "Bahamas", "+1242", 7, 7, "359 1234", "^[2-9]"),
    cc("BH", "Bahrain", "+973", 8, 8, "3600 1234"),
    cc("BD", "Bangladesh", "+880", 10, 10, "1812 345678", "^1"),
    cc("BB", "Barbados", "+1246", 7, 7, "250 1234", "^[2-9]"),
    cc("BY", "Belarus", "+375", 9, 9, "29 491 1911"),
    cc("BE", "Belgium", "+32", 8, 9, "470 12 34 56"),
    cc("BZ", "Belize", "+501", 7, 7, "622 1234"),
    cc("BJ", "Benin", "+229", 8, 10, "90 01 12 34"),
    cc("BM", "Bermuda", "+1441", 7, 7, "370 1234", "^[2-9]"),
    cc("BT", "Bhutan", "+975", 8, 8, "17 12 34 56"),
    cc("BO", "Bolivia", "+591", 8, 8, "7123 4567"),
    cc("BA", "Bosnia and Herzegovina", "+387", 8, 8, "61 123 456"),
    cc("BW", "Botswana", "+267", 8, 8, "71 123 456"),
    cc("BR", "Brazil", "+55", 10, 11, "11 96123 4567"),
    cc("IO", "British Indian Ocean Territory", "+246", 7, 7, "380 1234"),
    cc("VG", "British Virgin Islands", "+1284", 7, 7, "300 1234", "^[2-9]"),
    cc("BN", "Brunei", "+673", 7, 7, "712 3456"),
    cc("BG", "Bulgaria", "+359", 8, 9, "87 812 3456"),
    cc("BF", "Burkina Faso", "+226", 8, 8, "70 12 34 56"),
    cc("BI", "Burundi", "+257", 8, 8, "79 56 12 34"),
    cc("KH", "Cambodia", "+855", 8, 9, "91 234 567"),
    cc("CM", "Cameroon", "+237", 9, 9, "671 23 45 67", "^[26]"),
    cc("CA", "Canada", "+1", 10, 10, "416 555 0199", "^[2-9]"),
    cc("CV", "Cape Verde", "+238", 7, 7, "991 12 34"),
    cc("BQ", "Caribbean Netherlands", "+599", 7, 7, "318 1234"),
    cc("KY", "Cayman Islands", "+1345", 7, 7, "323 1234", "^[2-9]"),
    cc("CF", "Central African Republic", "+236", 8, 8, "70 01 23 45"),
    cc("TD", "Chad", "+235", 8, 8, "63 01 23 45"),
    cc("CL", "Chile", "+56", 9, 9, "9 6123 4567"),
    cc("CN", "China", "+86", 11, 11, "131 2345 6789", "^1"),
    cc("CX", "Christmas Island", "+61", 9, 9, "412 345 678", "^[48]"),
    cc("CC", "Cocos (Keeling) Islands", "+61", 9, 9, "412 345 678", "^[48]"),
    cc("CO", "Colombia", "+57", 10, 10, "321 123 4567", "^[36]"),
    cc("KM", "Comoros", "+269", 7, 7, "321 23 45"),
    cc("CG", "Congo (Republic)", "+242", 9, 9, "06 123 4567"),
    cc("CD", "Congo (DRC)", "+243", 9, 9, "991 234 567"),
    cc("CK", "Cook Islands", "+682", 5, 5, "71 234"),
    cc("CR", "Costa Rica", "+506", 8, 8, "8312 3456"),
    cc("CI", "Côte d'Ivoire", "+225", 10, 10, "01 23 45 67 89"),
    cc("HR", "Croatia", "+385", 8, 9, "91 234 5678"),
    cc("CU", "Cuba", "+53", 8, 8, "5 1234567"),
    cc("CW", "Curaçao", "+599", 7, 8, "9 518 1234"),
    cc("CY", "Cyprus", "+357", 8, 8, "96 123456"),
    cc("CZ", "Czechia", "+420", 9, 9, "601 123 456"),
    cc("DK", "Denmark", "+45", 8, 8, "32 12 34 56"),
    cc("DJ", "Djibouti", "+253", 8, 8, "77 83 10 01"),
    cc("DM", "Dominica", "+1767", 7, 7, "225 1234", "^[2-9]"),
    cc("DO", "Dominican Republic", "+1809", 7, 7, "234 5678", "^[2-9]"),
    cc("EC", "Ecuador", "+593", 9, 9, "99 123 4567", "^[2-9]"),
    cc("EG", "Egypt", "+20", 10, 10, "100 123 4567", "^1"),
    cc("SV", "El Salvador", "+503", 8, 8, "7012 3456"),
    cc("GQ", "Equatorial Guinea", "+240", 9, 9, "222 123 456"),
    cc("ER", "Eritrea", "+291", 7, 7, "7 123 456"),
    cc("EE", "Estonia", "+372", 7, 8, "5123 456"),
    cc("SZ", "Eswatini", "+268", 8, 8, "7612 3456"),
    cc("ET", "Ethiopia", "+251", 9, 9, "91 123 4567", "^9"),
    cc("FK", "Falkland Islands", "+500", 5, 5, "51234"),
    cc("FO", "Faroe Islands", "+298", 6, 6, "211234"),
    cc("FJ", "Fiji", "+679", 7, 7, "701 2345"),
    cc("FI", "Finland", "+358", 6, 10, "41 234 5678"),
    cc("FR", "France", "+33", 9, 9, "6 12 34 56 78", "^[1-9]"),
    cc("GF", "French Guiana", "+594", 9, 9, "694 20 12 34"),
    cc("PF", "French Polynesia", "+689", 8, 8, "87 12 34 56"),
    cc("GA", "Gabon", "+241", 7, 8, "06 03 12 34"),
    cc("GM", "Gambia", "+220", 7, 7, "301 2345"),
    cc("GE", "Georgia", "+995", 9, 9, "555 12 34 56"),
    cc("DE", "Germany", "+49", 7, 12, "1512 3456789", "^[1-9]"),
    cc("GH", "Ghana", "+233", 9, 9, "23 123 4567", "^[235]"),
    cc("GI", "Gibraltar", "+350", 8, 8, "57123456"),
    cc("GR", "Greece", "+30", 10, 10, "691 234 5678", "^[26]"),
    cc("GL", "Greenland", "+299", 6, 6, "22 12 34"),
    cc("GD", "Grenada", "+1473", 7, 7, "403 1234", "^[2-9]"),
    cc("GP", "Guadeloupe", "+590", 9, 9, "690 30 12 34"),
    cc("GU", "Guam", "+1671", 7, 7, "300 1234", "^[2-9]"),
    cc("GT", "Guatemala", "+502", 8, 8, "5123 4567"),
    cc("GG", "Guernsey", "+44", 10, 10, "7781 123456", "^[17]"),
    cc("GN", "Guinea", "+224", 8, 9, "601 12 34 56"),
    cc("GW", "Guinea-Bissau", "+245", 7, 9, "955 012 345"),
    cc("GY", "Guyana", "+592", 7, 7, "609 1234"),
    cc("HT", "Haiti", "+509", 8, 8, "34 10 1234"),
    cc("HN", "Honduras", "+504", 8, 8, "9123 4567"),
    cc("HK", "Hong Kong", "+852", 8, 8, "5123 4567", "^[235689]"),
    cc("HU", "Hungary", "+36", 8, 9, "20 123 4567"),
    cc("IS", "Iceland", "+354", 7, 7, "611 1234"),
    cc("IN", "India", "+91", 10, 10, "98765 43210", "^[6-9]"),
    cc("ID", "Indonesia", "+62", 9, 12, "812 3456 7890", "^[2-9]"),
    cc("IR", "Iran", "+98", 10, 10, "912 345 6789", "^9"),
    cc("IQ", "Iraq", "+964", 10, 10, "791 234 5678", "^7"),
    cc("IE", "Ireland", "+353", 9, 9, "85 012 3456"),
    cc("IM", "Isle of Man", "+44", 10, 10, "7924 123456", "^[17]"),
    cc("IL", "Israel", "+972", 9, 9, "50 234 5678", "^[2-9]"),
    cc("IT", "Italy", "+39", 9, 10, "312 345 6789"),
    cc("JM", "Jamaica", "+1876", 7, 7, "210 1234", "^[2-9]"),
    cc("JP", "Japan", "+81", 9, 10, "90 1234 5678", "^[1-9]"),
    cc("JE", "Jersey", "+44", 10, 10, "7797 712345", "^[17]"),
    cc("JO", "Jordan", "+962", 9, 9, "7 9012 3456", "^7"),
    cc("KZ", "Kazakhstan", "+7", 10, 10, "771 000 9998", "^7"),
    cc("KE", "Kenya", "+254", 9, 9, "712 123456", "^[17]"),
    cc("KI", "Kiribati", "+686", 5, 8, "7200 1234"),
    cc("XK", "Kosovo", "+383", 8, 8, "43 201 234"),
    cc("KW", "Kuwait", "+965", 8, 8, "500 12345"),
    cc("KG", "Kyrgyzstan", "+996", 9, 9, "700 123 456"),
    cc("LA", "Laos", "+856", 8, 10, "20 23 123 456"),
    cc("LV", "Latvia", "+371", 8, 8, "21 234 567"),
    cc("LB", "Lebanon", "+961", 7, 8, "71 123 456"),
    cc("LS", "Lesotho", "+266", 8, 8, "5012 3456"),
    cc("LR", "Liberia", "+231", 7, 9, "77 012 3456"),
    cc("LY", "Libya", "+218", 9, 9, "91 234 5678"),
    cc("LI", "Liechtenstein", "+423", 7, 9, "660 234 567"),
    cc("LT", "Lithuania", "+370", 8, 8, "612 34567", "^[3-6]"),
    cc("LU", "Luxembourg", "+352", 6, 11, "628 123 456"),
    cc("MO", "Macau", "+853", 8, 8, "6612 3456"),
    cc("MG", "Madagascar", "+261", 9, 9, "32 12 345 67"),
    cc("MW", "Malawi", "+265", 9, 9, "991 23 45 67"),
    cc("MY", "Malaysia", "+60", 9, 10, "12 345 6789", "^1"),
    cc("MV", "Maldives", "+960", 7, 7, "771 2345"),
    cc("ML", "Mali", "+223", 8, 8, "65 01 23 45"),
    cc("MT", "Malta", "+356", 8, 8, "9696 1234"),
    cc("MH", "Marshall Islands", "+692", 7, 7, "235 1234"),
    cc("MQ", "Martinique", "+596", 9, 9, "696 20 12 34"),
    cc("MR", "Mauritania", "+222", 8, 8, "22 12 34 56"),
    cc("MU", "Mauritius", "+230", 8, 8, "5251 2345"),
    cc("YT", "Mayotte", "+262", 9, 9, "639 01 23 45"),
    cc("MX", "Mexico", "+52", 10, 10, "55 1234 5678", "^[1-9]"),
    cc("FM", "Micronesia", "+691", 7, 7, "350 1234"),
    cc("MD", "Moldova", "+373", 8, 8, "621 12 345"),
    cc("MC", "Monaco", "+377", 8, 9, "6 12 34 56 78"),
    cc("MN", "Mongolia", "+976", 8, 8, "8812 3456"),
    cc("ME", "Montenegro", "+382", 8, 8, "67 622 901"),
    cc("MS", "Montserrat", "+1664", 7, 7, "492 3456", "^[2-9]"),
    cc("MA", "Morocco", "+212", 9, 9, "650 123456", "^[5-7]"),
    cc("MZ", "Mozambique", "+258", 9, 9, "82 123 4567"),
    cc("MM", "Myanmar", "+95", 8, 10, "9 212 3456"),
    cc("NA", "Namibia", "+264", 8, 9, "81 123 4567"),
    cc("NR", "Nauru", "+674", 7, 7, "555 1234"),
    cc("NP", "Nepal", "+977", 10, 10, "984 1234567", "^9"),
    cc("NL", "Netherlands", "+31", 9, 9, "6 1234 5678", "^[1-9]"),
    cc("NC", "New Caledonia", "+687", 6, 6, "75 12 34"),
    cc("NZ", "New Zealand", "+64", 8, 10, "21 123 4567", "^[2-9]"),
    cc("NI", "Nicaragua", "+505", 8, 8, "8123 4567"),
    cc("NE", "Niger", "+227", 8, 8, "93 12 34 56"),
    cc("NG", "Nigeria", "+234", 10, 10, "802 123 4567", "^[7-9]"),
    cc("NU", "Niue", "+683", 4, 7, "888 4012"),
    cc("NF", "Norfolk Island", "+672", 6, 6, "381 234"),
    cc("KP", "North Korea", "+850", 8, 10, "192 123 4567"),
    cc("MK", "North Macedonia", "+389", 8, 8, "72 345 678"),
    cc("MP", "Northern Mariana Islands", "+1670", 7, 7, "234 5678", "^[2-9]"),
    cc("NO", "Norway", "+47", 8, 8, "406 12 345", "^[2-9]"),
    cc("OM", "Oman", "+968", 8, 8, "9212 3456"),
    cc("PK", "Pakistan", "+92", 10, 10, "301 2345678", "^3"),
    cc("PW", "Palau", "+680", 7, 7, "620 1234"),
    cc("PS", "Palestine", "+970", 9, 9, "599 123 456"),
    cc("PA", "Panama", "+507", 7, 8, "6123 4567"),
    cc("PG", "Papua New Guinea", "+675", 8, 8, "7012 3456"),
    cc("PY", "Paraguay", "+595", 9, 9, "961 456789"),
    cc("PE", "Peru", "+51", 9, 9, "912 345 678", "^9"),
    cc("PH", "Philippines", "+63", 10, 10, "917 123 4567", "^9"),
    cc("PL", "Poland", "+48", 9, 9, "512 345 678"),
    cc("PT", "Portugal", "+351", 9, 9, "912 345 678", "^[29]"),
    cc("PR", "Puerto Rico", "+1787", 7, 7, "234 5678", "^[2-9]"),
    cc("QA", "Qatar", "+974", 8, 8, "3312 3456", "^[3-7]"),
    cc("RE", "Réunion", "+262", 9, 9, "692 12 34 56"),
    cc("RO", "Romania", "+40", 9, 9, "712 034 567", "^[237]"),
    cc("RU", "Russia", "+7", 10, 10, "912 345 6789", "^[3489]"),
    cc("RW", "Rwanda", "+250", 9, 9, "720 123 456", "^7"),
    cc("BL", "Saint Barthélemy", "+590", 9, 9, "690 00 12 34"),
    cc("SH", "Saint Helena", "+290", 4, 5, "51234"),
    cc("KN", "Saint Kitts and Nevis", "+1869", 7, 7, "765 2917", "^[2-9]"),
    cc("LC", "Saint Lucia", "+1758", 7, 7, "284 5678", "^[2-9]"),
    cc("MF", "Saint Martin", "+590", 9, 9, "690 00 12 34"),
    cc("PM", "Saint Pierre and Miquelon", "+508", 6, 6, "55 12 34"),
    cc("VC", "Saint Vincent and the Grenadines", "+1784", 7, 7, "430 1234", "^[2-9]"),
    cc("WS", "Samoa", "+685", 5, 7, "72 12345"),
    cc("SM", "San Marino", "+378", 8, 10, "66 66 12 12"),
    cc("ST", "São Tomé and Príncipe", "+239", 7, 7, "981 2345"),
    cc("SA", "Saudi Arabia", "+966", 9, 9, "51 234 5678", "^5"),
    cc("SN", "Senegal", "+221", 9, 9, "70 123 45 67", "^[37]"),
    cc("RS", "Serbia", "+381", 8, 9, "60 1234567"),
    cc("SC", "Seychelles", "+248", 7, 7, "2 510 123"),
    cc("SL", "Sierra Leone", "+232", 8, 8, "25 123456"),
    cc("SG", "Singapore", "+65", 8, 8, "8123 4567", "^[3689]"),
    cc("SX", "Sint Maarten", "+1721", 7, 7, "520 5678", "^[2-9]"),
    cc("SK", "Slovakia", "+421", 9, 9, "912 123 456"),
    cc("SI", "Slovenia", "+386", 8, 8, "31 234 567"),
    cc("SB", "Solomon Islands", "+677", 5, 7, "74 21234"),
    cc("SO", "Somalia", "+252", 7, 9, "7 112 3456"),
    cc("ZA", "South Africa", "+27", 9, 9, "71 123 4567", "^[1-8]"),
    cc("KR", "South Korea", "+82", 9, 10, "10 2000 0000", "^[1-8]"),
    cc("SS", "South Sudan", "+211", 9, 9, "977 123 456"),
    cc("ES", "Spain", "+34", 9, 9, "612 34 56 78", "^[6789]"),
    cc("LK", "Sri Lanka", "+94", 9, 9, "71 234 5678", "^7"),
    cc("SD", "Sudan", "+249", 9, 9, "91 123 1234"),
    cc("SR", "Suriname", "+597", 6, 7, "741 2345"),
    cc("SJ", "Svalbard and Jan Mayen", "+47", 8, 8, "412 34 567"),
    cc("SE", "Sweden", "+46", 7, 10, "70 123 45 67", "^[1-9]"),
    cc("CH", "Switzerland", "+41", 9, 9, "78 123 45 67", "^[2-9]"),
    cc("SY", "Syria", "+963", 9, 9, "944 567 890"),
    cc("TW", "Taiwan", "+886", 9, 9, "912 345 678", "^9"),
    cc("TJ", "Tajikistan", "+992", 9, 9, "917 12 3456"),
    cc("TZ", "Tanzania", "+255", 9, 9, "621 234 567", "^[67]"),
    cc("TH", "Thailand", "+66", 9, 9, "81 234 5678", "^[689]"),
    cc("TL", "Timor-Leste", "+670", 7, 8, "7721 2345"),
    cc("TG", "Togo", "+228", 8, 8, "90 11 23 45"),
    cc("TK", "Tokelau", "+690", 4, 5, "7290"),
    cc("TO", "Tonga", "+676", 5, 7, "771 5123"),
    cc("TT", "Trinidad and Tobago", "+1868", 7, 7, "291 1234", "^[2-9]"),
    cc("TN", "Tunisia", "+216", 8, 8, "20 123 456"),
    cc("TR", "Turkey", "+90", 10, 10, "501 234 5678", "^5"),
    cc("TM", "Turkmenistan", "+993", 8, 8, "66 123456"),
    cc("TC", "Turks and Caicos Islands", "+1649", 7, 7, "231 1234", "^[2-9]"),
    cc("TV", "Tuvalu", "+688", 5, 6, "901234"),
    cc("VI", "U.S. Virgin Islands", "+1340", 7, 7, "642 1234", "^[2-9]"),
    cc("UG", "Uganda", "+256", 9, 9, "712 345678", "^[347]"),
    cc("UA", "Ukraine", "+380", 9, 9, "50 123 4567"),
    cc("AE", "United Arab Emirates", "+971", 9, 9, "50 123 4567", "^5"),
    cc("GB", "United Kingdom", "+44", 10, 10, "7400 123456", "^[1237]"),
    cc("US", "United States", "+1", 10, 10, "201 555 0123", "^[2-9]"),
    cc("UY", "Uruguay", "+598", 8, 8, "94 231 234"),
    cc("UZ", "Uzbekistan", "+998", 9, 9, "91 234 5678"),
    cc("VU", "Vanuatu", "+678", 5, 7, "591 2345"),
    cc("VA", "Vatican City", "+379", 8, 10, "06 6981 2345"),
    cc("VE", "Venezuela", "+58", 10, 10, "412 1234567", "^[24]"),
    cc("VN", "Vietnam", "+84", 9, 10, "91 234 56 78"),
    cc("WF", "Wallis and Futuna", "+681", 6, 6, "82 12 34"),
    cc("EH", "Western Sahara", "+212", 9, 9, "650 123456"),
    cc("YE", "Yemen", "+967", 9, 9, "712 345 678"),
    cc("ZM", "Zambia", "+260", 9, 9, "95 5123456", "^[79]"),
    cc("ZW", "Zimbabwe", "+263", 9, 9, "71 234 5678", "^7")
)
