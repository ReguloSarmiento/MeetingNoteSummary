package com.example.meetingnotesummary.data.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WavConverterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun testConvertPcmToWavHeaderAndSize() {
        val pcmFile = tempFolder.newFile("test.pcm")
        val pcmData = ByteArray(160) { it.toByte() }
        pcmFile.writeBytes(pcmData)

        val wavFile = tempFolder.newFile("test.wav")
        WavConverter.convertPcmToWav(pcmFile, wavFile, sampleRate = 16000, channels = 1, bitsPerSample = 16)

        assertTrue(wavFile.exists())
        assertEquals(pcmData.size + 44, wavFile.length().toInt())

        val wavBytes = wavFile.readBytes()
        assertEquals('R'.code.toByte(), wavBytes[0])
        assertEquals('I'.code.toByte(), wavBytes[1])
        assertEquals('F'.code.toByte(), wavBytes[2])
        assertEquals('F'.code.toByte(), wavBytes[3])

        assertEquals('W'.code.toByte(), wavBytes[8])
        assertEquals('A'.code.toByte(), wavBytes[9])
        assertEquals('V'.code.toByte(), wavBytes[10])
        assertEquals('E'.code.toByte(), wavBytes[11])

        assertEquals('f'.code.toByte(), wavBytes[12])
        assertEquals('m'.code.toByte(), wavBytes[13])
        assertEquals('t'.code.toByte(), wavBytes[14])
        assertEquals(' '.code.toByte(), wavBytes[15])

        assertEquals('d'.code.toByte(), wavBytes[36])
        assertEquals('a'.code.toByte(), wavBytes[37])
        assertEquals('t'.code.toByte(), wavBytes[38])
        assertEquals('a'.code.toByte(), wavBytes[39])

        val dataSize = ByteBuffer.wrap(wavBytes, 40, 4).order(ByteOrder.LITTLE_ENDIAN).int
        assertEquals(pcmData.size, dataSize)
    }

    @Test(expected = IllegalArgumentException::class)
    fun testConvertNonExistentPcmFileThrowsException() {
        val nonExistentPcm = File(tempFolder.root, "nonexistent.pcm")
        val wavFile = File(tempFolder.root, "out.wav")
        WavConverter.convertPcmToWav(nonExistentPcm, wavFile)
    }

    @Test(expected = IllegalArgumentException::class)
    fun testInvalidSampleRateThrowsException() {
        val pcmFile = tempFolder.newFile("test.pcm")
        val wavFile = File(tempFolder.root, "out.wav")
        WavConverter.convertPcmToWav(pcmFile, wavFile, sampleRate = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun testInvalidChannelsThrowsException() {
        val pcmFile = tempFolder.newFile("test.pcm")
        val wavFile = File(tempFolder.root, "out.wav")
        WavConverter.convertPcmToWav(pcmFile, wavFile, channels = -1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun testInvalidBitsPerSampleThrowsException() {
        val pcmFile = tempFolder.newFile("test.pcm")
        val wavFile = File(tempFolder.root, "out.wav")
        WavConverter.convertPcmToWav(pcmFile, wavFile, bitsPerSample = 12)
    }
}
