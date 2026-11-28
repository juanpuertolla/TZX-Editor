
package com.zxtzxeditor.app

data class TzxSelectOption(
    val offset: Int,
    val text: String
)

data class TzxArchiveEntry(
    val type: Int,
    val text: String
)

object TzxBlockFactory {

    // 0x20 - Pause / Stop
    // ID (1 byte) + duración (2 bytes LE)

    fun createPause(milliseconds: Int): TzxBlock {

        require(milliseconds in 0..65535) {
            "Duration must be between 0 and 65535 ms"
        }

        val data = byteArrayOf(
            0x20,
            (milliseconds and 0xFF).toByte(),
            ((milliseconds shr 8) and 0xFF).toByte()
        )

        return TzxBlock(
            id = 0x20,
            rawData = data,
            description = "Pause / Stop"
        )
    }

    // 0x23 - Jump
    // ID (1 byte) + desplazamiento con signo (2 bytes LE)

    fun createJump(offset: Int): TzxBlock {

        require(offset in -32768..32767) {
            "Offset must be between -32768 and 32767"
        }

        val data = byteArrayOf(
            0x23,
            (offset and 0xFF).toByte(),
            ((offset shr 8) and 0xFF).toByte()
        )

        return TzxBlock(
            id = 0x23,
            rawData = data,
            description = "Jump"
        )
    }

    // 0x2A - Stop Tape (48K)
    // ID (1 byte) + longitud DWORD (4 bytes a cero)

    fun createStop48K(): TzxBlock {

        val data = byteArrayOf(
            0x2A,
            0x00,
            0x00,
            0x00,
            0x00
        )

        return TzxBlock(
            id = 0x2A,
            rawData = data,
            description = "Stop Tape (48K)"
        )
    }


// Convierte texto a bytes de 8 bits.
// Acepta caracteres Unicode U+0000 a U+00FF.
// La interpretación visual de los caracteres
// extendidos depende del programa lector.

private fun encodeText(text: String): ByteArray {

    require(text.length <= 255) {
        "Text must not exceed 255 bytes"
    }

    require(text.all { it.code <= 255 }) {
        "Text contains characters not supported " +
                "by 8-bit encoding"
    }

    return ByteArray(text.length) { index ->
        text[index].code.toByte()
    }
}

// 0x30 - Text Description
// ID (1) + longitud (1) + texto

fun createTextDescription(text: String): TzxBlock {

    val textBytes = encodeText(text)

    val data = byteArrayOf(
        0x30,
        textBytes.size.toByte()
    ) + textBytes

    return TzxBlock(
        id = 0x30,
        rawData = data,
        description = "Text Description"
    )
}

// 0x31 - Message
// ID (1) + duración en segundos (1)
// + longitud del texto (1) + texto

fun createMessage(
    seconds: Int,
    text: String
): TzxBlock {

    require(seconds in 0..255) {
        "Duration must be between 0 and 255 seconds"
    }

    val textBytes = encodeText(text)

    val data = byteArrayOf(
        0x31,
        seconds.toByte(),
        textBytes.size.toByte()
    ) + textBytes

    return TzxBlock(
        id = 0x31,
        rawData = data,
        description = "Message"
    )
}

    fun createSelectBlock(
        options: List<TzxSelectOption>
    ): TzxBlock {

        require(options.size in 1..255) {
            "There must be between 1 and 255 options"
        }

        val content = mutableListOf<Byte>()

        content.add(options.size.toByte())

        for (option in options) {

            require(option.offset in -32768..32767) {
                "Offset out of range"
            }

            val textBytes = encodeText(option.text)

            content.add(
                (option.offset and 0xFF).toByte()
            )

            content.add(
                ((option.offset shr 8) and 0xFF).toByte()
            )

            content.add(textBytes.size.toByte())

            content.addAll(textBytes.toList())
        }

        require(content.size <= 65535) {
            "The Select block is too large"
        }

        val length = content.size

        val data = byteArrayOf(
            0x28,
            (length and 0xFF).toByte(),
            ((length shr 8) and 0xFF).toByte()
        ) + content.toByteArray()

        return TzxBlock(
            id = 0x28,
            rawData = data,
            description = "Select Block"
        )
    }

    fun createArchiveInfo(
        entries: List<TzxArchiveEntry>
    ): TzxBlock {

        require(entries.size in 1..255) {
            "There must be between 1 and 255 entries"
        }

        val content = mutableListOf<Byte>()

        content.add(entries.size.toByte())

        for (entry in entries) {

            require(entry.type in 0..255) {
                "Field type out of range"
            }

            val textBytes = encodeText(entry.text)

            content.add(entry.type.toByte())

            content.add(textBytes.size.toByte())

            content.addAll(textBytes.toList())
        }

        require(content.size <= 65535) {
            "The Archive Info block is too large"
        }

        val length = content.size

        val data = byteArrayOf(
            0x32,
            (length and 0xFF).toByte(),
            ((length shr 8) and 0xFF).toByte()
        ) + content.toByteArray()

        return TzxBlock(
            id = 0x32,
            rawData = data,
            description = "Archive Info"
        )
    }

}