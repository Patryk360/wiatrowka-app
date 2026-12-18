package pl.patrykp.wiatrowka.data

import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class Store(context: Context) {

    private val file = File(context.filesDir, "wiatrowka-data.json")
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }
    private val state = MutableStateFlow(loadInitial())

    val data: StateFlow<AppData> = state.asStateFlow()

    private fun loadInitial(): AppData {
        return try {
            if (file.exists()) {
                json.decodeFromString<AppData>(file.readText())
            } else {
                AppData()
            }
        } catch (error: Exception) {
            AppData()
        }
    }

    suspend fun update(transform: (AppData) -> AppData) {
        val next = transform(state.value)
        state.value = next
        withContext(Dispatchers.IO) {
            val temporary = File(file.parentFile, "wiatrowka-data.json.tmp")
            temporary.writeText(json.encodeToString(next))
            if (file.exists()) {
                file.delete()
            }
            temporary.renameTo(file)
        }
    }
}
