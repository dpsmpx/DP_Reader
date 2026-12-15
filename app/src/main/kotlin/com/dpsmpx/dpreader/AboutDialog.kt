// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.widget.ScrollView
import android.widget.TextView

internal object AboutDialog {
    fun show(activity: Activity) {
        @Suppress("DEPRECATION")
        val version = activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: ""
        AlertDialog.Builder(activity)
            .setTitle(R.string.about)
            .setMessage(activity.getString(R.string.about_summary, version))
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(R.string.repo) { _, _ ->
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/dpsmpx/DP_Reader"))
                try { activity.startActivity(intent) }
                catch (_: android.content.ActivityNotFoundException) {
                    android.widget.Toast.makeText(activity, intent.dataString, android.widget.Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(R.string.licenses) { _, _ -> licenses(activity) }
            .show()
    }

    private fun licenses(activity: Activity) {
        val text = runCatching { activity.assets.open("licenses/NOTICE.txt").bufferedReader().use { it.readText() } }
            .getOrElse { activity.getString(R.string.license_error) }
        val view = TextView(activity).apply {
            this.text = text
            setTextIsSelectable(true)
            setPadding(24, 16, 24, 16)
        }
        AlertDialog.Builder(activity).setTitle(R.string.licenses)
            .setView(ScrollView(activity).apply { addView(view) })
            .setPositiveButton(android.R.string.ok, null).show()
    }
}
