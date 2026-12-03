package com.pixistory.data.repo

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    /** "anthropic" or "gemini" */
    val aiProvider: String = "anthropic",
    val anthropicKey: String = "",
    val geminiKey: String = "",
    val anthropicModel: String = "claude-sonnet-5-5",
    val geminiModel: String = "gemini-2.5-flash",
    /** "system", "light" or "dark" */
    val theme: String = "system",
    val patchAlerts: Boolean = false,
    /** Tint the Shelf card with the shown device's colour. */
    val shelfMatchColor: Boolean = true,
    val shelfBackground: String = "midnight",
    val shelfBackgroundUri: String = "",
    val shelfMusicUri: String = "",
    val shelfFont: String = "sans",
    val shelfFontSize: Int = 24,
    val shelfFontColor: String = "#FFFFFFFF",
    /** "*" means every owned device; otherwise a comma-separated list of visible device IDs. */
    val shelfVisibleDeviceIds: String = "*",
    val shelfCycleSeconds: Int = 8,
    /** My Shelf ending screen and its display preferences. */
    val shelfShowMyShelf: Boolean = true,
    val shelfMyShelfSeconds: Int = 5,
    val shelfColumns: Int = 3,
    val shelfSortMode: String = "year",
    val shelfDisplayMode: String = "photo",
    val shelfSpecsVisible: String = "model,storage,ram,year",
    val syncShelfCustomization: Boolean = true,
    val myShelfMatchColor: Boolean = true,
    val myShelfBackground: String = "midnight",
    val myShelfBackgroundUri: String = "",
    val myShelfMusicUri: String = "",
    val myShelfFont: String = "sans",
    val myShelfFontSize: Int = 24,
    val myShelfFontColor: String = "#FFFFFFFF",
    val myShelfVisibleDeviceIds: String = "*",
    val myShelfColumns: Int = 3,
    val myShelfSortMode: String = "year",
    val myShelfDisplayMode: String = "photo",
    val myShelfSpecsVisible: String = "model,storage,ram,year",
    val notifDrops: Boolean = false,
    val notifDevices: Boolean = false,
    val notifLeaks: Boolean = false,
    val notifKilled: Boolean = false,
    val notifAvailability: Boolean = false,
    val patchDays: Int = 180,
    val autoSync: Boolean = true,
    val lastSync: Long = 0L,
    val currency: String = "PKR",
    val assetPrefix: String = "PX",
    val assetDigits: Int = 4,
    val assetUseCategory: Boolean = true,
    val nextAssetNumber: Int = 1,
)

