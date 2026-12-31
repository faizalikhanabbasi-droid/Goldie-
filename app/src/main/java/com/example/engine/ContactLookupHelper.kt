package com.example.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String? = null,
    val email: String? = null
)

object ContactLookupHelper {

    fun hasContactsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Resolves a spoken/typed contact name to phone number & email using Android ContactsContract.
     * Safely returns null if READ_CONTACTS is not granted or no match exists.
     */
    fun findByName(context: Context, rawName: String): ContactMatch? {
        val query = rawName.trim()
        if (query.isEmpty() || !hasContactsPermission(context)) return null
        val lowerQuery = query.lowercase()

        val resolver = context.contentResolver
        val phoneHit = runCatching {
            var exact: Pair<String, String>? = null
            var partial: Pair<String, String>? = null
            resolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$query%"),
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0)?.trim().orEmpty()
                    val num = cursor.getString(1)?.trim().orEmpty()
                    if (num.isBlank()) continue
                    if (name.lowercase() == lowerQuery) {
                        exact = name to num
                        break
                    }
                    if (partial == null) partial = name to num
                }
            }
            exact ?: partial
        }.getOrNull()

        val emailHit = runCatching {
            var exact: Pair<String, String>? = null
            var partial: Pair<String, String>? = null
            resolver.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Email.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Email.ADDRESS
                ),
                "${ContactsContract.CommonDataKinds.Email.DISPLAY_NAME} LIKE ?",
                arrayOf("%$query%"),
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0)?.trim().orEmpty()
                    val email = cursor.getString(1)?.trim().orEmpty()
                    if (email.isBlank()) continue
                    if (name.lowercase() == lowerQuery) {
                        exact = name to email
                        break
                    }
                    if (partial == null) partial = name to email
                }
            }
            exact ?: partial
        }.getOrNull()

        if (phoneHit == null && emailHit == null) return null
        return ContactMatch(
            displayName = phoneHit?.first ?: emailHit?.first ?: query,
            phoneNumber = phoneHit?.second,
            email = emailHit?.second
        )
    }

    /**
     * Normalizes a phone number into digits suitable for WhatsApp deep links.
     * Adds default country code (+91 for 10-digit Indian mobile numbers) when omitted.
     */
    fun normalizeForWhatsApp(rawNumber: String): String {
        val digits = rawNumber.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            else -> digits
        }
    }
}
