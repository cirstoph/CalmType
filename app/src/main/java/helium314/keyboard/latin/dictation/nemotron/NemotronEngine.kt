// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.dictation.nemotron

import android.util.Log
import com.k2fsa.sherpa.onnx.EndpointConfig
import com.k2fsa.sherpa.onnx.EndpointRule
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineStream
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import helium314.keyboard.latin.dictation.DictationEngine
import helium314.keyboard.latin.dictation.DictationLogTags
import helium314.keyboard.latin.dictation.DictationStream
import helium314.keyboard.latin.dictation.DictationStreamUpdate
import java.io.File

private const val TAG = DictationLogTags.ENGINE
private const val SAMPLE_RATE = 16000
private const val NUM_THREADS = 2

internal fun configureNemotron(language: String, setOption: (String, String) -> Unit) {
    setOption("language", language)
    setOption("keep_leading_punct", "1")
}

class NemotronEngine(modelDir: File) : DictationEngine {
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
    override fun createStream(language: String): DictationStream {
        val stream = recognizer.createStream()
        try {
            configureNemotron(language, stream::setOption)
            return NemotronStream(stream)
        } catch (e: Exception) {
            runCatching { stream.release() }
            throw e
        }
    }

    @Synchronized
    override fun acceptWaveform(stream: DictationStream, samples: FloatArray): DictationStreamUpdate {
        val current = nemotronStream(stream).delegate
        current.acceptWaveform(samples, sampleRate = SAMPLE_RATE)
        decodeReady(current)
        return DictationStreamUpdate(
            text = recognizer.getResult(current).text,
            isEndpoint = recognizer.isEndpoint(current),
        )
    }

    @Synchronized
    override fun finish(stream: DictationStream): String {
        val current = nemotronStream(stream).delegate
        current.inputFinished()
        decodeReady(current)
        return recognizer.getResult(current).text
    }

    @Synchronized
    override fun reset(stream: DictationStream) {
        recognizer.reset(nemotronStream(stream).delegate)
    }

    @Synchronized
    override fun releaseStream(stream: DictationStream) {
        nemotronStream(stream).release()
    }

    private fun decodeReady(stream: OnlineStream) {
        while (recognizer.isReady(stream)) recognizer.decode(stream)
    }

    @Synchronized
    fun release() {
        recognizer.release()
    }

    private fun nemotronStream(stream: DictationStream): NemotronStream =
        stream as? NemotronStream ?: throw IllegalArgumentException("Stream does not belong to this engine")

    private class NemotronStream(val delegate: OnlineStream) : DictationStream {
        override fun release() = delegate.release()
    }

    private class ModelFiles(private val dir: File) {
        val encoder = File(dir, "encoder.int8.onnx")
        val decoder = File(dir, "decoder.int8.onnx")
        val joiner = File(dir, "joiner.int8.onnx")
        val tokens = File(dir, "tokens.txt")

        fun requireAll() = NemotronModel.requireComplete(dir)
    }
}
