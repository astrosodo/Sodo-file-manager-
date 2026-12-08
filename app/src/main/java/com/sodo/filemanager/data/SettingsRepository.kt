package com.sodo.filemanager.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** حفظ الإعدادات في SharedPreferences. */
class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences("sodo_settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppPrefs> = _state.asStateFlow()

    private fun read(): AppPrefs {
        val sortKey = runCatching {
            SortKey.valueOf(prefs.getString("sortKey", SortKey.NAME.name) ?: SortKey.NAME.name)
        }.getOrDefault(SortKey.NAME)

        val dark = when (prefs.getInt("darkMode", 0)) {
            1 -> false
            2 -> true
            else -> null
        }

        return AppPrefs(
            showHidden = prefs.getBoolean("showHidden", false),
            grid = prefs.getBoolean("grid", true),
            sortKey = sortKey,
            sortAsc = prefs.getBoolean("sortAsc", true),
            darkTheme = dark,
            seedColor = prefs.getLong("seedColor", 0L),
            rootEnabled = prefs.getBoolean("rootEnabled", false),
        )
    }

    fun update(transform: (AppPrefs) -> AppPrefs) {
        val next = transform(_state.value)
        _state.value = next
        prefs.edit()
            .putBoolean("showHidden", next.showHidden)
            .putBoolean("grid", next.grid)
            .putString("sortKey", next.sortKey.name)
            .putBoolean("sortAsc", next.sortAsc)
            .putInt("darkMode", when (next.darkTheme) {
                null -> 0
                false -> 1
                true -> 2
            })
            .putLong("seedColor", next.seedColor)
            .putBoolean("rootEnabled", next.rootEnabled)
            .apply()
    }
}
