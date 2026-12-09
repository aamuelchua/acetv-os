package com.acetv.os.airplay

/**
 * Pure-Kotlin Apple Lossless (ALAC) frame decoder for AirPlay 1 (RAOP) 16-bit stereo 44.1kHz streams.
 *
 * Supports both uncompressed ALAC frames and Rice/Golomb + FIR predictive stereo frames
 * configured from the RTSP ANNOUNCE `a=fmtp:96 ...` magic cookie parameters.
 */
class AlacDecoder(
    val frameLength: Int = 352,
    val sampleSize: Int = 16,
    val riceHistoryMult: Int = 40,
    val riceInitialHistory: Int = 10,
    val riceKModifier: Int = 14,
    val numChannels: Int = 2
) {
    private val mixBufferU = IntArray(frameLength.coerceAtLeast(4096))
    private val mixBufferV = IntArray(frameLength.coerceAtLeast(4096))
    private val predictorU = IntArray(frameLength.coerceAtLeast(4096))
    private val predictorV = IntArray(frameLength.coerceAtLeast(4096))
    private val coefsU = IntArray(32)
    private val coefsV = IntArray(32)

    /**
     * Decodes a single ALAC RTP payload into interleaved little-endian 16-bit stereo PCM samples.
     * Returns the number of shorts written to [outPcm], or 0 on malformed frame.
     */
    fun decodeFrame(input: ByteArray, offset: Int, length: Int, outPcm: ShortArray): Int {
        if (length < 4) return 0
        val bits = BitReader(input, offset, length)
        val channels = bits.readBits(3) + 1
        if (channels !in 1..2) return 0

        bits.skipBits(16) // unused
        val hasSize = bits.readBits(1)
        val wastedBytes = bits.readBits(2)
        val isNotCompressed = bits.readBits(1)

        val outputSamples = if (hasSize != 0) bits.readBits(32) else frameLength
        if (outputSamples <= 0 || outputSamples > mixBufferU.size || outputSamples * 2 > outPcm.size) {
            return 0
        }

        if (channels == 1) {
            if (isNotCompressed != 0) {
                for (i in 0 until outputSamples) {
                    val sample = signExtend(bits.readBits(sampleSize), sampleSize).toShort()
                    outPcm[i * 2] = sample
                    outPcm[i * 2 + 1] = sample
                }
            } else {
                val shift = wastedBytes * 8
                val chanBits = sampleSize - shift
                bits.skipBits(8) // interlacingShift
                bits.skipBits(8) // interlacingLeftweight
                val mode = bits.readBits(4)
                val denShift = bits.readBits(4)
                val pbFactor = bits.readBits(3)
                val numCoefs = bits.readBits(5)
                for (i in 0 until numCoefs) {
                    coefsU[i] = signExtend(bits.readBits(16), 16)
                }
                val shiftBuf = if (shift > 0) IntArray(outputSamples) { bits.readBits(shift) } else null
                entropyDecode(bits, predictorU, outputSamples, chanBits, pbFactor)
                unpcBlock(predictorU, mixBufferU, outputSamples, coefsU, numCoefs, chanBits, denShift, mode)
                for (i in 0 until outputSamples) {
                    val raw = if (shiftBuf != null) (mixBufferU[i] shl shift) or shiftBuf[i] else mixBufferU[i]
                    val s = raw.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    outPcm[i * 2] = s
                    outPcm[i * 2 + 1] = s
                }
            }
            return outputSamples * 2
        }

        // Stereo (channels == 2)
        if (isNotCompressed != 0) {
            for (i in 0 until outputSamples) {
                val l = signExtend(bits.readBits(sampleSize), sampleSize).toShort()
                val r = signExtend(bits.readBits(sampleSize), sampleSize).toShort()
                outPcm[i * 2] = l
                outPcm[i * 2 + 1] = r
            }
            return outputSamples * 2
        }

        val shift = wastedBytes * 8
        val chanBits = (sampleSize - shift) + 1 // +1 for stereo difference coding
        val interlacingShift = bits.readBits(8)
        val interlacingLeftweight = bits.readBits(8)

        val modeU = bits.readBits(4)
        val denShiftU = bits.readBits(4)
        val pbFactorU = bits.readBits(3)
        val numCoefsU = bits.readBits(5)
        for (i in 0 until numCoefsU) {
            coefsU[i] = signExtend(bits.readBits(16), 16)
        }

        val modeV = bits.readBits(4)
        val denShiftV = bits.readBits(4)
        val pbFactorV = bits.readBits(3)
        val numCoefsV = bits.readBits(5)
        for (i in 0 until numCoefsV) {
            coefsV[i] = signExtend(bits.readBits(16), 16)
        }

        val shiftU = if (shift > 0) IntArray(outputSamples) else null
        val shiftV = if (shift > 0) IntArray(outputSamples) else null
        if (shift > 0 && shiftU != null && shiftV != null) {
            for (i in 0 until outputSamples) {
                shiftU[i] = bits.readBits(shift)
                shiftV[i] = bits.readBits(shift)
            }
        }

        entropyDecode(bits, predictorU, outputSamples, chanBits, pbFactorU)
        unpcBlock(predictorU, mixBufferU, outputSamples, coefsU, numCoefsU, chanBits, denShiftU, modeU)

        entropyDecode(bits, predictorV, outputSamples, chanBits, pbFactorV)
        unpcBlock(predictorV, mixBufferV, outputSamples, coefsV, numCoefsV, chanBits, denShiftV, modeV)

        // Stereo unmix (16-bit wrapping arithmetic matches reference alac.c)
        if (interlacingLeftweight != 0) {
            for (i in 0 until outputSamples) {
                val u = mixBufferU[i]
                val v = mixBufferV[i]
                val right = u - ((v * interlacingLeftweight) shr interlacingShift)
                val left = right + v
                val lFinal = if (shiftU != null) (left shl shift) or shiftU[i] else left
                val rFinal = if (shiftV != null) (right shl shift) or shiftV[i] else right
                outPcm[i * 2] = lFinal.toShort()
                outPcm[i * 2 + 1] = rFinal.toShort()
            }
        } else {
            for (i in 0 until outputSamples) {
                val lFinal = if (shiftU != null) (mixBufferU[i] shl shift) or shiftU[i] else mixBufferU[i]
                val rFinal = if (shiftV != null) (mixBufferV[i] shl shift) or shiftV[i] else mixBufferV[i]
                outPcm[i * 2] = lFinal.toShort()
                outPcm[i * 2 + 1] = rFinal.toShort()
            }
        }

        return outputSamples * 2
    }

    private fun entropyDecode(
        bits: BitReader,
        out: IntArray,
        numSamples: Int,
        sampleSize: Int,
        pbFactor: Int
    ) {
        var history = riceInitialHistory
        var signModifier = 0
        val riceModifier = (pbFactor * riceHistoryMult) / 4
        val kModifierMask = (1 shl riceKModifier) - 1
        var outputCount = 0

        while (outputCount < numSamples) {
            var k = 31 - riceKModifier - Integer.numberOfLeadingZeros((history ushr 9) + 3)
            k = if (k < 0) k + riceKModifier else riceKModifier

            var decodedValue = entropyDecodeValue(bits, sampleSize, k, -1)
            decodedValue += signModifier
            var finalValue = (decodedValue + 1) / 2
            if ((decodedValue and 1) != 0) {
                finalValue = -finalValue
            }
            out[outputCount] = finalValue
            signModifier = 0

            history += (decodedValue * riceModifier) - ((history * riceModifier) shr 9)
            if (decodedValue > 0xFFFF) {
                history = 0xFFFF
            }

            // Special case for compressed runs of zeros
            if (history < 128 && outputCount + 1 < numSamples) {
                signModifier = 1
                val kZero = Integer.numberOfLeadingZeros(history) + ((history + 16) / 64) - 24
                val blockSize = entropyDecodeValue(bits, 16, kZero, kModifierMask)
                if (blockSize > 0) {
                    val end = (outputCount + 1 + blockSize).coerceAtMost(numSamples)
                    for (z in (outputCount + 1) until end) {
                        out[z] = 0
                    }
                    outputCount += blockSize
                }
                if (blockSize > 0xFFFF) {
                    signModifier = 0
                }
                history = 0
            }
            outputCount++
        }
    }

    private fun entropyDecodeValue(
        bits: BitReader,
        readSampleSize: Int,
        k: Int,
        kModifierMask: Int
    ): Int {
        var x = 0
        while (x <= 8 && bits.readBit() == 1) {
            x++
        }
        if (x > 8) {
            val raw = bits.readBits(readSampleSize)
            val mask = -1 ushr (32 - readSampleSize)
            return raw and mask
        }
        if (k != 1) {
            val extraBits = if (k > 0) bits.readBits(k) else 0
            x *= (((1 shl k) - 1) and kModifierMask)
            if (extraBits > 1) {
                x += extraBits - 1
            } else if (k > 0) {
                bits.unreadBits(1)
            }
        }
        return x
    }

    private fun unpcBlock(
        pc: IntArray,
        out: IntArray,
        num: Int,
        coefs: IntArray,
        numCoefs: Int,
        chanBits: Int,
        denShift: Int,
        mode: Int
    ) {
        if (num == 0) return
        if (numCoefs == 0) {
            System.arraycopy(pc, 0, out, 0, num)
            return
        }

        if (numCoefs == 31 || mode == 15) {
            // Simple 1st-order delta predictor
            out[0] = pc[0]
            for (i in 1 until num) {
                out[i] = signExtend(out[i - 1] + pc[i], chanBits)
            }
            return
        }

        out[0] = pc[0]
        val warmup = numCoefs.coerceAtMost(num - 1)
        for (i in 1..warmup) {
            out[i] = signExtend(out[i - 1] + pc[i], chanBits)
        }

        val denHalf = if (denShift > 0) 1 shl (denShift - 1) else 0
        for (i in (warmup + 1) until num) {
            val baseIdx = i - numCoefs - 1
            val base = out[baseIdx]
            var sum = denHalf
            for (j in 0 until numCoefs) {
                sum += (out[baseIdx + numCoefs - j] - base) * coefs[j]
            }
            val predicted = base + (sum shr denShift)
            var err = pc[i]
            val sample = signExtend(predicted + err, chanBits)
            out[i] = sample

            if (err > 0) {
                var j = numCoefs - 1
                while (j >= 0 && err > 0) {
                    val d = base - out[baseIdx + numCoefs - j]
                    val sign = d.compareTo(0)
                    coefs[j] -= sign
                    val absD = d * sign
                    err -= (absD shr denShift) * (numCoefs - j)
                    j--
                }
            } else if (err < 0) {
                var j = numCoefs - 1
                while (j >= 0 && err < 0) {
                    val d = base - out[baseIdx + numCoefs - j]
                    val sign = -d.compareTo(0)
                    coefs[j] -= sign
                    val negD = d * sign
                    err -= (negD shr denShift) * (numCoefs - j)
                    j--
                }
            }
        }
    }

    private fun signExtend(value: Int, bits: Int): Int {
        val shift = 32 - bits
        return (value shl shift) shr shift
    }

    private class BitReader(
        private val data: ByteArray,
        private val baseOffset: Int,
        private val length: Int
    ) {
        private var bitPos = 0
        private val totalBits = length * 8

        fun readBit(): Int {
            if (bitPos >= totalBits) return 0
            val byteIdx = baseOffset + (bitPos ushr 3)
            val shift = 7 - (bitPos and 7)
            bitPos++
            return (data[byteIdx].toInt() ushr shift) and 1
        }

        fun readBits(count: Int): Int {
            var result = 0
            var remaining = count
            while (remaining > 0) {
                if (bitPos >= totalBits) {
                    result = result shl remaining
                    break
                }
                val byteIdx = baseOffset + (bitPos ushr 3)
                val bitInByte = bitPos and 7
                val avail = 8 - bitInByte
                val take = minOf(remaining, avail)
                val mask = (1 shl take) - 1
                val extracted = (data[byteIdx].toInt() ushr (avail - take)) and mask
                result = (result shl take) or extracted
                bitPos += take
                remaining -= take
            }
            return result
        }

        fun skipBits(count: Int) {
            bitPos = (bitPos + count).coerceAtMost(totalBits)
        }

        fun unreadBits(count: Int) {
            bitPos = (bitPos - count).coerceAtLeast(0)
        }
    }

    companion object {
        /** Parses `a=fmtp:96 <frameLength> <compat> <bitDepth> <pb> <mb> <kb> <channels> ...` */
        fun fromFmtp(fmtp: String): AlacDecoder {
            val parts = fmtp.trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull() }
            // parts[0] is payload type (96) if included, otherwise frameLength
            val offset = if (parts.isNotEmpty() && parts[0] == 96) 1 else 0
            if (parts.size < offset + 7) return AlacDecoder()
            return AlacDecoder(
                frameLength = parts[offset].coerceIn(64, 4096),
                sampleSize = parts[offset + 2].coerceIn(8, 32),
                riceHistoryMult = parts[offset + 3],
                riceInitialHistory = parts[offset + 4],
                riceKModifier = parts[offset + 5],
                numChannels = parts[offset + 6].coerceIn(1, 2)
            )
        }
    }
}
