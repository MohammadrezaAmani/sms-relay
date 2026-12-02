package dev.messagerelay

import java.net.HttpURLConnection

object Transport {
    fun post(item: RelayStore.Item, kind: String = "transaction_sms"): Int {
        require(kind == "test" || (kind == "transaction_sms" && TransactionFilter.accepts(item.text)))
        val url = Endpoint.parse(item.endpoint, item.allowHttp).toURL()
        val c = url.openConnection() as HttpURLConnection
        try {
            c.instanceFollowRedirects = false
            c.connectTimeout = 12_000
            c.readTimeout = 12_000
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.setRequestProperty("Idempotency-Key", item.id)
            val bytes = item.payload(kind).toString().toByteArray(Charsets.UTF_8)
            c.setFixedLengthStreamingMode(bytes.size)
            c.outputStream.use { it.write(bytes) }
            return c.responseCode
        } finally { c.disconnect() }
    }
}
