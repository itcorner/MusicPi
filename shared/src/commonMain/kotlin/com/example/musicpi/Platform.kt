package com.example.musicpi

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
