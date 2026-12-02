package ru.gulaytochka.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("gulay_prefs")

class Prefs(private val context: Context) {
    private val scheduleEnabled = booleanPreferencesKey("schedule_enabled")
    private val manualActive = booleanPreferencesKey("manual_active")
    private val manualPlaceId = longPreferencesKey("manual_place_id")
    private val manualLat = doublePreferencesKey("manual_lat")
    private val manualLng = doublePreferencesKey("manual_lng")
    private val manualLabel = stringPreferencesKey("manual_label")
    private val hideMockPackages = stringPreferencesKey("hide_mock_packages")

    val scheduleEnabledFlow: Flow<Boolean> =
        context.dataStore.data.map { it[scheduleEnabled] ?: false }

    val manualActiveFlow: Flow<Boolean> =
        context.dataStore.data.map { it[manualActive] ?: false }

    val hideMockPackagesFlow: Flow<Set<String>> =
        context.dataStore.data.map { prefs ->
            prefs[hideMockPackages].toPackageSet()
        }

    suspend fun setScheduleEnabled(value: Boolean) {
        context.dataStore.edit { it[scheduleEnabled] = value }
    }

    suspend fun setManualPin(
        active: Boolean,
        placeId: Long? = null,
        lat: Double? = null,
        lng: Double? = null,
        label: String? = null,
    ) {
        context.dataStore.edit { prefs ->
            prefs[manualActive] = active
            if (placeId != null) prefs[manualPlaceId] = placeId else prefs.remove(manualPlaceId)
            if (lat != null) prefs[manualLat] = lat else prefs.remove(manualLat)
            if (lng != null) prefs[manualLng] = lng else prefs.remove(manualLng)
            if (label != null) prefs[manualLabel] = label else prefs.remove(manualLabel)
        }
    }

    /** Always wipe place/coords/label — not only the active flag. */
    suspend fun clearManualPin() {
        context.dataStore.edit { prefs ->
            prefs[manualActive] = false
            prefs.remove(manualPlaceId)
            prefs.remove(manualLat)
            prefs.remove(manualLng)
            prefs.remove(manualLabel)
        }
    }

    suspend fun snapshot(): PrefsSnapshot {
        val p = context.dataStore.data.first()
        return PrefsSnapshot(
            scheduleEnabled = p[scheduleEnabled] ?: false,
            manualActive = p[manualActive] ?: false,
            manualPlaceId = p[manualPlaceId],
            manualLat = p[manualLat],
            manualLng = p[manualLng],
            manualLabel = p[manualLabel],
            hideMockPackages = p[hideMockPackages].toPackageSet(),
        )
    }

    suspend fun setHideMockPackages(packages: Set<String>) {
        context.dataStore.edit {
            it[hideMockPackages] = packages.sorted().joinToString(",")
        }
    }
}

private fun String?.toPackageSet(): Set<String> =
    this?.split(',')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.toSet()
        ?: emptySet()

data class PrefsSnapshot(
    val scheduleEnabled: Boolean = false,
    val manualActive: Boolean = false,
    val manualPlaceId: Long? = null,
    val manualLat: Double? = null,
    val manualLng: Double? = null,
    val manualLabel: String? = null,
    val hideMockPackages: Set<String> = emptySet(),
)
