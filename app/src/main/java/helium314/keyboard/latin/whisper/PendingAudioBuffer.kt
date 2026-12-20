// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

class PendingAudioBuffer(initialCapacity: Int) {
    private var samples = FloatArray(initialCapacity)
    var size: Int = 0
        private set
    var absoluteStart = 0L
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
        absoluteStart += removed
    }

    fun consumeSegment(segmentStart: Long, segmentLength: Int) {
        val count = (segmentStart + segmentLength - absoluteStart).coerceIn(0L, size.toLong()).toInt()
        consume(count)
    }

    fun snapshot(): FloatArray = samples.copyOf(size)

    fun clear() {
        size = 0
        absoluteStart = 0L
    }
}
