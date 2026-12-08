package com.example.myapplication.ui.components

import android.net.Uri
import android.util.Base64
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import okio.Buffer

data class ParsedDataUri(
    val mimeType: String,
    val bytes: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ParsedDataUri) return false
        return mimeType == other.mimeType && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int = 31 * mimeType.hashCode() + bytes.contentHashCode()
}

internal fun parseDataUri(
    uriString: String,
    base64Decoder: (String) -> ByteArray = { encoded -> Base64.decode(encoded, Base64.DEFAULT) },
): ParsedDataUri {
    require(uriString.startsWith("data:", ignoreCase = true)) { "Not a data URI" }
    val commaIndex = uriString.indexOf(',')
    require(commaIndex > 4) { "Invalid data URI format" }

    val header = uriString.substring(5, commaIndex)
    val mimeType = header.substringBefore(';').ifBlank { "image/jpeg" }
    val isBase64 = header.split(';').any { it.equals("base64", ignoreCase = true) }
    val payload = uriString.substring(commaIndex + 1)

    val bytes =
        if (isBase64) {
            base64Decoder(payload)
        } else {
            Uri.decode(payload).toByteArray(Charsets.UTF_8)
        }

    return ParsedDataUri(mimeType = mimeType, bytes = bytes)
}

class DataUriFetcher(
    private val uriString: String,
    private val options: Options,
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val parsed = parseDataUri(uriString)
        val buffer = Buffer().write(parsed.bytes)
        return SourceResult(
            source = ImageSource(buffer, options.context),
            mimeType = parsed.mimeType,
            dataSource = DataSource.MEMORY,
        )
    }

    class Factory : Fetcher.Factory<Uri> {
        override fun create(
            data: Uri,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher? {
            if (!data.scheme.equals("data", ignoreCase = true)) return null
            return DataUriFetcher(data.toString(), options)
        }
    }
}
