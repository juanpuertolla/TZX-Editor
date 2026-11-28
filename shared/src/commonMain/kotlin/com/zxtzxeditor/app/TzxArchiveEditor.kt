
package com.zxtzxeditor.app

object TzxArchiveEditor {

    fun fieldName(type: Int): String = when (type) {
        0x00 -> "Full title"
        0x01 -> "Software house/publisher"
        0x02 -> "Author(s)"
        0x03 -> "Year of publication"
        0x04 -> "Language"
        0x05 -> "Game/utility type"
        0x06 -> "Price"
        0x07 -> "Protection scheme/loader"
        0x08 -> "Origin"
        0xFF -> "Comments"
        else -> "Unknown (0x${type.toString(16).uppercase().padStart(2, '0')})"
    }

    fun readEntries(block: TzxBlock): List<TzxArchiveEntry> {

        require(block.id == 0x32) {
            "This is not an Archive Info block"
        }

        val data = block.rawData

        require(data.size >= 4) {
            "Incomplete Archive Info block"
        }

        val length =
            (data[1].toInt() and 0xFF) or
                    ((data[2].toInt() and 0xFF) shl 8)

        require(length == data.size - 3) {
            "Invalid Archive Info length"
        }

        val count = data[3].toInt() and 0xFF
        val entries = mutableListOf<TzxArchiveEntry>()

        var pos = 4

        repeat(count) {

            require(pos + 2 <= data.size) {
                "Incomplete Archive Info entry"
            }

            val type = data[pos++].toInt() and 0xFF
            val textLength = data[pos++].toInt() and 0xFF

            require(textLength <= data.size - pos) {
                "Incomplete Archive Info text"
            }

            val text = buildString {
                repeat(textLength) {
                    append((data[pos++].toInt() and 0xFF).toChar())
                }
            }

            entries.add(TzxArchiveEntry(type, text))
        }

        require(pos == data.size) {
            "Extra data in Archive Info"
        }

        return entries
    }
}
