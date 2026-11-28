
package com.zxtzxeditor.app

class TzxWriter {

    fun write(
        blocks: List<TzxBlock>,
        originalHeader: ByteArray
    ): ByteArray {

        require(originalHeader.size == 10) {
            "La cabecera TZX debe tener 10 bytes"
        }

        val signature = byteArrayOf(
            0x5A, 0x58, 0x54, 0x61,
            0x70, 0x65, 0x21, 0x1A
        )

        require(
            originalHeader.copyOfRange(0, 8)
                .contentEquals(signature)
        ) {
            "Cabecera TZX no válida"
        }

        val totalSize = originalHeader.size.toLong() +
                blocks.sumOf { it.rawData.size.toLong() }

        require(totalSize <= Int.MAX_VALUE) {
            "El archivo TZX es demasiado grande"
        }

        val result = ByteArray(totalSize.toInt())

        originalHeader.copyInto(result)

        var pos = originalHeader.size

        for (block in blocks) {

            require(
                block.rawData.isNotEmpty() &&
                        (block.rawData[0].toInt() and 0xFF) == block.id
            ) {
                "Bloque TZX no válido: ${block.hexId}"
            }

            block.rawData.copyInto(
                destination = result,
                destinationOffset = pos
            )

            pos += block.rawData.size
        }

        return result
    }
}
