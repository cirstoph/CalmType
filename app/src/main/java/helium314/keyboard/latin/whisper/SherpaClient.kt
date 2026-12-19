package helium314.keyboard.latin.whisper

import android.util.Log
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import android.content.res.AssetManager
import java.io.File

private const val TAG = "SherpaClient"
private const val SAMPLE_RATE = 16000
private const val NUM_THREADS = 2

/**
 * Wrapper sherpa-onnx pour le moteur Parakeet Ultra (Parakeet TDT 0.6B v3 post-entraîné par
 * Moondream, CC-BY-4.0, 25 langues). Même architecture et même format que v3.
 *
 * Le modele Parakeet est compose de 4 fichiers (encoder/decoder/joiner/tokens)
 * places dans [modelDir]. Format audio attendu : FloatArray PCM mono [-1.0, 1.0]
 * a 16 kHz, ce que produit deja AudioRecorder.stop().
 */
class SherpaClient(modelDir: File) {

    private val recognizer: OfflineRecognizer

    init {
        val files = ModelFiles(modelDir)
        files.requireAll()

        val config = OfflineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
            modelConfig = OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = files.encoder.absolutePath,
                    decoder = files.decoder.absolutePath,
                    joiner = files.joiner.absolutePath,
                ),
                tokens = files.tokens.absolutePath,
                modelType = "nemo_transducer",
                numThreads = NUM_THREADS,
                debug = false,
                provider = "cpu",
            ),
            decodingMethod = "greedy_search",
        )
        recognizer = OfflineRecognizer(assetManager = null, config = config)
        Log.d(TAG, "Parakeet loaded from ${modelDir.absolutePath}")
    }

    @Synchronized
    fun transcribe(samples: FloatArray): String {
        if (samples.isEmpty()) return ""
        val stream = recognizer.createStream()
        return try {
            stream.acceptWaveform(samples, sampleRate = SAMPLE_RATE)
            recognizer.decode(stream)
            recognizer.getResult(stream).text
        } finally {
            stream.release()
        }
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

        fun requireAll() = ParakeetModel.requireComplete(dir)
    }

    companion object {
        const val MODEL_DIR_NAME = ParakeetModel.DIR_NAME
        val MODEL_FILE_SIZES = ParakeetModel.FILE_SIZES
        val LEGACY_MODEL_DIR_NAMES = ParakeetModel.LEGACY_DIR_NAMES
        private const val VAD_ASSET = "silero_vad.onnx"

        /** Silero VAD bundled in assets (MIT). Null when it cannot load: live text then degrades gracefully. */
        fun createVad(assets: AssetManager): Vad? = try {
            Vad(
                assetManager = assets,
                config = VadModelConfig(
                    sileroVadModelConfig = SileroVadModelConfig(
                        model = VAD_ASSET,
                        threshold = 0.5f,
                        minSilenceDuration = 0.5f,
                        minSpeechDuration = 0.25f,
                        windowSize = 512,
                        maxSpeechDuration = 15f,
                    ),
                    sampleRate = SAMPLE_RATE,
                    numThreads = 1,
                    provider = "cpu",
                    debug = false,
                ),
            )
        } catch (e: Exception) {
            Log.e(TAG, "Silero VAD failed to load, live text disabled", e)
            null
        }

        fun isModelInstalled(parentDir: File): Boolean = ParakeetModel.isInstalled(parentDir)
    }
}
