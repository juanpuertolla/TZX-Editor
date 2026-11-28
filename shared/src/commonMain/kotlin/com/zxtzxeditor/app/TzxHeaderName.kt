
package com.zxtzxeditor.app

object TzxHeaderName {

    fun getName(block: TzxBlock): String? {

        val data = block.rawData

        val dataOffset: Int
        val dataLength: Int

        when (block.id) {

            0x10 -> {
                if (data.size < 5) return null

                dataOffset = 5

                dataLength =
                    (data[3].toInt() and 0xFF) or
                            ((data[4].toInt() and 0xFF) shl 8)
            }

            0x11 -> {
                if (data.size < 19) return null

                dataOffset = 19

                dataLength =
                    (data[16].toInt() and 0xFF) or
                            ((data[17].toInt() and 0xFF) shl 8) or
                            ((data[18].toInt() and 0xFF) shl 16)
            }

            else -> return null
        }

        // Una cabecera estándar Spectrum ocupa 19 bytes.
        if (dataLength != 19) return null

        if (data.size - dataOffset != 19) return null

        // Byte 0: flag de cabecera.
        if ((data[dataOffset].toInt() and 0xFF) != 0x00) {
            return null
        }

        // Byte 1: tipo de cabecera Spectrum (0..3).
        val headerType = data[dataOffset + 1].toInt() and 0xFF

        if (headerType !in 0..3) return null

        // Comprobar checksum XOR de los 19 bytes.
        var checksum = 0

        for (i in dataOffset until dataOffset + 19) {
            checksum = checksum xor (data[i].toInt() and 0xFF)
        }

        if (checksum != 0) return null

        // Bytes 2..11: nombre de 10 caracteres.
        val name = buildString {
            for (i in dataOffset + 2 until dataOffset + 12) {
                append((data[i].toInt() and 0xFF).toChar())
            }
        }.trimEnd()

        if (name.isBlank()) return null

        if (block.id == 0x10) {

            val prefix = when (headerType) {
                0x00 -> "Program:"
                0x01 -> "Number array:"
                0x02 -> "Character array:"
                0x03 -> "Bytes:"
                else -> return null
            }

            return "$prefix $name"
        }

        return name    }
}
