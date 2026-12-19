package com.example.myapplication

import android.app.Application
import com.google.firebase.FirebaseApp

class BiteRealApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.getApps(this).isNotEmpty()) {
            AppCheckInitializer.install()
        }
    }
}
