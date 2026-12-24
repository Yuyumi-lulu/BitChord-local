package com.music.bitchord.playback.smart

import android.content.Context
import android.util.Log
import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileNotFoundException

/**
 * Local-only model locator for Automix and Karaoke ONNX models.
 * Remote downloading has been removed; if models are already present in `filesDir`,
 * they are used directly, otherwise callers fall back cleanly to plain DSP/crossfades.
 */
object AutomixModels {

    class Model(val fileName: String, val bytes: Long, val sha256: String)

    val BEAT = Model(
        BeatTracker.MODEL_ASSET,
        23_138_816,
        "7801f9c1adfd5ff193f37ececa3320bf1fda1ddee2bf7de341cea4c25ffd0acd",
    )
    val VOCALS = Model(
        VocalTracker.MODEL_ASSET,
        9_054_206,
        "a2be987b55a29bc149d3a6ae99b08175d81f85ee292a8ea21f96c3a473bc94cb",
    )
    val STEMS = Model(
        "stems_scnet_q8.onnx",
        26_844_182,
        "2b7ea1b451dc18a4c51d25ffbd4e4b3d4570bd9a1798425ba421f05b29abede5",
    )
    private val AUTOMIX = listOf(BEAT, VOCALS)
    private val KARAOKE = listOf(STEMS)
    private val EVERY = AUTOMIX + KARAOKE

    private fun wanted(): List<Model> =
        if (AppSettings.karaokeFeature.value &&
            com.music.bitchord.playback.karaoke.KaraokeDevice.mayRun
        ) EVERY else AUTOMIX

    val totalBytes: Long get() = wanted().sumOf { it.bytes }
    val missingBytes: Long get() = wanted().filterNot(::isPresent).sumOf { it.bytes }
    val presentBytes: Long get() = EVERY.filter(::isPresent).sumOf { it.bytes }

    sealed interface State {
        data object Ready : State
        data object Missing : State
    }

    private val _state = MutableStateFlow<State>(State.Missing)
    val state: StateFlow<State> = _state.asStateFlow()

    private const val TAG = "AutomixModels"
    private val lock = Any()
    @Volatile private var filesDir: File? = null

    fun install(context: Context) {
        synchronized(lock) {
            if (filesDir != null) return
            filesDir = context.applicationContext.filesDir
        }
        settle()
    }

    fun path(model: Model): String {
        val file = fileFor(model) ?: throw FileNotFoundException("AutomixModels.install was never called")
        if (isPresent(model)) return file.absolutePath
        throw FileNotFoundException("${model.fileName} is not present on disk")
    }

    fun deleteKaraoke() {
        synchronized(lock) {
            deleteFiles(KARAOKE)
            settle()
        }
    }

    fun delete(): Boolean {
        synchronized(lock) {
            deleteFiles(EVERY)
            _state.value = State.Missing
        }
        Log.i(TAG, "Automix and Karaoke models deleted")
        return true
    }

    private fun deleteFiles(models: List<Model>) {
        for (model in models) {
            fileFor(model)?.let { file ->
                file.delete()
                File(file.parentFile, "${model.fileName}.part").delete()
            }
        }
    }

    private fun settle() {
        _state.value = if (wanted().all(::isPresent)) State.Ready else State.Missing
    }

    private fun fileFor(model: Model): File? = filesDir?.let { File(it, model.fileName) }

    private fun isPresent(model: Model): Boolean = fileFor(model)?.length() == model.bytes
}
