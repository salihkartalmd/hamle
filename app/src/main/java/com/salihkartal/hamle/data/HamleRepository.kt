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

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = false
  }

  private val prettyJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
  }

  val stateFlow: Flow<HamleState> = context.hamleDataStore.data.map { prefs ->
    val raw = prefs[KEY_STATE_JSON] ?: return@map HamleState()
    runCatching { json.decodeFromString<HamleState>(raw) }
      .getOrElse { HamleState() }
  }

  suspend fun getCurrentState(): HamleState = stateFlow.first()

  suspend fun saveState(state: HamleState) {
    val encoded = json.encodeToString(state)
    context.hamleDataStore.edit { prefs ->
      prefs[KEY_STATE_JSON] = encoded
    }
  }

  suspend fun updateState(transform: (HamleState) -> HamleState): HamleState {
    var result = HamleState()
    context.hamleDataStore.edit { prefs ->
      val current = prefs[KEY_STATE_JSON]
        ?.let { runCatching { json.decodeFromString<HamleState>(it) }.getOrNull() }
        ?: HamleState()
      result = transform(current)
      prefs[KEY_STATE_JSON] = json.encodeToString(result)
    }
    return result
  }

  fun serializeForBackup(state: HamleState): String = prettyJson.encodeToString(state)

  fun parseBackup(raw: String): Result<HamleState> = runCatching {
    prettyJson.decodeFromString<HamleState>(raw)
  }

  companion object {
    private val KEY_STATE_JSON = stringPreferencesKey("hamle_state_v1")
  }
}
