package com.pakat.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Application entry point and Hilt root (ADR-0005, spec 04 M1 item 1). */
@HiltAndroidApp
class PakatApplication : Application()
