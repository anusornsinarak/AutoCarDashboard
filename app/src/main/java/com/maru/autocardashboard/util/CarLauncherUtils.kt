package com.maru.autocardashboard.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object CarLauncherUtils {

    private const val MAPS_PACKAGE = "com.google.android.apps.maps"

    fun openMaps(context: Context, query: String? = null) {
        if (!query.isNullOrBlank()) {
            val encoded = Uri.encode(query)
            val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded")).apply {
                setPackage(MAPS_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStart(context, navIntent)) return

            val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStart(context, geoIntent)) return
        } else {
            val mapsLaunch = context.packageManager.getLaunchIntentForPackage(MAPS_PACKAGE)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (mapsLaunch != null && tryStart(context, mapsLaunch)) return

            val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStart(context, geoIntent)) return
        }

        Toast.makeText(context, "ไม่พบแอปแผนที่ในเครื่อง", Toast.LENGTH_SHORT).show()
    }

    fun openMusic(context: Context) {
        val musicIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_MUSIC)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStart(context, musicIntent)) return

        val knownPackages = listOf(
            "com.spotify.music",
            "com.google.android.apps.youtube.music",
            "com.apple.android.music"
        )
        for (pkg in knownPackages) {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launch != null && tryStart(context, launch)) return
        }

        Toast.makeText(context, "ไม่พบแอปเล่นเพลงในเครื่อง", Toast.LENGTH_SHORT).show()
    }

    fun openDialer(context: Context) {
        val dialIntent = Intent(Intent.ACTION_DIAL).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!tryStart(context, dialIntent)) {
            Toast.makeText(context, "ไม่พบแอปโทรศัพท์", Toast.LENGTH_SHORT).show()
        }
    }

    fun openVoiceAssistant(context: Context) {
        val voiceIntent = Intent(Intent.ACTION_VOICE_COMMAND).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!tryStart(context, voiceIntent)) {
            Toast.makeText(context, "ไม่พบบริการสั่งงานด้วยเสียง", Toast.LENGTH_SHORT).show()
        }
    }

    fun buildNavigationIntent(query: String): Intent {
        val encoded = Uri.encode(query)
        return Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
            setPackage(MAPS_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun tryStart(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
