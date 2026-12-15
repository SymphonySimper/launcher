package com.symphonysimper.launcher

import android.os.Trace

suspend fun <T> traced(name: String, block: suspend () -> T): T {
    Trace.beginAsyncSection(name, 0)
    try {
        return block()
    } finally {
        Trace.endAsyncSection(name, 0)
    }
}
