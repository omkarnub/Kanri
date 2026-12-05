package com.omkarnub.kanri.data.security

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

object SecurityManager {

    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private var prefs: SecurityPreferences? = null
    @Volatile
    private var isUnlockedInCurrentSession: Boolean = false
    private val isReceiverRegistered = AtomicBoolean(false)

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                // When physical device screen turns off or locks, require authentication next time
                val securityPrefs = prefs
                if (securityPrefs != null && securityPrefs.isLockEnabled) {
                    isUnlockedInCurrentSession = false
                    _isAppLocked.value = true
                }
            }
        }
    }

    fun init(context: Context) {
        val appContext = context.applicationContext
        val securityPrefs = SecurityPreferences.getInstance(appContext)
        prefs = securityPrefs
        if (securityPrefs.isLockEnabled) {
            _isAppLocked.value = !isUnlockedInCurrentSession
        } else {
            _isAppLocked.value = false
        }

        if (isReceiverRegistered.compareAndSet(false, true)) {
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            try {
                ContextCompat.registerReceiver(appContext, screenOffReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            } catch (_: Exception) {
                isReceiverRegistered.set(false)
            }
        }
    }

    fun unregister(context: Context) {
        if (isReceiverRegistered.compareAndSet(true, false)) {
            runCatching { context.applicationContext.unregisterReceiver(screenOffReceiver) }
        }
    }

    fun onAppBackgrounded() {
        if (!isTemporarilyExempt) {
            isUnlockedInCurrentSession = false
        }
    }

    @Volatile
    var isTemporarilyExempt: Boolean = false

    fun onAppForegrounded() {
        if (isTemporarilyExempt) {
            isTemporarilyExempt = false
            return
        }

        val securityPrefs = prefs ?: return
        if (!securityPrefs.isLockEnabled) {
            _isAppLocked.value = false
            return
        }

        // Require authentication when app returns from background
        if (!isUnlockedInCurrentSession) {
            _isAppLocked.value = true
        }
    }

    fun unlock() {
        isUnlockedInCurrentSession = true
        _isAppLocked.value = false
    }

    fun lockImmediately() {
        val securityPrefs = prefs
        if (securityPrefs != null && securityPrefs.isLockEnabled) {
            isUnlockedInCurrentSession = false
            _isAppLocked.value = true
        }
    }

    fun setLockedState(locked: Boolean) {
        if (!locked) {
            isUnlockedInCurrentSession = true
        } else {
            isUnlockedInCurrentSession = false
        }
        _isAppLocked.value = locked
    }
}
