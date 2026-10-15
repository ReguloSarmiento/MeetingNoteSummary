package com.example.meetingnotesummary.data.audio

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Utility object for converting raw PCM microphone recording streams into playable WAV files.
 */
object WavConverter {

    private const val WAV_HEADER_SIZE_BYTES = 44
    private const val PCM_FORMAT_CHUNK_SIZE = 16
    private const val AUDIO_FORMAT_PCM: Short = 1
    private const val BITS_PER_BYTE = 8
    private const val RIFF_CHUNK_SIZE_OFFSET = 36

    /**
     * Converts a raw PCM audio file into a standard WAV file with a 44-byte header.
     *
     * @throws IllegalArgumentException If [pcmFile] does not exist or if audio parameters are invalid.
     */
    fun convertPcmToWav(
        pcmFile: File,
        wavFile: File,
        sampleRate: Int = 16000,
        channels: Int = 1,
        bitsPerSample: Int = 16
    ) {
        require(pcmFile.exists()) { "Source PCM file does not exist: ${pcmFile.absolutePath}" }
        require(sampleRate > 0) { "Sample rate must be positive: $sampleRate" }
        require(channels > 0) { "Channel count must be positive: $channels" }
        require(bitsPerSample > 0 && bitsPerSample % BITS_PER_BYTE == 0) { 
            "Bits per sample must be a multiple of 8: $bitsPerSample" 
        }

        val pcmSize = pcmFile.length()
        val totalDataLen = pcmSize + RIFF_CHUNK_SIZE_OFFSET
        val byteRate = sampleRate * channels * (bitsPerSample / BITS_PER_BYTE)
        val blockAlign = (channels * bitsPerSample / BITS_PER_BYTE).toShort()

        val header = ByteBuffer.allocate(WAV_HEADER_SIZE_BYTES)
            .order(ByteOrder.LITTLE_ENDIAN)
            .apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(totalDataLen.toInt())
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(PCM_FORMAT_CHUNK_SIZE)
                putShort(AUDIO_FORMAT_PCM)
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign)
                putShort(bitsPerSample.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(pcmSize.toInt())
            }
            .array()

        FileOutputStream(wavFile).buffered().use { out ->
            out.write(header)
            FileInputStream(pcmFile).buffered().use { input ->
                input.copyTo(out)
            }
        }
    }
}
