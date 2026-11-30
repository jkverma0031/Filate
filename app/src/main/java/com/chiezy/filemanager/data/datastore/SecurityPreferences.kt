package com.chiezy.filemanager.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.securityDataStore: DataStore<Preferences> by preferencesDataStore(name = "security_preferences")

enum class VaultLockType(val displayName: String) {
    PIN("PIN"),
    PATTERN("Pattern")
}

data class SecurityConfig(
    val appLockEnabled: Boolean = false,
    val appPinHash: String = "",
    val biometricEnabled: Boolean = true,
    val autoLockDelaySeconds: Long = 0L, // 0 = Immediate, 60 = 1 min, 300 = 5 min
    val privateVaultLockType: VaultLockType = VaultLockType.PIN,
    val privateStoragePinHash: String = "",
    val privatePatternHash: String = "",
    val privateBiometricEnabled: Boolean = true,
    val privateSecurityQuestion: String = "",
    val privateSecurityAnswerHash: String = "",
    val privateVaultHiddenFromHome: Boolean = false
) {
    val isVaultConfigured: Boolean
        get() = (if (privateVaultLockType == VaultLockType.PIN) privateStoragePinHash.isNotEmpty() else privatePatternHash.isNotEmpty()) &&
                privateSecurityQuestion.isNotBlank() &&
                privateSecurityAnswerHash.isNotBlank()
}

class SecurityPreferences private constructor(private val context: Context) {

    companion object {
        private val KEY_APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        private val KEY_APP_PIN_HASH = stringPreferencesKey("app_pin_hash")
        private val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        private val KEY_AUTO_LOCK_DELAY = longPreferencesKey("auto_lock_delay")
        private val KEY_LAST_BACKGROUND_TIME = longPreferencesKey("last_bg_time")
        private val KEY_PRIVATE_LOCK_TYPE = stringPreferencesKey("private_lock_type")
        private val KEY_PRIVATE_PIN_HASH = stringPreferencesKey("private_pin_hash")
        private val KEY_PRIVATE_PATTERN_HASH = stringPreferencesKey("private_pattern_hash")
        private val KEY_PRIVATE_BIOMETRIC = booleanPreferencesKey("private_biometric")
        private val KEY_PRIVATE_SECURITY_QUESTION = stringPreferencesKey("private_sec_question")
        private val KEY_PRIVATE_SECURITY_ANSWER_HASH = stringPreferencesKey("private_sec_ans_hash")
        private val KEY_PRIVATE_VAULT_HIDDEN_FROM_HOME = booleanPreferencesKey("private_vault_hidden_from_home")

        @Volatile
        private var INSTANCE: SecurityPreferences? = null

        fun getInstance(context: Context): SecurityPreferences {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SecurityPreferences(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    val securityConfigFlow: Flow<SecurityConfig> = context.securityDataStore.data.map { prefs ->
        val lockTypeStr = prefs[KEY_PRIVATE_LOCK_TYPE] ?: VaultLockType.PIN.name
        val lockType = try {
            VaultLockType.valueOf(lockTypeStr)
        } catch (_: Exception) {
            VaultLockType.PIN
        }

        SecurityConfig(
            appLockEnabled = prefs[KEY_APP_LOCK_ENABLED] ?: false,
            appPinHash = prefs[KEY_APP_PIN_HASH] ?: "",
            biometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: true,
            autoLockDelaySeconds = prefs[KEY_AUTO_LOCK_DELAY] ?: 0L,
            privateVaultLockType = lockType,
            privateStoragePinHash = prefs[KEY_PRIVATE_PIN_HASH] ?: "",
            privatePatternHash = prefs[KEY_PRIVATE_PATTERN_HASH] ?: "",
            privateBiometricEnabled = prefs[KEY_PRIVATE_BIOMETRIC] ?: true,
            privateSecurityQuestion = prefs[KEY_PRIVATE_SECURITY_QUESTION] ?: "",
            privateSecurityAnswerHash = prefs[KEY_PRIVATE_SECURITY_ANSWER_HASH] ?: "",
            privateVaultHiddenFromHome = prefs[KEY_PRIVATE_VAULT_HIDDEN_FROM_HOME] ?: false
        )
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[KEY_APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setAppPinHash(hash: String) {
        context.securityDataStore.edit {
            it[KEY_APP_PIN_HASH] = hash
            it[KEY_APP_LOCK_ENABLED] = hash.isNotEmpty()
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[KEY_BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAutoLockDelay(seconds: Long) {
        context.securityDataStore.edit { it[KEY_AUTO_LOCK_DELAY] = seconds }
    }

    suspend fun setLastBackgroundTime(timestamp: Long) {
        context.securityDataStore.edit { it[KEY_LAST_BACKGROUND_TIME] = timestamp }
    }

    suspend fun getLastBackgroundTime(): Long {
        var time = 0L
        context.securityDataStore.edit { time = it[KEY_LAST_BACKGROUND_TIME] ?: 0L }
        return time
    }

    suspend fun setPrivateLockType(type: VaultLockType) {
        context.securityDataStore.edit { it[KEY_PRIVATE_LOCK_TYPE] = type.name }
    }

    suspend fun setPrivatePinHash(hash: String) {
        context.securityDataStore.edit {
            it[KEY_PRIVATE_PIN_HASH] = hash
            it[KEY_PRIVATE_LOCK_TYPE] = VaultLockType.PIN.name
        }
    }

    suspend fun setPrivatePatternHash(hash: String) {
        context.securityDataStore.edit {
            it[KEY_PRIVATE_PATTERN_HASH] = hash
            it[KEY_PRIVATE_LOCK_TYPE] = VaultLockType.PATTERN.name
        }
    }

    suspend fun setPrivateSecurityQuestion(question: String, answerHash: String) {
        context.securityDataStore.edit {
            it[KEY_PRIVATE_SECURITY_QUESTION] = question
            it[KEY_PRIVATE_SECURITY_ANSWER_HASH] = answerHash
        }
    }

    suspend fun setPrivateBiometricEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[KEY_PRIVATE_BIOMETRIC] = enabled }
    }

    suspend fun setPrivateVaultHiddenFromHome(hidden: Boolean) {
        context.securityDataStore.edit { it[KEY_PRIVATE_VAULT_HIDDEN_FROM_HOME] = hidden }
    }

    suspend fun resetPrivateVaultLock() {
        context.securityDataStore.edit {
            it.remove(KEY_PRIVATE_PIN_HASH)
            it.remove(KEY_PRIVATE_PATTERN_HASH)
            it.remove(KEY_PRIVATE_SECURITY_QUESTION)
            it.remove(KEY_PRIVATE_SECURITY_ANSWER_HASH)
        }
    }
}
