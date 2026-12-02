package dev.messagerelay

/** Conservative, local classifier. Never modifies the original text. */
object TransactionFilter {
    private val secret = Regex("رمز|گذر[\\s‌]*واژه|احراز|کد|فعال[\\s‌]*سازی|ورود|تایید|تأیید|شناسه[\\s‌]*تایید|otp|passcode|password|verification|verify|security[\\s-]*code|one[\\s-]*time|login|sign[\\s-]*in|authentication|pin\\b|cvv|token", RegexOption.IGNORE_CASE)
    private val event = Regex("(?im)(?:^|[\\s:：])(?:برداشت|واریز|خرید|دریافت وجه|انتقال وجه|بستانکار|بدهکار|پرداخت|debit|credit|purchase|withdrawal|deposit)(?:[\\s:：+\\-]|$)")
    private val bank = Regex("بانک|bank|حساب|account|کارت|card|شبا|iban", RegexOption.IGNORE_CASE)
    private val balance = Regex("(?:مانده(?:[\\s‌]+حساب)?|موجودی|balance)[\\s:：=]*[+\\-]?[0-9][0-9,٬.،]*", RegexOption.IGNORE_CASE)
    private val amount = Regex("(?im)(?:برداشت|واریز|خرید|دریافت وجه|انتقال وجه|بستانکار|بدهکار|پرداخت|debit|credit|purchase|withdrawal|deposit|مبلغ|amount)[\\s:：=]*[+\\-]?[0-9][0-9,٬.،]*|[0-9][0-9,٬.،]*[\\s‌]*(?:ریال|تومان|irr|rial|toman)\\b")
    fun accepts(original: String): Boolean {
        if (original.isBlank() || original.length > 4096) return false
        val text = original.map { c -> when (c) {
            in '۰'..'۹' -> '0' + (c - '۰')
            in '٠'..'٩' -> '0' + (c - '٠')
            'ي', 'ى' -> 'ی'
            'ك' -> 'ک'
            '\u200c', '\u200d', '\u200e', '\u200f', '\u061c' -> ' '
            else -> c
        } }.joinToString("")
        if (secret.containsMatchIn(text)) return false
        return event.containsMatchIn(text) && bank.containsMatchIn(text) &&
            amount.containsMatchIn(text) && balance.containsMatchIn(text)
    }
}