/** Small key-value store in app-private storage. API keys never leave the phone except to the AI provider. */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("pixistory_settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    val current: AppSettings get() = _state.value

    @Synchronized
    fun update(block: (AppSettings) -> AppSettings) {
        val previous = _state.value
        var next = block(previous)
        if (next.syncShelfCustomization) {
            val animatedChanged =
                previous.shelfMatchColor != next.shelfMatchColor ||
                previous.shelfBackground != next.shelfBackground ||
                previous.shelfBackgroundUri != next.shelfBackgroundUri ||
                previous.shelfMusicUri != next.shelfMusicUri ||
                previous.shelfFont != next.shelfFont ||
                previous.shelfFontSize != next.shelfFontSize ||
                previous.shelfFontColor != next.shelfFontColor ||
                previous.shelfVisibleDeviceIds != next.shelfVisibleDeviceIds
            val myShelfChanged =
                previous.myShelfMatchColor != next.myShelfMatchColor ||
                previous.myShelfBackground != next.myShelfBackground ||
                previous.myShelfBackgroundUri != next.myShelfBackgroundUri ||
                previous.myShelfMusicUri != next.myShelfMusicUri ||
                previous.myShelfFont != next.myShelfFont ||
                previous.myShelfFontSize != next.myShelfFontSize ||
                previous.myShelfFontColor != next.myShelfFontColor ||
                previous.myShelfVisibleDeviceIds != next.myShelfVisibleDeviceIds

            if (animatedChanged && !myShelfChanged) {
                next = next.copy(
                    myShelfMatchColor = next.shelfMatchColor,
                    myShelfBackground = next.shelfBackground,
                    myShelfBackgroundUri = next.shelfBackgroundUri,
                    myShelfMusicUri = next.shelfMusicUri,
                    myShelfFont = next.shelfFont,
                    myShelfFontSize = next.shelfFontSize,
                    myShelfFontColor = next.shelfFontColor,
                    myShelfVisibleDeviceIds = next.shelfVisibleDeviceIds,
                )
            } else if (myShelfChanged && !animatedChanged) {
                next = next.copy(
                    shelfMatchColor = next.myShelfMatchColor,
                    shelfBackground = next.myShelfBackground,
                    shelfBackgroundUri = next.myShelfBackgroundUri,
                    shelfMusicUri = next.myShelfMusicUri,
                    shelfFont = next.myShelfFont,
                    shelfFontSize = next.myShelfFontSize,
                    shelfFontColor = next.myShelfFontColor,
                    shelfVisibleDeviceIds = next.myShelfVisibleDeviceIds,
                )
            }
        }
        _state.value = next
        save(next)
    }

    private fun load(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            aiProvider = prefs.getString("aiProvider", d.aiProvider) ?: d.aiProvider,
            anthropicKey = prefs.getString("anthropicKey", "") ?: "",
            geminiKey = prefs.getString("geminiKey", "") ?: "",
            anthropicModel = prefs.getString("anthropicModel", d.anthropicModel) ?: d.anthropicModel,
            geminiModel = prefs.getString("geminiModel", d.geminiModel) ?: d.geminiModel,
            theme = prefs.getString("theme", d.theme) ?: d.theme,
            patchAlerts = prefs.getBoolean("patchAlerts", d.patchAlerts),
            shelfMatchColor = prefs.getBoolean("shelfMatchColor", true),
            shelfBackground = prefs.getString("shelfBackground", d.shelfBackground) ?: d.shelfBackground,
            shelfBackgroundUri = prefs.getString("shelfBackgroundUri", "") ?: "",
            shelfMusicUri = prefs.getString("shelfMusicUri", "") ?: "",
            shelfFont = prefs.getString("shelfFont", d.shelfFont) ?: d.shelfFont,
            shelfFontSize = prefs.getInt("shelfFontSize", d.shelfFontSize),
            shelfFontColor = prefs.getString("shelfFontColor", d.shelfFontColor) ?: d.shelfFontColor,
            shelfVisibleDeviceIds = prefs.getString("shelfVisibleDeviceIds", d.shelfVisibleDeviceIds) ?: d.shelfVisibleDeviceIds,
            shelfCycleSeconds = prefs.getInt("shelfCycleSeconds", d.shelfCycleSeconds),
            shelfShowMyShelf = prefs.getBoolean("shelfShowMyShelf", d.shelfShowMyShelf),
            shelfMyShelfSeconds = prefs.getInt("shelfMyShelfSeconds", d.shelfMyShelfSeconds),
            shelfColumns = prefs.getInt("shelfColumns", d.shelfColumns),
            shelfSortMode = prefs.getString("shelfSortMode", d.shelfSortMode) ?: d.shelfSortMode,
            shelfDisplayMode = prefs.getString("shelfDisplayMode", d.shelfDisplayMode) ?: d.shelfDisplayMode,
            shelfSpecsVisible = prefs.getString("shelfSpecsVisible", d.shelfSpecsVisible) ?: d.shelfSpecsVisible,
            syncShelfCustomization = prefs.getBoolean("syncShelfCustomization", true),
            myShelfMatchColor = prefs.getBoolean("myShelfMatchColor", prefs.getBoolean("shelfMatchColor", d.myShelfMatchColor)),
            myShelfBackground = prefs.getString("myShelfBackground", prefs.getString("shelfBackground", d.myShelfBackground)) ?: d.myShelfBackground,
            myShelfBackgroundUri = prefs.getString("myShelfBackgroundUri", prefs.getString("shelfBackgroundUri", "")) ?: "",
            myShelfMusicUri = prefs.getString("myShelfMusicUri", prefs.getString("shelfMusicUri", "")) ?: "",
            myShelfFont = prefs.getString("myShelfFont", prefs.getString("shelfFont", d.myShelfFont)) ?: d.myShelfFont,
            myShelfFontSize = prefs.getInt("myShelfFontSize", prefs.getInt("shelfFontSize", d.myShelfFontSize)),
            myShelfFontColor = prefs.getString("myShelfFontColor", prefs.getString("shelfFontColor", d.myShelfFontColor)) ?: d.myShelfFontColor,
            myShelfVisibleDeviceIds = prefs.getString("myShelfVisibleDeviceIds", prefs.getString("shelfVisibleDeviceIds", d.myShelfVisibleDeviceIds)) ?: d.myShelfVisibleDeviceIds,
            myShelfColumns = prefs.getInt("myShelfColumns", d.myShelfColumns),
            myShelfSortMode = prefs.getString("myShelfSortMode", d.myShelfSortMode) ?: d.myShelfSortMode,
            myShelfDisplayMode = prefs.getString("myShelfDisplayMode", d.myShelfDisplayMode) ?: d.myShelfDisplayMode,
            myShelfSpecsVisible = prefs.getString("myShelfSpecsVisible", d.myShelfSpecsVisible) ?: d.myShelfSpecsVisible,
            notifDrops = prefs.getBoolean("notifDrops", false),
            notifDevices = prefs.getBoolean("notifDevices", false),
            notifLeaks = prefs.getBoolean("notifLeaks", false),
            notifKilled = prefs.getBoolean("notifKilled", false),
            notifAvailability = prefs.getBoolean("notifAvailability", false),
            patchDays = prefs.getInt("patchDays", d.patchDays),
            autoSync = prefs.getBoolean("autoSync", d.autoSync),
            lastSync = prefs.getLong("lastSync", 0L),
            currency = prefs.getString("currency", d.currency) ?: d.currency,
            assetPrefix = prefs.getString("assetPrefix", d.assetPrefix) ?: d.assetPrefix,
            assetDigits = prefs.getInt("assetDigits", d.assetDigits),
            assetUseCategory = prefs.getBoolean("assetUseCategory", d.assetUseCategory),
            nextAssetNumber = prefs.getInt("nextAssetNumber", d.nextAssetNumber),
        )
    }

    private fun save(s: AppSettings) {
        prefs.edit()
            .putString("aiProvider", s.aiProvider)
            .putString("anthropicKey", s.anthropicKey)
            .putString("geminiKey", s.geminiKey)
            .putString("anthropicModel", s.anthropicModel)
            .putString("geminiModel", s.geminiModel)
            .putString("theme", s.theme)
            .putBoolean("patchAlerts", s.patchAlerts)
.putBoolean("shelfMatchColor", s.shelfMatchColor)
            .putString("shelfBackground", s.shelfBackground)
            .putString("shelfBackgroundUri", s.shelfBackgroundUri)
            .putString("shelfMusicUri", s.shelfMusicUri)
            .putString("shelfFont", s.shelfFont)
            .putInt("shelfFontSize", s.shelfFontSize)
            .putString("shelfFontColor", s.shelfFontColor)
            .putString("shelfVisibleDeviceIds", s.shelfVisibleDeviceIds)
            .putInt("shelfCycleSeconds", s.shelfCycleSeconds)
            .putBoolean("shelfShowMyShelf", s.shelfShowMyShelf)
            .putInt("shelfMyShelfSeconds", s.shelfMyShelfSeconds)
            .putInt("shelfColumns", s.shelfColumns)
            .putString("shelfSortMode", s.shelfSortMode)
            .putString("shelfDisplayMode", s.shelfDisplayMode)
            .putString("shelfSpecsVisible", s.shelfSpecsVisible)
            .putBoolean("syncShelfCustomization", s.syncShelfCustomization)
            .putBoolean("myShelfMatchColor", s.myShelfMatchColor)
            .putString("myShelfBackground", s.myShelfBackground)
            .putString("myShelfBackgroundUri", s.myShelfBackgroundUri)
            .putString("myShelfMusicUri", s.myShelfMusicUri)
            .putString("myShelfFont", s.myShelfFont)
            .putInt("myShelfFontSize", s.myShelfFontSize)
            .putString("myShelfFontColor", s.myShelfFontColor)
            .putString("myShelfVisibleDeviceIds", s.myShelfVisibleDeviceIds)
            .putInt("myShelfColumns", s.myShelfColumns)
            .putString("myShelfSortMode", s.myShelfSortMode)
            .putString("myShelfDisplayMode", s.myShelfDisplayMode)
            .putString("myShelfSpecsVisible", s.myShelfSpecsVisible)
            .putBoolean("notifDrops", s.notifDrops)
            .putBoolean("notifDevices", s.notifDevices)
            .putBoolean("notifLeaks", s.notifLeaks)
            .putBoolean("notifKilled", s.notifKilled)
            .putBoolean("notifAvailability", s.notifAvailability)
            .putInt("patchDays", s.patchDays)
            .putBoolean("autoSync", s.autoSync)
            .putLong("lastSync", s.lastSync)
            .putString("currency", s.currency)
            .putString("assetPrefix", s.assetPrefix)
            .putInt("assetDigits", s.assetDigits)
            .putBoolean("assetUseCategory", s.assetUseCategory)
            .putInt("nextAssetNumber", s.nextAssetNumber)
            .apply()
    }
}
