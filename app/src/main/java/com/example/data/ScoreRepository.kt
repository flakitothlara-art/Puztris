package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.bloquesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "bloques_seis_prefs"
)

/**
 * Repositorio local persistente (equivalente a localStorage en Android)
 * para guardar el récord máximo y la preferencia de sonido.
 */
class ScoreRepository(private val context: Context) {

    private object Keys {
        val HIGH_SCORE = intPreferencesKey("high_score")
        val IS_MUTED = booleanPreferencesKey("is_muted")
    }

    val highScoreFlow: Flow<Int> = context.bloquesDataStore.data.map { prefs ->
        prefs[Keys.HIGH_SCORE] ?: 0
    }

    val isMutedFlow: Flow<Boolean> = context.bloquesDataStore.data.map { prefs ->
        prefs[Keys.IS_MUTED] ?: false
    }

    suspend fun saveHighScoreIfGreater(score: Int) {
        context.bloquesDataStore.edit { prefs ->
            val current = prefs[Keys.HIGH_SCORE] ?: 0
            if (score > current) {
                prefs[Keys.HIGH_SCORE] = score
            }
        }
    }

    suspend fun setMuted(muted: Boolean) {
        context.bloquesDataStore.edit { prefs ->
            prefs[Keys.IS_MUTED] = muted
        }
    }
}
