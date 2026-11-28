package com.zxtzxeditor.app

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform