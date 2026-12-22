package com.mzanin01.silentvip.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mzanin01.silentvip.util.PermissionHelper

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            PermissionHelper.requestServiceRebind(context.applicationContext)
        }
    }
}