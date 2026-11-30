package com.chiezy.filemanager.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chiezy.filemanager.data.datastore.SecurityConfig
import com.chiezy.filemanager.data.datastore.SecurityPreferences
import com.chiezy.filemanager.data.datastore.ThemePreferences
import com.chiezy.filemanager.data.model.AccentColor
import com.chiezy.filemanager.data.model.ThemeConfig
import com.chiezy.filemanager.data.model.ThemeMode
import com.chiezy.filemanager.util.HashUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val themePreferences = ThemePreferences.getInstance(application)
    private val securityPreferences = SecurityPreferences.getInstance(application)

    val themeConfig: StateFlow<ThemeConfig> = themePreferences.themeConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeConfig())

    val securityConfig: StateFlow<SecurityConfig> = securityPreferences.securityConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SecurityConfig())

    val showHiddenFiles: StateFlow<Boolean> = themePreferences.showHiddenFilesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setShowHiddenFiles(show: Boolean) {
        viewModelScope.launch {
            themePreferences.updateShowHiddenFiles(show)
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferences.updateThemeMode(mode)
        }
    }

    fun updateAccentColor(color: AccentColor) {
        viewModelScope.launch {
            themePreferences.updateAccentColor(color)
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            securityPreferences.setAppLockEnabled(enabled)
        }
    }

    fun setAppPin(pin: String) {
        viewModelScope.launch {
            val hash = HashUtils.hashPin(pin)
            securityPreferences.setAppPinHash(hash)
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            securityPreferences.setBiometricEnabled(enabled)
        }
    }

    fun setAutoLockDelay(seconds: Long) {
        viewModelScope.launch {
            securityPreferences.setAutoLockDelay(seconds)
        }
    }

    fun setPrivatePin(pin: String) {
        viewModelScope.launch {
            val hash = HashUtils.hashPin(pin)
            securityPreferences.setPrivatePinHash(hash)
        }
    }

    fun setPrivateBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            securityPreferences.setPrivateBiometricEnabled(enabled)
        }
    }

    fun setPrivateVaultHiddenFromHome(hidden: Boolean) {
        viewModelScope.launch {
            securityPreferences.setPrivateVaultHiddenFromHome(hidden)
        }
    }
}
