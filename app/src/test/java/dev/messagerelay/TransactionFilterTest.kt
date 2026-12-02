package dev.messagerelay

import org.junit.Test

class TransactionFilterTest {
@Test fun classification() {
    val cases = listOf(
        true to "بانک نمونه\nبرداشت: ۲۵۰٬۰۰۰ ریال\nحساب: ۱۲۳۴\nمانده: ۱٬۰۰۰٬۰۰۰",
        true to "بانک نمونه\nواريز: ١٢٣٤\nمانده حساب: ٥٦٧٨",
        true to "Example Bank\nDebit: 250\nAccount: 1234\nBalance: 1000",
        true to "بانک نمونه\nخرید 500 تومان\nموجودی: 10000",
        false to "رمز پویا: 123456",
        false to "کد ورود شما 123456",
        false to "OTP 123456",
        false to "سلام خوبی؟",
        false to "بانک نمونه",
        false to "برداشت: 1000",
        false to "بانک نمونه\nبرداشت: 1000\nمانده: 2000\nرمز پویا: 123456",
        false to "Example Bank\nDebit: 10\nBalance: 20\nVerification code: 123456",
        false to "بانک نمونه\nواریز: 100\nمانده: 200\nکد: 123456"
    )
    cases.forEachIndexed { index, (expected, input) ->
        check(TransactionFilter.accepts(input) == expected) { "Failed case ${index+1}" }
    }
    println("PASS: ${cases.size} transaction classification cases")
}

}
