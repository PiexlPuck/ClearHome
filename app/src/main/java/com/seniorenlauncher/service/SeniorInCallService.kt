package com.seniorenlauncher.service

import android.content.Intent
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.util.Log
import com.seniorenlauncher.LauncherApp
import com.seniorenlauncher.MainActivity
import com.seniorenlauncher.util.SecurityUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SeniorInCallService : InCallService() {

    companion object {
        private const val TAG = "SeniorInCallService"
        
        private val _currentCall = MutableStateFlow<Call?>(null)
        val currentCall: StateFlow<Call?> = _currentCall
        
        private val _callState = MutableStateFlow<Int>(Call.STATE_CONNECTING)
        val callState: StateFlow<Int> = _callState
        
        private val _audioState = MutableStateFlow<CallAudioState?>(null)
        val audioState: StateFlow<CallAudioState?> = _audioState
        
        private var instance: SeniorInCallService? = null

        private var forceSpeakerOnNextCall = false

        fun setForceSpeaker(enabled: Boolean) {
            forceSpeakerOnNextCall = enabled
            Log.d(TAG, "Force speaker set to: $enabled")
        }

        fun acceptCall() {
            val call = _currentCall.value
            if (call != null && call.state == Call.STATE_RINGING) {
                call.answer(0)
            }
        }

        fun endCall() {
            val call = _currentCall.value
            if (call != null) {
                if (call.state == Call.STATE_RINGING) {
                    call.reject(false, null)
                } else {
                    call.disconnect()
                }
            }
        }
        
        fun toggleSpeaker() {
            val currentAudio = _audioState.value ?: return
            val newRoute = if (currentAudio.route == CallAudioState.ROUTE_SPEAKER) {
                CallAudioState.ROUTE_WIRED_OR_EARPIECE
            } else {
                CallAudioState.ROUTE_SPEAKER
            }
            instance?.setAudioRoute(newRoute)
        }
    }

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call?, state: Int) {
            Log.d(TAG, "Call state changed: $state")
            _callState.value = state
            
            if (state == Call.STATE_ACTIVE && forceSpeakerOnNextCall) {
                Log.d(TAG, "Call active, forcing speaker route")
                setAudioRoute(CallAudioState.ROUTE_SPEAKER)
                forceSpeakerOnNextCall = false 
            }

            if (call != null) {
                _currentCall.value = call
            }
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        val handle = call.details.handle?.schemeSpecificPart ?: ""
        val isIncoming = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            call.details.callDirection == Call.Details.DIRECTION_INCOMING
        } else {
            call.state == Call.STATE_RINGING
        }

        val scope = CoroutineScope(Dispatchers.IO)
        scope.launch {
            if (isIncoming) {
                val db = LauncherApp.instance.database
                val settings = LauncherApp.instance.settingsRepository.settingsFlow.first()
                val sosContacts = db.contactDao().getSosContactsSync()
                val isSos = handle.isNotBlank() && sosContacts.any {
                    SecurityUtils.phoneNumbersMatch(this@SeniorInCallService, handle, it.phoneNumber)
                }
                val blockedNumbers = db.blockedDao().getAllSync()
                val isBlocked = handle.isNotBlank() && blockedNumbers.any {
                    SecurityUtils.phoneNumbersMatch(this@SeniorInCallService, handle, it.phoneNumber)
                }

                // 1. Check Anti-Scam Filter (only for incoming calls)
                if (settings.scamProtectionEnabled && !isSos) {
                    val contacts = db.contactDao().getAllSync()
                    val isKnown = handle.isNotBlank() && contacts.any {
                        SecurityUtils.phoneNumbersMatch(this@SeniorInCallService, handle, it.phoneNumber)
                    }
                    if (!isKnown) {
                        Log.i(TAG, "Blocked unknown incoming call (Scam Protection)")
                        call.reject(false, null)
                        return@launch
                    }
                }

                // 2. Check Manual Blocklist (only for incoming calls)
                if (isBlocked) {
                    Log.i(TAG, "Blocked blacklisted incoming call")
                    call.reject(false, null)
                    return@launch
                }
            }

            // 3. Normal call flow
            withContext(Dispatchers.Main) {
                call.registerCallback(callCallback)
                instance = this@SeniorInCallService
                _audioState.value = callAudioState
                _currentCall.value = call
                _callState.value = call.state
                
                try {
                    val intent = SecurityUtils.signInternalIntent(
                        this@SeniorInCallService,
                        Intent(this@SeniorInCallService, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            putExtra("NAVIGATE_TO", "incoming_call")
                        }
                    )
                    startActivity(intent)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to start call UI", e)
                }
            }
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        Log.d(TAG, "Call removed")
        call.unregisterCallback(callCallback)
        _currentCall.value = null
        _callState.value = Call.STATE_DISCONNECTED
        instance = null
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        _audioState.value = audioState
    }
}
