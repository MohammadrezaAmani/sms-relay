package dev.messagerelay

import java.net.URI

object Endpoint {
    fun parse(raw: String, allowHttp: Boolean): URI {
        val uri = URI(raw.trim())
        require(uri.scheme.equals("https", true) || (allowHttp && uri.scheme.equals("http", true))) {
            "HTTPS لازم است؛ برای سرور آزمایشی HTTP را فعال کنید."
        }
        require(!uri.host.isNullOrBlank() && uri.userInfo == null && uri.fragment == null &&
            (uri.port == -1 || uri.port in 1..65535)) { "آدرس کامل سرور معتبر نیست." }
        return uri
    }
}
