// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.util.Log
import com.k2fsa.sherpa.onnx.EndpointConfig
import com.k2fsa.sherpa.onnx.EndpointRule
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineStream
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.io.File

private const val TAG = "NemotronClient"
private const val SAMPLE_RATE = 16000
private const val NUM_THREADS = 2

data class NemotronStreamUpdate(val text: String, val isEndpoint: Boolean)

class NemotronClient(modelDir: File) {
    private val recognizer: OnlineRecognizer

    init {
        val files = ModelFiles(modelDir)
        files.requireAll()
        val config = OnlineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
            modelConfig = OnlineModelConfig(
                transducer = OnlineTransducerModelConfig(
                    encoder = files.encoder.absolutePath,
                    decoder = files.decoder.absolutePath,
                    joiner = files.joiner.absolutePath,
                ),
                tokens = files.tokens.absolutePath,
                numThreads = NUM_THREADS,
                debug = false,
                provider = "cpu",
            ),
            endpointConfig = EndpointConfig(
                rule1 = EndpointRule(false, 2.4f, 0.0f),
                rule2 = EndpointRule(true, 0.8f, 0.0f),
                rule3 = EndpointRule(false, 0.0f, 20.0f),
            ),
            enableEndpoint = true,
            decodingMethod = "greedy_search",
        )
        recognizer = OnlineRecognizer(assetManager = null, config = config)
        Log.d(TAG, "Nemotron loaded from ${modelDir.absolutePath}")
    }

    @Synchronized
    fun createStream(language: String): OnlineStream {
        val stream = recognizer.createStream()
        try {
            stream.setOption("language", language)
            return stream
        } catch (e: Exception) {
            runCatching { stream.release() }
            throw e
        }
    }

    @Synchronized
    fun acceptWaveform(stream: OnlineStream, samples: FloatArray): NemotronStreamUpdate {
        stream.acceptWaveform(samples, sampleRate = SAMPLE_RATE)
        decodeReady(stream)
        return NemotronStreamUpdate(
            text = recognizer.getResult(stream).text,
            isEndpoint = recognizer.isEndpoint(stream),
        )
    }

    @Synchronized
    fun finish(stream: OnlineStream): String {
        stream.inputFinished()
        decodeReady(stream)
        return recognizer.getResult(stream).text
    }

    @Synchronized
    fun reset(stream: OnlineStream) = recognizer.reset(stream)

    @Synchronized
    fun releaseStream(stream: OnlineStream) = stream.release()

    private fun decodeReady(stream: OnlineStream) {
        while (recognizer.isReady(stream)) recognizer.decode(stream)
    }

    @Synchronized
    fun release() {
        recognizer.release()
    }

    private class ModelFiles(private val dir: File) {
        val encoder = File(dir, "encoder.int8.onnx")
        val decoder = File(dir, "decoder.int8.onnx")
        val joiner = File(dir, "joiner.int8.onnx")
        val tokens = File(dir, "tokens.txt")

        fun requireAll() = NemotronModel.requireComplete(dir)
    }

    companion object {
        const val MODEL_DIR_NAME = NemotronModel.DIR_NAME
        val MODEL_FILE_SIZES = NemotronModel.FILE_SIZES
        val LEGACY_MODEL_DIR_NAMES = NemotronModel.LEGACY_DIR_NAMES

        fun isModelInstalled(parentDir: File): Boolean = NemotronModel.isInstalled(parentDir)
    }
}
