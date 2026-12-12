
package com.zxtzxeditor.app

object TzxBlockEditor {

    fun readUnsigned16(data: ByteArray, offset: Int): Int {
        require(offset >= 0 && offset + 2 <= data.size)

        return (data[offset].toInt() and 0xFF) or
                ((data[offset + 1].toInt() and 0xFF) shl 8)
    }

    fun readSigned16(data: ByteArray, offset: Int): Int {
        val value = readUnsigned16(data, offset)
        return if (value >= 32768) value - 65536 else value
    }

    fun readText(data: ByteArray, offset: Int): String {
        require(offset >= 0 && offset <= data.size)

        return buildString {
            for (i in offset until data.size) {
                append((data[i].toInt() and 0xFF).toChar())
            }
        }
    }


    fun updatePause(
        block: TzxBlock,
        milliseconds: Int
    ): TzxBlock {

        require(milliseconds in 0..65535) {
            "Pause must be between 0 and 65535 ms"
        }

        val offset = pauseOffset(block.id)
            ?: throw IllegalArgumentException(
                "This block does not support pause editing"
            )

        require(block.rawData.size >= offset + 2) {
            "Incomplete TZX block"
        }

        val data = block.rawData.copyOf()

        data[offset] =
            (milliseconds and 0xFF).toByte()

        data[offset + 1] =
            ((milliseconds shr 8) and 0xFF).toByte()

        return TzxBlock(
            block.id,
            data,
            block.description
        )
    }


    fun updateJump(
        block: TzxBlock,
        offset: Int
    ): TzxBlock {

        require(block.id == 0x23)
        require(offset in -32768..32767) {
            "Offset must be between -32768 and 32767"
        }
        require(block.rawData.size == 3)

        val data = block.rawData.copyOf()

        data[1] = (offset and 0xFF).toByte()
        data[2] = ((offset shr 8) and 0xFF).toByte()

        return TzxBlock(
            block.id,
            data,
            block.description
        )
    }

    fun updateText(
        block: TzxBlock,
        text: String
    ): TzxBlock {

        require(block.id == 0x30)

        return TzxBlockFactory.createTextDescription(text)
    }

    fun updateMessage(
        block: TzxBlock,
        seconds: Int,
        text: String
    ): TzxBlock {

        require(block.id == 0x31)

        return TzxBlockFactory.createMessage(
            seconds = seconds,
            text = text
        )
    }

    private fun pauseOffset(blockId: Int): Int? {

        return when (blockId) {

            0x10 -> 1
            0x11 -> 14
            0x14 -> 6
            0x15 -> 3
            0x18 -> 5
            0x19 -> 5
            0x20 -> 1

            else -> null
        }
    }

    fun supportsPause(blockId: Int): Boolean {

        return pauseOffset(blockId) != null
    }

    fun readPause(block: TzxBlock): Int {

        val offset = pauseOffset(block.id)
            ?: throw IllegalArgumentException(
                "This block has no editable pause"
            )

        return readUnsigned16(block.rawData, offset)
    }
    fun readSelectOptions(block: TzxBlock): List<TzxSelectOption> {
        val data = block.rawData
        require(block.id == 0x28 && data.size >= 4 && data[0].toInt() == 0x28) {
            "Invalid Select block"
        }
        require(readUnsigned16(data, 1) == data.size - 3) {
            "Invalid Select block length"
        }
        val count = data[3].toInt() and 0xFF
        var pos = 4
        val options = List(count) {
            require(data.size - pos >= 3) { "Incomplete Select option" }
            val offset = readSigned16(data, pos)
            val length = data[pos + 2].toInt() and 0xFF
            pos += 3
            require(data.size - pos >= length) { "Incomplete Select option text" }
            val text = readText(data.copyOfRange(pos, pos + length), 0)
            pos += length
            TzxSelectOption(offset, text)
        }
        require(pos == data.size) { "Unexpected bytes in Select block" }
        return options
    }

    fun canEdit(blockId: Int): Boolean {

        return supportsPause(blockId) ||
                blockId in listOf(
            0x23,
            0x28,
            0x30,
            0x31,
            0x32
        )
    }
}
