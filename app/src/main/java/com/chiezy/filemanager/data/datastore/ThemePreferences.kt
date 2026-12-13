package com.chiezy.filemanager.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.chiezy.filemanager.data.model.AccentColor
import com.chiezy.filemanager.data.model.DesignerTheme
import com.chiezy.filemanager.data.model.SubscriptionPlan
import com.chiezy.filemanager.data.model.SubscriptionState
import com.chiezy.filemanager.data.model.ThemeConfig
import com.chiezy.filemanager.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "theme_preferences")

class ThemePreferences private constructor(private val context: Context) {

    companion object {
        private const val PREFS_NAME = "theme_cache_prefs"
        private const val KEY_CACHED_THEME_MODE = "cached_theme_mode"
        private const val KEY_CACHED_ACCENT_COLOR = "cached_accent_color"
        private const val KEY_CACHED_DESIGNER_THEME = "cached_designer_theme"
        private const val KEY_APP_OPEN_COUNT = "app_open_count"

        private val THEME_MODE = intPreferencesKey("theme_mode")
        private val ACCENT_COLOR = intPreferencesKey("accent_color")
        private val KEY_DESIGNER_THEME = stringPreferencesKey("designer_theme")
        private val KEY_IS_SUBSCRIBED = booleanPreferencesKey("is_subscribed")
        private val KEY_SUB_PLAN = stringPreferencesKey("sub_plan")
        private val KEY_IS_TRIAL = booleanPreferencesKey("is_trial")
        private val KEY_SUB_EXPIRES_AT = longPreferencesKey("sub_expires_at")
        private val KEY_PURCHASED_THEMES = stringSetPreferencesKey("purchased_themes")
        private val KEY_PURCHASED_TOOLS = stringSetPreferencesKey("purchased_tools")
        private val KEY_SUB_FROM_PLAY = booleanPreferencesKey("sub_from_play")
        private val KEY_IS_LIFETIME_UNLOCKED = booleanPreferencesKey("is_lifetime_unlocked")
        private val KEY_ENTITLEMENT_SIG = stringPreferencesKey("entitlement_sig")
        private val KEY_SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
        private val KEY_SEARCH_HISTORY = stringSetPreferencesKey("search_history")
        private val KEY_PINNED_PATHS = stringSetPreferencesKey("pinned_paths")
        private val KEY_HOME_SECTIONS = stringPreferencesKey("home_sections")

        val DEFAULT_HOME_SECTIONS = listOf(
            "TOOLS",
            "STORAGE",
            "CATEGORIES",
            "QUICK_ACCESS"
        )

        @Volatile
        private var INSTANCE: ThemePreferences? = null

        fun getInstance(context: Context): ThemePreferences {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ThemePreferences(context.applicationContext).also { INSTANCE = it }
            }
        }

        fun normalizePinPath(path: String): String {
            return runCatching { java.io.File(path).canonicalPath }
                .getOrElse { path }
                .trimEnd('/')
        }

