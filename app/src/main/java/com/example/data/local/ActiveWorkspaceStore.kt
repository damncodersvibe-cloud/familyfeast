package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

private val Context.familyFeastDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "family_feast_workspace_prefs"
)

class ActiveWorkspaceStore(private val context: Context) {

    private fun activeFamilyKey(uid: String) = stringPreferencesKey("active_family_$uid")
    private val themeModeKey = stringPreferencesKey("theme_mode")

    fun observeActiveFamilyId(uid: String): Flow<String?> {
        return context.familyFeastDataStore.data.map { prefs ->
            prefs[activeFamilyKey(uid)]?.takeIf { it.isNotBlank() }
        }
    }

    fun observeThemeMode(): Flow<String> {
        return context.familyFeastDataStore.data.map { prefs ->
            prefs[themeModeKey] ?: "dark"
        }
    }

    suspend fun setActiveFamilyId(uid: String, familyId: String) {
        context.familyFeastDataStore.edit { prefs ->
            if (familyId.isBlank()) {
                prefs.remove(activeFamilyKey(uid))
            } else {
                prefs[activeFamilyKey(uid)] = familyId
            }
        }
    }

    suspend fun clearForUser(uid: String) {
        context.familyFeastDataStore.edit { prefs ->
            prefs.remove(activeFamilyKey(uid))
        }
    }

    suspend fun setThemeMode(mode: String) {
        context.familyFeastDataStore.edit { prefs ->
            prefs[themeModeKey] = mode
        }
    }

    // -------------------------------------------------------------------------
    // Phase 6: Local Cooking Session Recovery & History Cache
    // -------------------------------------------------------------------------

    private fun cookingSnapshotKey(uid: String, familyId: String) =
        stringPreferencesKey("cook_snapshot_${uid}_${familyId}")

    private fun cookingHistoryKey(uid: String, familyId: String) =
        stringPreferencesKey("cook_history_${uid}_${familyId}")

    suspend fun saveCookingSnapshotJson(uid: String, familyId: String, json: String) {
        if (uid.isBlank() || familyId.isBlank()) return
        context.familyFeastDataStore.edit { prefs ->
            prefs[cookingSnapshotKey(uid, familyId)] = json
        }
    }

    suspend fun loadCookingSnapshotJson(uid: String, familyId: String): String? {
        if (uid.isBlank() || familyId.isBlank()) return null
        return context.familyFeastDataStore.data.map { prefs ->
            prefs[cookingSnapshotKey(uid, familyId)]?.takeIf { it.isNotBlank() }
        }.firstOrNull()
    }

    suspend fun clearCookingSnapshot(uid: String, familyId: String) {
        if (uid.isBlank() || familyId.isBlank()) return
        context.familyFeastDataStore.edit { prefs ->
            prefs.remove(cookingSnapshotKey(uid, familyId))
        }
    }

    suspend fun saveLocalCookingHistoryJson(uid: String, familyId: String, json: String) {
        if (uid.isBlank() || familyId.isBlank()) return
        context.familyFeastDataStore.edit { prefs ->
            prefs[cookingHistoryKey(uid, familyId)] = json
        }
    }

    suspend fun loadLocalCookingHistoryJson(uid: String, familyId: String): String? {
        if (uid.isBlank() || familyId.isBlank()) return null
        return context.familyFeastDataStore.data.map { prefs ->
            prefs[cookingHistoryKey(uid, familyId)]?.takeIf { it.isNotBlank() }
        }.firstOrNull()
    }
}
