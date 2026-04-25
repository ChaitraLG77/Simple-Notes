package com.simplemobiletools.notes.pro.helpers

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import android.os.Handler
import android.os.Looper


class VoskSpeechService(
    private val context: Context,
    private val languageModelPath: String,
    private val onResult: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var audioRecord: AudioRecord? = null
    private var isRecording = false
    private val sampleRate = 16000

    fun initModel(onReady: () -> Unit = {}) {
        Thread {
            try {
                val modelDir = File(context.filesDir, languageModelPath)

                if (!modelDir.exists()) {
                    copyAssets(
                        "models/$languageModelPath",
                        modelDir        // ✅ FIXED
                    )
                }

                if (modelDir.exists()) {
                    model = Model(modelDir.absolutePath)
                    recognizer = Recognizer(model, sampleRate.toFloat())

                    Log.d("VoskService", "Model loaded successfully")

                    Handler(Looper.getMainLooper()).post {
                        onReady()
                    }
                } else {
                    onError("Model files not found")
                }

            } catch (e: Exception) {
                Log.e("VoskService", "Model init failed", e)
                onError("Model init failed: ${e.message}")
            }
        }.start()
    }



    @Throws(IOException::class)
    private fun copyAssets(assetPath: String, targetDir: File) {
        val assetManager = context.assets
        val assets = assetManager.list(assetPath)

        if (assets.isNullOrEmpty()) {
            // It's a file or an empty directory.
            try {
                // Use a clear name like 'inputStream' to avoid conflict with Kotlin's 'in' keyword
                assetManager.open(assetPath).use { inputStream ->
                    targetDir.parentFile?.mkdirs()
                    FileOutputStream(targetDir).use { out ->
                        inputStream.copyTo(out)
                    }
                }
            } catch (ignored: IOException) {
                // If opening failed, it's likely a directory (though list() returned empty/null)
                targetDir.mkdirs()
            }
        } else {
            // It's a non-empty directory.
            targetDir.mkdirs()
            for (asset in assets) {
                copyAssets("$assetPath/$asset", File(targetDir, asset))
            }
        }
    }

    fun startListening() {
        if (recognizer == null) {
            onError("Model not loaded yet. Wait and try again.")
            return
        }

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onError("RECORD_AUDIO permission not granted")
            return
        }

        isRecording = true
        Thread {
            try {
                val bufferSize = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )

                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )

                audioRecord?.startRecording()
                Log.d("VoskService", "Recording started")

                val buffer = ShortArray(bufferSize)

                while (isRecording) {
                    val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                    if (read > 0) {
                        val byteBuffer = ByteArray(read * 2)
                        for (i in 0 until read) {
                            byteBuffer[i * 2] = (buffer[i].toInt() and 0xFF).toByte()
                            byteBuffer[i * 2 + 1] = ((buffer[i].toInt() shr 8) and 0xFF).toByte()
                        }

                        if (recognizer?.acceptWaveForm(byteBuffer, byteBuffer.size) == true) {
                            val result = recognizer?.result
                            result?.let {
                                val text = extractText(it)
                                if (text.isNotEmpty()) {
                                    Log.d("VoskService", "Result: $text")
                                    onResult(text)
                                }
                            }
                        }
                    }
                }

                // Get final result
                val finalResult = recognizer?.finalResult
                finalResult?.let {
                    val text = extractText(it)
                    if (text.isNotEmpty()) {
                        Log.d("VoskService", "Final result: $text")
                        onResult(text)
                    }
                }

            } catch (e: Exception) {
                Log.e("VoskService", "Recording failed", e)
                onError("Failed: ${e.message}")
            }
        }.start()
    }

    fun stopListening() {
        isRecording = false
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
        Log.d("VoskService", "Recording stopped")
    }

    fun release() {
        stopListening()
        recognizer?.close()
        model?.close()
    }

    private fun extractText(json: String): String {
        return try {
            val regex = """"text"\s*:\s*"([^"]*)"""".toRegex()
            regex.find(json)?.groupValues?.get(1) ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    companion object {
        const val MODEL_ENGLISH = "english"
        const val MODEL_HINDI = "hindi"
        const val MODEL_GUJARATI = "gujarati"
        const val MODEL_TELUGU = "telugu"
    }
}
