package com.lobsterai.zhongruan_tuner.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lobsterai.zhongruan_tuner.audio.AudioRecorder
import com.lobsterai.zhongruan_tuner.audio.PitchDetector
import com.lobsterai.zhongruan_tuner.model.RuanString
import com.lobsterai.zhongruan_tuner.model.TunerState
import com.lobsterai.zhongruan_tuner.model.TunerStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TunerViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "TunerViewModel"
        private val NO_SIGNAL_TIMEOUT_NANOS = 900_000_000L
    }

    private val audioRecorder = AudioRecorder(application)
    private val pitchDetector = PitchDetector()

    private val _state = MutableStateFlow(TunerState())
    val state: StateFlow<TunerState> = _state.asStateFlow()

    private var listeningJob: Job? = null
    private var listeningGeneration = 0
    private var lastPitchAtNanos = 0L

    init {
        Log.d(TAG, "ViewModel initialized")
    }

    fun startListening() {
        if (listeningJob?.isActive == true) {
            Log.d(TAG, "Already listening")
            return
        }

        if (!audioRecorder.hasPermission()) {
            Log.w(TAG, "No permission")
            _state.update {
                it.copy(
                    detectedFrequency = null,
                    detectedPitch = null,
                    deviation = 0f,
                    status = TunerStatus.WAITING,
                    isListening = false,
                    error = "需要麦克风权限"
                )
            }
            return
        }

        val generation = ++listeningGeneration
        lastPitchAtNanos = 0L
        _state.update {
            it.copy(
                detectedFrequency = null,
                detectedPitch = null,
                deviation = 0f,
                status = TunerStatus.WAITING,
                isListening = true,
                error = null
            )
        }
        Log.d(TAG, "Starting listening")

        listeningJob = viewModelScope.launch {
            try {
                audioRecorder.getAudioFlow()
                    .conflate()
                    .map { audioData -> pitchDetector.detectFrequency(audioData) }
                    .flowOn(Dispatchers.Default)
                    .collect { frequency ->
                        if (frequency != null && frequency.isFinite() && frequency > 0f) {
                            lastPitchAtNanos = System.nanoTime()
                            updateState(frequency)
                        } else {
                            clearReadingIfStale()
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio flow error: ${e.message}", e)
                _state.update {
                    it.copy(
                        isListening = false,
                        status = TunerStatus.WAITING,
                        error = "音频采集失败，请点击重试"
                    )
                }
            } finally {
                if (generation == listeningGeneration) {
                    listeningJob = null
                    _state.update { it.copy(isListening = false) }
                }
            }
        }
    }

    fun stopListening() {
        Log.d(TAG, "Stopping listening")
        listeningGeneration += 1
        listeningJob?.cancel()
        listeningJob = null
        audioRecorder.stop()
        lastPitchAtNanos = 0L
        _state.update {
            it.copy(
                detectedFrequency = null,
                detectedPitch = null,
                deviation = 0f,
                status = TunerStatus.WAITING,
                isListening = false
            )
        }
    }

    private fun updateState(frequency: Float) {
        try {
            val pitchName = pitchDetector.frequencyToPitchName(frequency)
            _state.update { current ->
                val cents = current.calculateCents(frequency, current.selectedString.frequency)
                current.copy(
                    detectedFrequency = frequency,
                    detectedPitch = pitchName,
                    deviation = cents,
                    status = current.getStatusFromCents(cents),
                    error = null
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Update state error: ${e.message}")
        }
    }

    private fun clearReadingIfStale() {
        val lastPitchAt = lastPitchAtNanos
        if (lastPitchAt == 0L) return

        if (System.nanoTime() - lastPitchAt >= NO_SIGNAL_TIMEOUT_NANOS) {
            lastPitchAtNanos = 0L
            _state.update {
                it.copy(
                    detectedFrequency = null,
                    detectedPitch = null,
                    deviation = 0f,
                    status = TunerStatus.WAITING
                )
            }
        }
    }

    fun selectString(string: RuanString) {
        Log.d(TAG, "Select string: ${string.id}")
        lastPitchAtNanos = 0L
        _state.update {
            it.copy(
                selectedString = string,
                detectedFrequency = null,
                detectedPitch = null,
                deviation = 0f,
                status = TunerStatus.WAITING,
                error = null
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
        stopListening()
        startListening()
    }

    override fun onCleared() {
        super.onCleared()
        Log.d(TAG, "ViewModel cleared")
        stopListening()
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
            return TunerViewModel(application) as T
        }
    }
}
