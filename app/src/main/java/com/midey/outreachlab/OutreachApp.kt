package com.midey.outreachlab

import android.app.Application
import com.midey.outreachlab.utils.CrashRecoveryManager

class OutreachApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashRecoveryManager.install(this)
    }
}
