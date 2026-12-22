package com.lobsterai.zhongruan_tuner.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive

class AudioRecorder(private val context: Context) {

    companion object {
        private const val TAG = "AudioRecorder"
        private const val SAMPLE_RATE = 44100
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    }

    private val stateLock = Any()
    private var nextSessionId = 0L
    private var activeSessionId: Long? = null
    private var audioRecord: AudioRecord? = null

    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun getAudioFlow(): Flow<ShortArray> = flow {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            throw SecurityException("Microphone permission is required")
        }

        val minBufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        if (minBufferSize <= 0) {
            throw IllegalStateException("Invalid AudioRecord buffer size: $minBufferSize")
        }

        val sessionId = synchronized(stateLock) {
            nextSessionId += 1
            activeSessionId = nextSessionId
            nextSessionId
        }

        val bufferSizeInBytes = minBufferSize * 2
        val audioData = ShortArray(bufferSizeInBytes / 2)

        var record: AudioRecord? = null
        try {
            val newRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSizeInBytes
            )
            record = newRecord

            if (newRecord.state != AudioRecord.STATE_INITIALIZED) {
                throw IllegalStateException("AudioRecord not initialized: ${newRecord.state}")
            }

            synchronized(stateLock) {
                if (activeSessionId != sessionId) return@flow
                audioRecord = newRecord
                newRecord.startRecording()
            }
            if (newRecord.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                throw IllegalStateException("AudioRecord failed to start")
            }
            Log.d(TAG, "Recording started")

            while (
                currentCoroutineContext().isActive &&
                synchronized(stateLock) { activeSessionId == sessionId }
            ) {
                val readSize = newRecord.read(audioData, 0, audioData.size)
                if (readSize > 0) {
                    emit(audioData.copyOfRange(0, readSize))
                } else if (readSize < 0) {
                    if (!currentCoroutineContext().isActive) break
                    throw IllegalStateException("AudioRecord read failed: $readSize")
                }
            }
        } finally {
            synchronized(stateLock) {
                if (activeSessionId == sessionId) {
                    activeSessionId = null
                }
                if (audioRecord === record) {
                    audioRecord = null
                }
            }
            releaseRecord(record)
            Log.d(TAG, "Recording stopped")
        }
    }.flowOn(Dispatchers.IO)

    fun stop() {
        Log.d(TAG, "stop() called")
        val record = synchronized(stateLock) {
            activeSessionId = null
            val current = audioRecord
            audioRecord = null
            current
        }
        if (record != null) {
            try {
                if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    record.stop()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping record: ${e.message}")
            }
        }
    }

    private fun releaseRecord(record: AudioRecord?) {
        if (record == null) return
        try {
            if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                record.stop()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping: ${e.message}")
        }
        try {
            record.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing: ${e.message}")
        }
    }
}
