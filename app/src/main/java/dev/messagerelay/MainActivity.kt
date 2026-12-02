package dev.messagerelay

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.View
import android.widget.*
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var endpoint: EditText
    private lateinit var http: Switch
    private lateinit var auto: Switch
    private lateinit var status: TextView
    private lateinit var test: Button
    private lateinit var toggle: Button
    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() { updateStatus(); handler.postDelayed(this, 1000) }
    }
    private fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
    private fun permitted() = checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(root) }
        setContentView(scroll)
        if (android.os.Build.VERSION.SDK_INT >= 35) {
            scroll.setOnApplyWindowInsetsListener { v, insets ->
                val b = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
                v.setPadding(b.left,b.top,b.right,b.bottom); insets
            }
            scroll.requestApplyInsets()
        }
        fun label(text: String, size: Float = 16f): TextView = TextView(this).apply {
            this.text = text; textSize = size; setTextColor(Color.rgb(25,35,50)); setPadding(0,dp(9),0,dp(7)); root.addView(this)
        }
        fun button(text: String, action: () -> Unit): Button = Button(this).apply {
            this.text = text; isAllCaps = false; setOnClickListener { action() }; root.addView(this)
        }
        label("Bank SMS Relay", 29f)
        label("ارسال خودکار پیامک تراکنشی · نسخه توسعه", 14f)
        label("آدرس کامل سرور")
        endpoint = EditText(this).apply {
            hint = "https://example.com/v1/messages"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            layoutDirection = View.LAYOUT_DIRECTION_LTR; textDirection = View.TEXT_DIRECTION_LTR; setSingleLine(true); root.addView(this)
        }
        http = Switch(this).apply { text = "اجازه HTTP فقط برای محیط توسعه"; root.addView(this) }
        auto = Switch(this).apply { text = "ادامه فعالیت بعد از روشن‌شدن گوشی"; root.addView(this) }
        button("ذخیره تنظیمات") { if (saveSettings() != null) { if (RelayStore.count(this) > 0) Scheduler.schedule(this); toast("تنظیمات ذخیره شد.") } }
        test = button("تست اتصال به سرور") { testServer() }
        label("دریافت پیامک", 20f)
        label("پیامک تراکنشی از هر فرستنده، بدون انتخاب دستی. پیام‌های ورود و احراز هویت ارسال نمی‌شوند.", 14f)
        button("درخواست مجوز دریافت SMS") { if (!permitted()) requestPermissions(arrayOf(Manifest.permission.RECEIVE_SMS), 11) else toast("مجوز فعال است.") }
        toggle = button("فعال‌سازی") { toggleRelay() }
        label("وضعیت ارسال", 20f)
        status = label("")
        button("تلاش مجدد صف") { if (RelayStore.count(this) > 0 && Scheduler.schedule(this)) toast("صف زمان‌بندی شد.") else toast("صف خالی است یا ارسال غیرفعال است.") }
        button("پاک کردن صف") {
            AlertDialog.Builder(this).setMessage("پیام‌های ارسال‌نشده حذف شوند؟")
                .setNegativeButton("انصراف", null).setPositiveButton("حذف") { _, _ ->
                    Scheduler.cancel(this); RelayStore.clear(this); updateStatus()
                }.show()
        }
        val s = RelayStore.settings(this)
        endpoint.setText(s.endpoint); http.isChecked = s.allowHttp; auto.isChecked = s.autoStart
        if (s.enabled && RelayStore.count(this) > 0) Scheduler.schedule(this)
        updateStatus()
    }
    private fun saveSettings(enabled: Boolean = RelayStore.settings(this).enabled): RelayStore.Settings? = try {
        val s = RelayStore.Settings(Endpoint.parse(endpoint.text.toString(), http.isChecked).toASCIIString(), http.isChecked, auto.isChecked, enabled)
        check(RelayStore.save(this, s)); s
    } catch (e: Exception) { toast(e.message ?: "تنظیمات نامعتبر"); null }
    private fun toggleRelay() {
        if (RelayStore.settings(this).enabled) {
            RelayStore.pause(this); Scheduler.cancel(this); updateStatus(); return
        }
        if (!permitted()) { requestPermissions(arrayOf(Manifest.permission.RECEIVE_SMS), 11); return }
        AlertDialog.Builder(this).setTitle("فعال‌سازی ارسال خودکار")
            .setMessage("پیامک‌های شناسایی‌شده به‌عنوان تراکنش بانکی به مقصد ذخیره‌شده ارسال می‌شوند. مقصد: ${endpoint.text}")
            .setNegativeButton("انصراف", null).setPositiveButton("فعال‌سازی") { _, _ ->
                if (saveSettings(true) != null) { if (RelayStore.count(this) > 0) Scheduler.schedule(this); updateStatus() }
            }.show()
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 11) { updateStatus(); toast(if (permitted()) "مجوز داده شد؛ ارسال را فعال کنید." else "مجوز داده نشد یا نصب‌کننده آن را مجاز نکرده است.") }
    }
    private fun testServer() {
        val s = saveSettings() ?: return
        test.isEnabled = false
        executor.submit {
            val result = try { val code = Transport.post(RelayStore.testItem(s), "test"); "HTTP $code · " + if (code in 200..299) "اتصال موفق" else "پاسخ ناموفق" }
                catch (_: Exception) { "اتصال ناموفق؛ آدرس و شبکه را بررسی کنید." }
            runOnUiThread { if (!isDestroyed) { test.isEnabled = true; AlertDialog.Builder(this).setTitle("نتیجه تست").setMessage(result).setPositiveButton("باشه", null).show() } }
        }
    }
    private fun updateStatus() {
        val enabled = RelayStore.settings(this).enabled
        toggle.text = if (enabled) "توقف ارسال خودکار" else "فعال‌سازی ارسال خودکار"
        status.text = "مجوز SMS: ${if (permitted()) "داده شده" else "داده نشده"}\nارسال خودکار: ${if (enabled && permitted()) "فعال" else "غیرفعال"}\nپیام‌های در صف: ${RelayStore.count(this)}\n${RelayStore.status(this)}"
    }
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    override fun onResume() { super.onResume(); handler.post(refresh) }
    override fun onPause() { handler.removeCallbacks(refresh); super.onPause() }
    override fun onDestroy() { executor.shutdownNow(); super.onDestroy() }
}
