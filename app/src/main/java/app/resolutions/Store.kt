package app.resolutions

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.util.AtomicFile
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.time.LocalDate

private val json = Json { ignoreUnknownKeys = true }

/** Toutes les résolutions tiennent dans un petit fichier JSON, remplacé d'un bloc à chaque changement. */
class Store private constructor(private val context: Context) {
    private val path = File(context.filesDir, "resolutions.json")
    private val file = AtomicFile(path)
    private val writer = CoroutineScope(Dispatchers.IO.limitedParallelism(1))

    /** Partagé entre l'écran et les notifications ; à ne modifier que depuis le fil principal. */
    var all by mutableStateOf(load())
        private set

    /** Remplace tout, et reprogramme les rappels. La tâche renvoyée finit quand c'est écrit. */
    fun change(next: List<Resolution>): Job {
        all = next
        Reminders.refresh(context)
        return save(next)
    }

    companion object {
        @SuppressLint("StaticFieldLeak") // Contexte de l'application, qui vit aussi longtemps qu'elle.
        private var instance: Store? = null
        fun of(context: Context): Store =
            instance ?: Store(context.applicationContext).also { instance = it }
    }

    private fun load(): List<Resolution> = try {
        json.decodeFromString(file.readFully().decodeToString())
    } catch (_: java.io.FileNotFoundException) {
        emptyList()
    } catch (e: IllegalArgumentException) {
        // Fichier illisible : on le met de côté au lieu de l'écraser à la prochaine écriture.
        Log.e("Store", "Fichier de résolutions illisible", e)
        path.renameTo(File(path.path + ".illisible-" + System.currentTimeMillis()))
        emptyList()
    }

    private fun save(all: List<Resolution>): Job =
        writer.launch {
            val out = try { file.startWrite() } catch (e: IOException) {
                Log.e("Store", "Sauvegarde impossible", e); return@launch
            }
            try {
                out.write(json.encodeToString(all).encodeToByteArray())
                file.finishWrite(out)
            } catch (e: IOException) {
                file.failWrite(out)
                Log.e("Store", "Sauvegarde impossible", e)
            }
        }
}

enum class Tab { DAY, YEAR, SETTINGS }

class AppModel(app: Application) : AndroidViewModel(app) {
    private val settings = app.getSharedPreferences("parametres", Application.MODE_PRIVATE)

    var style by mutableStateOf(Style.entries.find { it.name == settings.getString("style", null) } ?: Style.ELEGANT)
        private set
    var light by mutableStateOf(Light.entries.find { it.name == settings.getString("light", null) } ?: Light.AUTO)
        private set

    fun choose(value: Style) { style = value; settings.edit { putString("style", value.name) } }
    fun choose(value: Light) { light = value; settings.edit { putString("light", value.name) } }

    private val store = Store.of(app)
    val all get() = store.all

    /** Heure du rappel quotidien, en minutes depuis minuit, ou null s'il est coupé. */
    var evening by mutableStateOf(Reminders.evening(app))
        private set

    fun remindEvening(value: Int?) {
        evening = value
        Reminders.setEvening(getApplication(), value)
    }

    init { Reminders.refresh(app) }

    var today: LocalDate by mutableStateOf(LocalDate.now())
        private set

    var tab by mutableStateOf(Tab.DAY)
    var year by mutableStateOf(today.year)
        private set
    var day: LocalDate by mutableStateOf(today)

    /** Résolution ouverte dans le formulaire, ou null sur l'accueil. */
    var draft by mutableStateOf<Resolution?>(null)
    private var opened: Resolution? = null

    /** Résolutions secondaires dépliées sur l'accueil. */
    var unfolded by mutableStateOf(emptySet<String>())
        private set

    /** De l'année la plus ancienne enregistrée (ou l'an dernier) jusqu'à l'an prochain. */
    val years get() = minOf(today.year - 1, all.minOfOrNull { it.year } ?: today.year)..
        maxOf(today.year + 1, all.maxOfOrNull { it.year } ?: today.year)

    fun openYear(value: Int) { if (value in years) year = value }
    val draftChanged get() = draft != opened

    fun isNew(resolution: Resolution) = all.none { it.id == resolution.id }
    fun toggleFold(id: String) { unfolded = if (id in unfolded) unfolded - id else unfolded + id }

    fun refreshDate() {
        val now = LocalDate.now()
        if (now.year != today.year && year == today.year) year = now.year
        if (day == today) day = now
        today = now
    }

    private fun change(next: List<Resolution>) { store.change(next) }

    fun create(main: Boolean, year: Int = this.year) {
        val start = if (year < today.year) LocalDate.of(year, 1, 1) else today
        edit(Resolution(year = year, main = main, since = start.toEpochDay()))
    }
    fun edit(resolution: Resolution) { opened = resolution; draft = resolution }
    fun saveDraft(clean: Resolution) { change(put(all, clean)); draft = null }
    fun deleteDraft() { change(all.filter { it.id != draft?.id }); draft = null }

    fun update(resolution: Resolution) = change(put(all, resolution))
    fun update(resolution: Resolution, sub: Sub) =
        update(resolution.copy(subs = resolution.subs.map { if (it.id == sub.id) sub else it }))
}
