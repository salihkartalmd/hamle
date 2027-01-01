package com.salihkartal.hamle.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.hamleDataStore: DataStore<Preferences> by preferencesDataStore(name = "hamle_store")

class HamleRepository(private val context: Context) {

  val stateFlow: Flow<HamleState> = context.hamleDataStore.data.map { prefs ->
    val raw = prefs[KEY_STATE_JSON] ?: return@map HamleState()
    runCatching { sharedJson.decodeFromString<HamleState>(raw) }
      .getOrElse { HamleState() }
  }

  suspend fun getCurrentState(): HamleState = stateFlow.first()

  suspend fun saveState(state: HamleState) {
    val encoded = sharedJson.encodeToString(state)
    context.hamleDataStore.edit { prefs ->
      prefs[KEY_STATE_JSON] = encoded
    }
  }

  suspend fun updateState(transform: (HamleState) -> HamleState): HamleState {
    var result = HamleState()
    context.hamleDataStore.edit { prefs ->
      val current = prefs[KEY_STATE_JSON]
        ?.let { runCatching { sharedJson.decodeFromString<HamleState>(it) }.getOrNull() }
        ?: HamleState()
      result = transform(current)
      prefs[KEY_STATE_JSON] = sharedJson.encodeToString(result)
    }
    return result
  }

  fun serializeForBackup(state: HamleState): String = sharedPrettyJson.encodeToString(state)

  fun parseBackup(raw: String): Result<HamleState> = runCatching {
    sharedPrettyJson.decodeFromString<HamleState>(raw)
  }

  companion object {
    private val KEY_STATE_JSON = stringPreferencesKey("hamle_state_v1")

    private val sharedJson = Json {
      ignoreUnknownKeys = true
      encodeDefaults = true
      prettyPrint = false
    }

    private val sharedPrettyJson = Json {
      ignoreUnknownKeys = true
      encodeDefaults = true
      prettyPrint = true
    }
  }
}
