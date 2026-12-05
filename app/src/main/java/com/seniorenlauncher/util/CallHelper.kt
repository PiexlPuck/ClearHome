package com.seniorenlauncher.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.seniorenlauncher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PhoneBookContact(
    val name: String,
    val phoneNumber: String,
    val photoUri: String? = null
)

object CallHelper {

    fun placeDirectCall(context: Context, phoneNumber: String) {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) return
        val uri = Uri.parse("tel:${Uri.encode(cleaned)}")
        try {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
                val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && telecomManager != null) {
                    try {
                        telecomManager.placeCall(uri, null)
                        return
                    } catch (_: SecurityException) {
                        // Fall through to ACTION_CALL / ACTION_DIAL
                    } catch (_: Exception) {
                        // Fall through to ACTION_CALL / ACTION_DIAL
                    }
                }
                try {
                    context.startActivity(Intent(Intent.ACTION_CALL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return
                } catch (_: Exception) {
                    // Fall through to ACTION_DIAL
                }
            }
            context.startActivity(Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            Toast.makeText(context, i18n(R.string.kon_niet_bellen), Toast.LENGTH_SHORT).show()
        }
    }

    suspend fun loadPhoneBookContacts(context: Context): List<PhoneBookContact> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return@withContext emptyList()
        }
        val list = mutableListOf<PhoneBookContact>()
        try {
            val cursor = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
                ),
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )
            cursor?.use {
                val nameIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
                while (it.moveToNext()) {
                    val name = if (nameIdx != -1) it.getString(nameIdx) else null
                    val number = if (numIdx != -1) it.getString(numIdx) else null
                    val photo = if (photoIdx != -1) it.getString(photoIdx) else null
                    if (!name.isNullOrBlank() && !number.isNullOrBlank()) {
                        list.add(PhoneBookContact(name.trim(), number.trim(), photo))
                    }
                }
            }
        } catch (_: Exception) {
            return@withContext emptyList()
        }
        list.distinctBy { it.phoneNumber.replace(Regex("[^+0-9]"), "") }
    }
}