        fun isPathPinned(path: String, pinnedPaths: Set<String>): Boolean {
            if (pinnedPaths.contains(path)) return true
            val normalized = normalizePinPath(path)
            return pinnedPaths.any { normalizePinPath(it) == normalized }
        }
    }

    private val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var cachedThemeConfig: ThemeConfig = loadCachedThemeConfig()

    private fun loadCachedThemeConfig(): ThemeConfig {
        val modeOrdinal = sharedPrefs.getInt(KEY_CACHED_THEME_MODE, ThemeMode.SYSTEM.ordinal)
        val accentOrdinal = sharedPrefs.getInt(KEY_CACHED_ACCENT_COLOR, AccentColor.OCEAN_BLUE.ordinal)
        val designerId = sharedPrefs.getString(KEY_CACHED_DESIGNER_THEME, DesignerTheme.CLASSIC.id)
        val mode = ThemeMode.entries.getOrElse(modeOrdinal) { ThemeMode.SYSTEM }
        val accent = AccentColor.entries.getOrElse(accentOrdinal) { AccentColor.OCEAN_BLUE }
        val designer = DesignerTheme.fromId(designerId)
        return ThemeConfig(themeMode = mode, accentColor = accent, designerTheme = designer)
    }

    fun getCachedThemeConfig(): ThemeConfig = cachedThemeConfig

    private fun updateCache(config: ThemeConfig) {
        cachedThemeConfig = config
        sharedPrefs.edit()
            .putInt(KEY_CACHED_THEME_MODE, config.themeMode.ordinal)
            .putInt(KEY_CACHED_ACCENT_COLOR, config.accentColor.ordinal)
            .putString(KEY_CACHED_DESIGNER_THEME, config.designerTheme.id)
            .apply()
    }

    val subscriptionStateFlow: Flow<SubscriptionState> = context.dataStore.data.map { prefs ->
        if (!isEntitlementValid(prefs)) {
            return@map SubscriptionState()
        }
        val isSub = prefs[KEY_IS_SUBSCRIBED] ?: false
        val planId = prefs[KEY_SUB_PLAN]
        val plan = SubscriptionPlan.entries.firstOrNull { it.id == planId }
        val isTrial = prefs[KEY_IS_TRIAL] ?: false
        val expiresAt = prefs[KEY_SUB_EXPIRES_AT] ?: 0L
        val purchasedThemes = prefs[KEY_PURCHASED_THEMES] ?: emptySet()
        val purchasedTools = prefs[KEY_PURCHASED_TOOLS] ?: emptySet()
        val isLifetime = prefs[KEY_IS_LIFETIME_UNLOCKED] ?: false
        SubscriptionState(
            isSubscribed = isSub,
            activePlan = plan,
            isTrialActive = isTrial,
            expiresAtMs = expiresAt,
            purchasedThemeIds = purchasedThemes,
            purchasedToolIds = purchasedTools,
            isLifetimeUnlocked = isLifetime
        )
    }

    val themeConfigFlow: Flow<ThemeConfig> = context.dataStore.data.map { prefs ->
        val valid = isEntitlementValid(prefs)
        val isSub = valid && (prefs[KEY_IS_SUBSCRIBED] ?: false)
        val isLifetime = valid && (prefs[KEY_IS_LIFETIME_UNLOCKED] ?: false)
        val expiresAt = if (valid) (prefs[KEY_SUB_EXPIRES_AT] ?: 0L) else 0L
        val isProActive = isLifetime || (isSub && (expiresAt == 0L || System.currentTimeMillis() < expiresAt))
        val purchased = if (valid) (prefs[KEY_PURCHASED_THEMES] ?: emptySet()) else emptySet()

        val rawDesigner = DesignerTheme.fromId(prefs[KEY_DESIGNER_THEME])
        // Enforce: subscription allows free use of designer themes ONLY while subscription is active
        val effectiveDesigner = if (rawDesigner.isFree || isProActive || purchased.contains(rawDesigner.id)) {
            rawDesigner
        } else {
            DesignerTheme.CLASSIC
        }

        val config = ThemeConfig(
            themeMode = ThemeMode.entries.getOrElse(prefs[THEME_MODE] ?: 0) { ThemeMode.SYSTEM },
            accentColor = AccentColor.entries.getOrElse(prefs[ACCENT_COLOR] ?: 0) { AccentColor.OCEAN_BLUE },
            designerTheme = effectiveDesigner
        )
        updateCache(config)
        config
    }

    val showHiddenFilesFlow: Flow<Boolean> = context.dataStore.data.map {
        false
    }

    val searchHistoryFlow: Flow<List<String>> = context.dataStore.data.map { prefs ->
        (prefs[KEY_SEARCH_HISTORY] ?: emptySet()).toList().reversed()
    }

    val pinnedPathsFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[KEY_PINNED_PATHS] ?: emptySet()
    }

    val homeSectionsFlow: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val saved = prefs[KEY_HOME_SECTIONS]
        if (!saved.isNullOrBlank()) {
            saved.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        } else {
            DEFAULT_HOME_SECTIONS
        }
    }

    suspend fun updateHomeSections(sections: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_HOME_SECTIONS] = sections.joinToString(",")
        }
    }

    suspend fun togglePin(path: String) {
        val normalized = normalizePinPath(path)
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_PINNED_PATHS] ?: emptySet()).toMutableSet()
            val matching = current.filter { it == path || normalizePinPath(it) == normalized }
            if (matching.isNotEmpty()) {
                current.removeAll(matching.toSet())
            } else {
                current.add(normalized)
            }
            prefs[KEY_PINNED_PATHS] = current
        }
    }

    suspend fun setPinned(paths: Collection<String>, pinned: Boolean) {
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_PINNED_PATHS] ?: emptySet()).toMutableSet()
            val normalizedTargets = paths.map { normalizePinPath(it) }.toSet()
            if (pinned) {
                normalizedTargets.forEach { norm ->
                    if (current.none { normalizePinPath(it) == norm }) {
                        current.add(norm)
                    }
                }
            } else {
                current.removeAll { it in paths || normalizePinPath(it) in normalizedTargets }
            }
            prefs[KEY_PINNED_PATHS] = current
        }
    }

    suspend fun unpin(path: String) {
        val normalized = normalizePinPath(path)
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_PINNED_PATHS] ?: emptySet()).toMutableSet()
            current.removeAll { it == path || normalizePinPath(it) == normalized }
            prefs[KEY_PINNED_PATHS] = current
        }
    }

    suspend fun clearAllPinned() {
        context.dataStore.edit { prefs ->
            prefs[KEY_PINNED_PATHS] = emptySet()
        }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        updateCache(cachedThemeConfig.copy(themeMode = mode))
        context.dataStore.edit { prefs ->
            prefs[THEME_MODE] = mode.ordinal
        }
    }

    suspend fun updateAccentColor(color: AccentColor) {
        updateCache(cachedThemeConfig.copy(accentColor = color))
        context.dataStore.edit { prefs ->
            prefs[ACCENT_COLOR] = color.ordinal
        }
    }

    suspend fun updateDesignerTheme(theme: DesignerTheme) {
        updateCache(cachedThemeConfig.copy(designerTheme = theme))
        context.dataStore.edit { prefs ->
            prefs[KEY_DESIGNER_THEME] = theme.id
        }
    }

    /**
     * Records an app launch and returns true if this is every 3rd launch.
     */
    fun recordAppOpenAndCheckIfShowSubscription(): Boolean {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentCount = sp.getInt(KEY_APP_OPEN_COUNT, 0) + 1
        sp.edit().putInt(KEY_APP_OPEN_COUNT, currentCount).apply()
        return currentCount % 3 == 0
    }

    fun getViewMode(scopeKey: String, defaultGrid: Boolean = false): Boolean =
        sharedPrefs.getBoolean("view_grid_$scopeKey", defaultGrid)

    fun setViewMode(scopeKey: String, isGrid: Boolean) {
        sharedPrefs.edit().putBoolean("view_grid_$scopeKey", isGrid).apply()
    }

    fun getSortOrder(scopeKey: String): com.chiezy.filemanager.data.model.SortOrder {
        val typeName = sharedPrefs.getString("sort_type_$scopeKey", null)
        val type = typeName?.let {
            runCatching { com.chiezy.filemanager.data.model.SortType.valueOf(it) }.getOrNull()
        } ?: com.chiezy.filemanager.data.model.SortType.NAME
        val asc = sharedPrefs.getBoolean("sort_asc_$scopeKey", true)
        return com.chiezy.filemanager.data.model.SortOrder(type = type, ascending = asc)
    }

    fun setSortOrder(scopeKey: String, order: com.chiezy.filemanager.data.model.SortOrder) {
        sharedPrefs.edit()
            .putString("sort_type_$scopeKey", order.type.name)
            .putBoolean("sort_asc_$scopeKey", order.ascending)
            .apply()
    }

    private fun computeEntitlementSignature(
        isSub: Boolean,
        planId: String?,
        isTrial: Boolean,
        expiresAt: Long,
        subFromPlay: Boolean,
        isLifetime: Boolean,
        purchasedThemes: Set<String>,
        purchasedTools: Set<String>
    ): String {
        val payload = buildString {
            append(isSub).append('|')
            append(planId.orEmpty()).append('|')
            append(isTrial).append('|')
            append(expiresAt).append('|')
            append(subFromPlay).append('|')
            append(isLifetime).append('|')
            append(purchasedThemes.sorted().joinToString(",")).append('|')
            append(purchasedTools.sorted().joinToString(","))
        }
        val deviceId = runCatching {
            android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            )
        }.getOrNull().orEmpty()
        val secret = "${context.packageName}:FilateProV2:$deviceId".toByteArray(Charsets.UTF_8)
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(javax.crypto.spec.SecretKeySpec(secret, "HmacSHA256"))
        return mac.doFinal(payload.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    private fun isEntitlementValid(prefs: Preferences): Boolean {
        val isSub = prefs[KEY_IS_SUBSCRIBED] ?: false
        val isLifetime = prefs[KEY_IS_LIFETIME_UNLOCKED] ?: false
        val purchasedThemes = prefs[KEY_PURCHASED_THEMES] ?: emptySet()
        val purchasedTools = prefs[KEY_PURCHASED_TOOLS] ?: emptySet()
        if (!isSub && !isLifetime && purchasedThemes.isEmpty() && purchasedTools.isEmpty()) return true
        val sig = prefs[KEY_ENTITLEMENT_SIG] ?: return false
        val expected = computeEntitlementSignature(
            isSub = isSub,
            planId = prefs[KEY_SUB_PLAN],
            isTrial = prefs[KEY_IS_TRIAL] ?: false,
            expiresAt = prefs[KEY_SUB_EXPIRES_AT] ?: 0L,
            subFromPlay = prefs[KEY_SUB_FROM_PLAY] ?: false,
            isLifetime = isLifetime,
            purchasedThemes = purchasedThemes,
            purchasedTools = purchasedTools
        )
        return java.security.MessageDigest.isEqual(
            sig.toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8)
        )
    }

    private fun androidx.datastore.preferences.core.MutablePreferences.signEntitlements() {
        this[KEY_ENTITLEMENT_SIG] = computeEntitlementSignature(
            isSub = this[KEY_IS_SUBSCRIBED] ?: false,
            planId = this[KEY_SUB_PLAN],
            isTrial = this[KEY_IS_TRIAL] ?: false,
            expiresAt = this[KEY_SUB_EXPIRES_AT] ?: 0L,
            subFromPlay = this[KEY_SUB_FROM_PLAY] ?: false,
            isLifetime = this[KEY_IS_LIFETIME_UNLOCKED] ?: false,
            purchasedThemes = this[KEY_PURCHASED_THEMES] ?: emptySet(),
            purchasedTools = this[KEY_PURCHASED_TOOLS] ?: emptySet()
        )
    }

    suspend fun unlockLifetime() {
        context.dataStore.edit { prefs ->
            prefs[KEY_IS_LIFETIME_UNLOCKED] = true
            prefs.signEntitlements()
        }
    }

    /** Local/debug subscription activation with explicit duration (+ optional 3-day trial). */
    suspend fun activateSubscription(plan: SubscriptionPlan, withTrial: Boolean = true) {
        val daysMs = (plan.durationDays + if (withTrial) 3 else 0) * 24L * 60L * 60L * 1000L
        val expiresAt = System.currentTimeMillis() + daysMs
        context.dataStore.edit { prefs ->
            prefs[KEY_IS_SUBSCRIBED] = true
            prefs[KEY_SUB_PLAN] = plan.id
            prefs[KEY_IS_TRIAL] = withTrial
            prefs[KEY_SUB_EXPIRES_AT] = expiresAt
            prefs[KEY_SUB_FROM_PLAY] = false
            prefs.signEntitlements()
        }
    }

    /**
     * Syncs Google Play subscription state without fabricating/extending a +3-day local trial
     * on every cold start. When [activePlan] is null, clears only Play-sourced subscriptions so
     * local debug-fallback test trials remain intact until they expire or are cancelled.
     */
    suspend fun syncSubscriptionFromPlay(activePlan: SubscriptionPlan?) {
        context.dataStore.edit { prefs ->
            if (activePlan != null) {
                val alreadySynced = prefs[KEY_IS_SUBSCRIBED] == true &&
                    prefs[KEY_SUB_PLAN] == activePlan.id &&
                    prefs[KEY_SUB_FROM_PLAY] == true &&
                    prefs[KEY_SUB_EXPIRES_AT] == 0L &&
                    prefs[KEY_IS_TRIAL] == false &&
                    !prefs[KEY_ENTITLEMENT_SIG].isNullOrBlank()
                if (!alreadySynced) {
                    prefs[KEY_IS_SUBSCRIBED] = true
                    prefs[KEY_SUB_PLAN] = activePlan.id
                    prefs[KEY_IS_TRIAL] = false
                    prefs[KEY_SUB_EXPIRES_AT] = 0L
                    prefs[KEY_SUB_FROM_PLAY] = true
                    prefs.signEntitlements()
                }
            } else if (prefs[KEY_SUB_FROM_PLAY] == true) {
                prefs[KEY_IS_SUBSCRIBED] = false
                prefs[KEY_IS_TRIAL] = false
                prefs[KEY_SUB_EXPIRES_AT] = 0L
                prefs[KEY_SUB_FROM_PLAY] = false

                val purchased = prefs[KEY_PURCHASED_THEMES] ?: emptySet()
                val currentTheme = DesignerTheme.fromId(prefs[KEY_DESIGNER_THEME])
                if (!currentTheme.isFree && !purchased.contains(currentTheme.id)) {
                    prefs[KEY_DESIGNER_THEME] = DesignerTheme.CLASSIC.id
                    updateCache(cachedThemeConfig.copy(designerTheme = DesignerTheme.CLASSIC))
                }
                prefs.signEntitlements()
            }
        }
    }

    suspend fun cancelSubscription() {
        context.dataStore.edit { prefs ->
            prefs[KEY_IS_SUBSCRIBED] = false
            prefs[KEY_IS_TRIAL] = false
            prefs[KEY_SUB_EXPIRES_AT] = 0L
            prefs[KEY_SUB_FROM_PLAY] = false

            val purchased = prefs[KEY_PURCHASED_THEMES] ?: emptySet()
            val currentTheme = DesignerTheme.fromId(prefs[KEY_DESIGNER_THEME])
            if (!currentTheme.isFree && !purchased.contains(currentTheme.id)) {
                prefs[KEY_DESIGNER_THEME] = DesignerTheme.CLASSIC.id
                updateCache(cachedThemeConfig.copy(designerTheme = DesignerTheme.CLASSIC))
            }
            prefs.signEntitlements()
        }
    }

    suspend fun purchaseTheme(theme: DesignerTheme) {
        updateCache(cachedThemeConfig.copy(designerTheme = theme))
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_PURCHASED_THEMES] ?: emptySet()).toMutableSet()
            current.add(theme.id)
            prefs[KEY_PURCHASED_THEMES] = current
            prefs[KEY_DESIGNER_THEME] = theme.id
            prefs.signEntitlements()
        }
    }

    suspend fun purchaseTool(toolId: String) {
        val clean = toolId.trim()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_PURCHASED_TOOLS] ?: emptySet()).toMutableSet()
            if (current.add(clean)) {
                prefs[KEY_PURCHASED_TOOLS] = current
                prefs.signEntitlements()
            } else if (prefs[KEY_ENTITLEMENT_SIG].isNullOrBlank()) {
                prefs.signEntitlements()
            }
        }
    }

    suspend fun updateShowHiddenFiles(show: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SHOW_HIDDEN_FILES] = show
        }
    }

    suspend fun addSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_SEARCH_HISTORY] ?: emptySet()).toMutableSet()
            current.add(clean)
            if (current.size > 15) {
                current.remove(current.first())
            }
            prefs[KEY_SEARCH_HISTORY] = current
        }
    }

    suspend fun removeSearchQuery(query: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_SEARCH_HISTORY] ?: emptySet()).toMutableSet()
            current.remove(query)
            prefs[KEY_SEARCH_HISTORY] = current
        }
    }

    suspend fun clearSearchHistory() {
        context.dataStore.edit { prefs ->
            prefs[KEY_SEARCH_HISTORY] = emptySet()
        }
    }
}
