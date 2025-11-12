package soundbrush

import java.awt.image.Raster
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin

/**
 * Simple sine wave oscillator for generating audio samples.
 * @param frequency The frequency of the sine wave in Hz
 * @param sampleRate The audio sample rate in Hz
 */
private class SineOscillator(frequency: Double, sampleRate: Int) {
    private val phaseIncrement = frequency * PI * 2 / sampleRate

    fun sample(time: Int): Double = sin(time * phaseIncrement)
}

/**
 * Converts an image raster to an audio buffer using additive synthesis.
 *
 * Each row of the image corresponds to a frequency band (using logarithmic spacing).
 * The brightness of each pixel controls the amplitude of that frequency at that time.
 *
 * @param durationSeconds The duration of the output audio in seconds
 * @param minFreq The minimum frequency in Hz (bottom of image)
 * @param maxFreq The maximum frequency in Hz (top of image)
 * @return An AudioBuffer containing the synthesized audio
 */
fun Raster.toSound(durationSeconds: Double = 3.0, minFreq: Int = 0, maxFreq: Int = 20000): AudioBuffer {
    val sampleRate = 44100
    val buffer = AudioBuffer(durationSeconds, sampleRate)

    // Map each column of the image to a time position in the audio
    val samplesPerPixel = buffer.size / width
    val pixelRgb = IntArray(3)

    // Create oscillators for each row using logarithmic frequency spacing
    // This distributes frequencies more naturally across the audible spectrum
    val frequencyRange = (maxFreq - minFreq).toDouble()
    val logFreqStep = log10(frequencyRange) / height

    val oscillators = Array(height) { y ->
        // Invert Y so top of image = high frequency, bottom = low frequency
        val invertedY = height - y + 1
        val frequency = minFreq + 10.0.pow(logFreqStep * invertedY)

        SineOscillator(frequency, sampleRate)
    }

    // Generate each audio sample by summing contributions from all frequencies
    for (sampleIndex in buffer.indices) {
        // Map current sample time to image column
        val imageX = (sampleIndex / samplesPerPixel).coerceAtMost(width - 1)

        var outputSample = 0.0

        // Sum contributions from each frequency band (image row)
        for (imageY in 0 until height) {
            getPixel(imageX, imageY, pixelRgb)

            // Calculate brightness of this pixel (0-765 range for RGB)
            val brightness = pixelRgb[0] + pixelRgb[1] + pixelRgb[2]

            // Convert brightness to gain (0-1 range), using power curve for perceptual scaling
            val normalizedBrightness = brightness / 765.0
            val gain = (normalizedBrightness * 100).pow(2.0)

            // Add this frequency's contribution to the output sample
            outputSample += gain * oscillators[imageY].sample(sampleIndex)
        }

        buffer[sampleIndex] = outputSample
    }

    // Normalize the buffer to prevent clipping
    buffer.normalize()
    return buffer
}
