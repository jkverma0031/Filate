package com.chiezy.filemanager.ui.lock

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chiezy.filemanager.data.datastore.SecurityConfig
import com.chiezy.filemanager.data.datastore.SecurityPreferences
import com.chiezy.filemanager.util.HashUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LockGateViewModel(application: Application) : AndroidViewModel(application) {

    private val securityPreferences = SecurityPreferences.getInstance(application)

    val securityConfig: StateFlow<SecurityConfig> = securityPreferences.securityConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SecurityConfig())

    private val _enteredPin = MutableStateFlow("")
    val enteredPin: StateFlow<String> = _enteredPin.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun addDigit(digit: String, onCorrectPin: () -> Unit) {
        if (_enteredPin.value.length < 4) {
            val updated = _enteredPin.value + digit
            _enteredPin.value = updated
            _errorMessage.value = null

            if (updated.length == 4) {
                verifyPin(updated, onCorrectPin)
            }
        }
    }

    fun removeLastDigit() {
        if (_enteredPin.value.isNotEmpty()) {
            _enteredPin.value = _enteredPin.value.dropLast(1)
            _errorMessage.value = null
        }
    }

    private fun verifyPin(pin: String, onCorrectPin: () -> Unit) {
        val hash = HashUtils.hashPin(pin)
        val expectedHash = securityConfig.value.appPinHash

        if (hash == expectedHash || expectedHash.isEmpty()) {
            _enteredPin.value = ""
            _errorMessage.value = null
            onCorrectPin()
        } else {
            _enteredPin.value = ""
            _errorMessage.value = "Incorrect PIN. Try again."
        }
    }

    fun onBiometricSuccess(onUnlocked: () -> Unit) {
        _enteredPin.value = ""
        _errorMessage.value = null
        onUnlocked()
    }
}
