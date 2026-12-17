package dev.stackfall.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/**
 * The single Preferences DataStore of the app, always used through the application context.
 * See APP.md section 10.
 */
val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "stackfall")
