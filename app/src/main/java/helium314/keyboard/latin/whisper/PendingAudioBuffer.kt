// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

class PendingAudioBuffer(initialCapacity: Int) {
    private var samples = FloatArray(initialCapacity)
    var size: Int = 0
        private set

    fun append(newSamples: FloatArray) {
        if (size + newSamples.size > samples.size) {
            samples = samples.copyOf(maxOf(samples.size * 2, size + newSamples.size))
        }
        System.arraycopy(newSamples, 0, samples, size, newSamples.size)
        size += newSamples.size
    }

    fun consume(count: Int) {
        val removed = minOf(count, size)
        val remaining = size - removed
        if (remaining > 0) System.arraycopy(samples, removed, samples, 0, remaining)
        size = remaining
    }

    fun snapshot(): FloatArray = samples.copyOf(size)

    fun clear() {
        size = 0
    }
}
