package com.example.util

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class VoiceAudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    fun startRecording(): Result<Unit> = runCatching {
        stopAndReleaseInternal()
        val voiceDir = File(context.cacheDir, "voice").apply { mkdirs() }
        val file = File(voiceDir, "voice_${System.currentTimeMillis()}.m4a")
        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context.applicationContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mediaRecorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(16_000)
            setAudioEncodingBitRate(32_000)
            setAudioChannels(1)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mediaRecorder
        outputFile = file
    }.onFailure {
        stopAndReleaseInternal()
        outputFile?.delete()
        outputFile = null
    }

    fun stopAndReadBytes(): Result<ByteArray> = runCatching {
        val currentRecorder = recorder ?: throw IllegalStateException("Kayıt aktif değil.")
        val file = outputFile ?: throw IllegalStateException("Ses dosyası bulunamadı.")
        try {
            currentRecorder.stop()
        } finally {
            runCatching { currentRecorder.release() }
            recorder = null
        }
        val bytes = file.readBytes()
        file.delete()
        outputFile = null
        require(bytes.isNotEmpty()) { "Ses kaydı boş görünüyor." }
        bytes
    }.onFailure {
        stopAndReleaseInternal()
        outputFile?.delete()
        outputFile = null
    }

    fun cancelRecording() {
        stopAndReleaseInternal()
        outputFile?.delete()
        outputFile = null
    }

    private fun stopAndReleaseInternal() {
        recorder?.let { rec ->
            runCatching { rec.stop() }
            runCatching { rec.release() }
        }
        recorder = null
    }
}
