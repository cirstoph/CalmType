// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log

private const val TAG = DictationLogTags.AUDIO
private const val SAMPLE_RATE = 16000

class AudioRecorder {
    @Volatile private var audioRecord: AudioRecord? = null
    @Volatile private var recordingThread: Thread? = null
    @Volatile private var isRecording = false

    @Volatile var onSamples: ((FloatArray) -> Unit)? = null

    val isActive: Boolean get() = isRecording

    @SuppressLint("MissingPermission")
    @Synchronized
    fun start(): Boolean {
        if (isRecording) return true
        if (recordingThread?.isAlive == true) return false
        forceCleanup()

        val minBufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufferSize <= 0) {
            Log.e(TAG, "AudioRecord invalid buffer size: $minBufferSize")
            return false
        }
        val bufferSize = minBufferSize * 4

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
        } catch (e: Exception) {
            Log.e(TAG, "AudioRecord failed to initialize", e)
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            Log.e(TAG, "AudioRecord failed to initialize")
            recorder.release()
            return false
        }

        try {
            recorder.startRecording()
        } catch (e: Exception) {
            Log.e(TAG, "AudioRecord failed to start", e)
            recorder.release()
            return false
        }
        if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            Log.e(TAG, "AudioRecord did not enter recording state")
            recorder.release()
            return false
        }

        val thread = Thread({ recordLoop(recorder, bufferSize) }, "CalmTypeAudioRecorder")
        audioRecord = recorder
        recordingThread = thread
        isRecording = true
        thread.start()
        return true
    }

    private fun recordLoop(recorder: AudioRecord, bufferSize: Int) {
        val buffer = ShortArray(bufferSize / 2)
        try {
            Log.d(TAG, "Recording started")
            while (isRecording) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    onSamples?.invoke(shortToFloat(buffer, read))
                } else if (read < 0) {
                    Log.w(TAG, "AudioRecord read failed: $read")
                    break
                }
            }
        } catch (e: Exception) {
            if (isRecording) Log.w(TAG, "AudioRecord read failed", e)
        } finally {
            try {
                recorder.release()
            } catch (e: Exception) {
                Log.w(TAG, "Error releasing AudioRecord", e)
            }
            if (audioRecord === recorder) audioRecord = null
            if (recordingThread === Thread.currentThread()) recordingThread = null
            isRecording = false
            Log.d(TAG, "Recording stopped")
        }
    }

    fun stop() {
        isRecording = false
        val recorder = audioRecord ?: return
        try {
            recorder.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping AudioRecord", e)
        }
    }

    fun awaitStopped(): Boolean {
        val thread = recordingThread ?: return true
        if (thread === Thread.currentThread()) return !thread.isAlive
        thread.join(3000)
        if (thread.isAlive) {
            Log.w(TAG, "Recording thread still alive after wait timeout, forcing cleanup")
            forceCleanup()
            thread.interrupt()
            thread.join(500)
        }
        return !thread.isAlive
    }

    @Synchronized
    private fun forceCleanup() {
        val recorder = audioRecord
        audioRecord = null
        if (recorder != null) {
            try {
                recorder.stop()
            } catch (e: Exception) {
                Log.w(TAG, "Error force-stopping AudioRecord", e)
            }
            try {
                recorder.release()
            } catch (e: Exception) {
                Log.w(TAG, "Error force-releasing AudioRecord", e)
            }
        }
        val thread = recordingThread
        if (thread?.isAlive == true && thread !== Thread.currentThread()) {
            thread.interrupt()
        } else if (thread?.isAlive != true) {
            recordingThread = null
        }
    }

    private fun shortToFloat(data: ShortArray, count: Int = data.size): FloatArray =
        FloatArray(count) { i -> (data[i] / 32767.0f).coerceIn(-1f, 1f) }
}
