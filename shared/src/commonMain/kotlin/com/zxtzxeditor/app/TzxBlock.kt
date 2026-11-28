package com.zxtzxeditor.app

class TzxBlock(
    val id: Int,
    val rawData: ByteArray,
    val description: String
) {
    val size: Int
        get() = rawData.size

    val hexId: String
        get() = "0x" + id.toString(16)
            .uppercase()
            .padStart(2, '0')
}
