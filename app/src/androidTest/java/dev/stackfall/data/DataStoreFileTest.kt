package dev.stackfall.data

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The app's single DataStore is the Preferences file named "stackfall". See APP.md section 10. */
@RunWith(AndroidJUnit4::class)
class DataStoreFileTest {
    @Test
    fun writesToPreferencesFileNamedStackfall() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val file = File(context.filesDir, "datastore/stackfall.preferences_pb")
        file.delete()

        context.dataStore.edit { it[stringPreferencesKey("probe")] = "value" }

        assertTrue("the DataStore file should be datastore/stackfall.preferences_pb", file.exists())
    }
}
