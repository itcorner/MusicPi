package com.example.musicpi

import android.os.Build

/** Android blurs only from version 12 (API 31) on. */
actual val canBlur: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
