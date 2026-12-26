package com.kgm.kerimai

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.MediaStore
import android.webkit.JavascriptInterface
import android.widget.Toast
import androidx.core.content.ContextCompat
import java.text.Normalizer

class AndroidBridge(private val context: Context) {

    private fun norm(s: String): String {
        val mapped = s.lowercase()
            .replace('ä', 'e').replace('ö', 'o').replace('ü', 'u')
            .replace('ş', 's').replace('ç', 'c')
            .replace('ý', 'y').replace('ž', 'z').replace('ň', 'n')
        return Normalizer.normalize(mapped, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .trim()
    }

    @JavascriptInterface
    fun setFlashlight(enabled: Boolean) {
        val camMgr = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val camId = camMgr.cameraIdList.firstOrNull() ?: return
        try {
            camMgr.setTorchMode(camId, enabled)
        } catch (_: Exception) {
            toast("Çyra açylmady")
        }
    }

    @JavascriptInterface
    fun callContact(nameOrNumber: String) {
        val digits = nameOrNumber.filter { it.isDigit() || it == '+' }
        val number = if (digits.length >= 5) digits else findContactNumber(nameOrNumber)
        if (number == null) {
            toast("Rehberde tapylmady: $nameOrNumber")
            return
        }
        val hasCall = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        val action = if (hasCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:$number")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun findContactNumber(query: String): String? {
        val hasRead = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasRead) return null

        val q = norm(query)
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null, null, null
        ) ?: return null

        cursor.use {
            val nameIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (it.moveToNext()) {
                val disp = it.getString(nameIdx) ?: continue
                if (norm(disp).contains(q)) {
                    return it.getString(numIdx)
                }
            }
        }
        return null
    }

    @JavascriptInterface
    fun openApp(name: String) {
        val q = norm(name)
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val match = apps.firstOrNull {
            norm(it.loadLabel(pm).toString()).contains(q)
        } ?: apps.firstOrNull {
            norm(it.activityInfo.packageName).contains(q)
        }

        if (match != null) {
            val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launch != null) {
                context.startActivity(launch)
                return
            }
        }
        toast("Programma tapylmady: $name")
    }

    @JavascriptInterface
    fun openLatestVideo() {
        val uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val cursor = context.contentResolver.query(
            uri,
            arrayOf(MediaStore.Video.Media._ID),
            null, null,
            "${MediaStore.Video.Media.DATE_ADDED} DESC"
        ) ?: return

        cursor.use {
            if (it.moveToFirst()) {
                val id = it.getLong(0)
                val videoUri = Uri.withAppendedPath(uri, id.toString())
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(videoUri, "video/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } else {
                toast("Wideo tapylmady")
            }
        }
    }

    @JavascriptInterface
    fun openMediaByName(query: String) {
        val q = norm(query)
        val targets = listOf(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "video/*",
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to "audio/*"
        )
        for ((uri, mime) in targets) {
            val cursor = context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME),
                null, null, null
            ) ?: continue
            cursor.use {
                val idIdx = it.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameIdx = it.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                while (it.moveToNext()) {
                    val disp = it.getString(nameIdx) ?: continue
                    if (norm(disp).contains(q)) {
                        val mediaUri = Uri.withAppendedPath(uri, it.getLong(idIdx).toString())
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(mediaUri, mime)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        return
                    }
                }
            }
        }
        toast("Faýl tapylmady: $query")
    }

    private fun toast(msg: String) {
        android.os.Handler(context.mainLooper).post {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }
}
