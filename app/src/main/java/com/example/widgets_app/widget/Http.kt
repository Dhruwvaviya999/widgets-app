package com.example.widgets_app.widget

import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

private const val TIMEOUT_MILLIS = 10_000

/** Blocks. Throws [IOException] unless the answer is complete and successful. */
@Throws(IOException::class)
internal fun httpGet(url: String): String = httpOpen(url) { it.bufferedReader().readText() }

@Throws(IOException::class)
internal fun <T> httpOpen(url: String, read: (InputStream) -> T): T {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = TIMEOUT_MILLIS
    connection.readTimeout = TIMEOUT_MILLIS
    try {
        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
            throw IOException("HTTP ${connection.responseCode}")
        }
        return connection.inputStream.use(read)
    } finally {
        connection.disconnect()
    }
}
