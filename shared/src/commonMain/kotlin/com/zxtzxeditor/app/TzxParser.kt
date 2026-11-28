package com.zxtzxeditor.app

class TzxParser {

    fun parse(data: ByteArray): List<TzxBlock> {

        if (data.size < 10) {
            throw IllegalArgumentException("TZX file is too small")
        }

        val signature = byteArrayOf(
            0x5A, 0x58, 0x54, 0x61,
            0x70, 0x65, 0x21, 0x1A
        )

        for (i in signature.indices) {
            if (data[i] != signature[i]) {
                throw IllegalArgumentException(
                    "Invalid TZX header"
                )
            }
        }

        val blocks = mutableListOf<TzxBlock>()
        var pos = 10

        fun requireBytes(count: Long) {
            if (count < 0 || count > data.size.toLong() - pos) {
                throw IllegalArgumentException(
                    "Incomplete block at position $pos"
                )
            }
        }

        fun u8(): Int {
            requireBytes(1)
            return data[pos++].toInt() and 0xFF
        }

        fun u16(): Int {
            val a = u8()
            val b = u8()
            return a or (b shl 8)
        }

        fun u24(): Int {
            val a = u16()
            return a or (u8() shl 16)
        }

        fun u32(): Long {
            val a = u16().toLong()
            val b = u16().toLong()
            return a or (b shl 16)
        }

        fun skip(count: Long) {
            requireBytes(count)
            pos += count.toInt()
        }

        fun length32() {
            skip(u32())
        }

        while (pos < data.size) {

            val start = pos
            val id = u8()

            val description = when (id) {

                0x10 -> {
                    skip(2)
                    skip(u16().toLong())
                    "Standard Speed Data"
                }

                0x11 -> {
                    skip(15)
                    skip(u24().toLong())
                    "Turbo Speed Data"
                }

                0x12 -> {
                    skip(4)
                    "Pure Tone"
                }

                0x13 -> {
                    val count = u8()
                    skip(count.toLong() * 2)
                    "Pulse Sequence"
                }

                0x14 -> {
                    skip(7)
                    skip(u24().toLong())
                    "Pure Data"
                }

                0x15 -> {
                    skip(5)
                    skip(u24().toLong())
                    "Direct Recording"
                }

                0x18 -> {
                    length32()
                    "CSW Recording"
                }

                0x19 -> {
                    length32()
                    "Generalized Data"
                }

                0x20 -> {
                    skip(2)
                    "Pause / Stop"
                }

                0x21 -> {
                    skip(u8().toLong())
                    "Group Start"
                }

                0x22 -> "Group End"

                0x23 -> {
                    skip(2)
                    "Jump"
                }

                0x24 -> {
                    skip(2)
                    "Loop Start"
                }

                0x25 -> "Loop End"

                0x26 -> {
                    skip(u16().toLong() * 2)
                    "Call Sequence"
                }

                0x27 -> "Return"

                0x28 -> {
                    skip(u16().toLong())
                    "Select Block"
                }

                0x2A -> {
                    length32()
                    "Stop Tape (48K)"
                }

                0x2B -> {
                    length32()
                    "Set Signal Level"
                }

                0x30 -> {
                    skip(u8().toLong())
                    "Text Description"
                }

                0x31 -> {
                    skip(1)
                    skip(u8().toLong())
                    "Message"
                }

                0x32 -> {
                    skip(u16().toLong())
                    "Archive Info"
                }

                0x33 -> {
                    skip(u8().toLong() * 3)
                    "Hardware Type"
                }

                0x35 -> {
                    skip(16)
                    length32()
                    "Custom Info"
                }

                0x4B -> {
                    length32()
                    "Kansas City Standard"
                }

                0x5A -> {
                    skip(9)
                    "Glue Block"
                }

                else -> {
                    throw IllegalArgumentException(
                        "Unknown TZX block: 0x" +
                                id.toString(16).uppercase() +
                                " at position $start"
                    )
                }
            }

            val raw = data.copyOfRange(start, pos)

            blocks.add(
                TzxBlock(
                    id = id,
                    rawData = raw,
                    description = description
                )
            )
        }

        return blocks
    }
}
