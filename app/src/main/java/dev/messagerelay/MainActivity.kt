package dev.messagerelay

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var endpoint: EditText
    private lateinit var http: Switch
    private lateinit var auto: Switch
    private lateinit var status: TextView
    private lateinit var test: Button
    private lateinit var toggle: Button
    private lateinit var permissionButton: Button
    private lateinit var stateLabel: TextView
    private lateinit var queueLabel: TextView
    private lateinit var permissionLabel: TextView
    private var lastEnabled: Boolean? = null
    private var lastGranted: Boolean? = null
    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() { updateStatus(); handler.postDelayed(this, 1000) }
    }
    private val ink = Color.rgb(25, 45, 48)
    private val muted = Color.rgb(77, 99, 102)
    private val accent = Color.rgb(23, 107, 99)
    private val pale = Color.rgb(232, 242, 240)
    private val line = Color.rgb(213, 225, 222)
    private val canvas = Color.rgb(241, 245, 244)
    private val danger = Color.rgb(153, 55, 55)
    private fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
    private fun permitted() = checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
    private fun shape(color: Int, radius: Int, border: Int? = null) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
        if (border != null) setStroke(dp(1), border)
    }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun add(parent: LinearLayout, view: View, top: Int = 0) {
        parent.addView(view, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(top) })
    }
    private fun label(value: String, size: Float, color: Int = ink, bold: Boolean = false) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color)
        gravity = Gravity.START; setLineSpacing(dp(2).toFloat(), 1f)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    private fun card(root: LinearLayout, title: String, subtitle: String): LinearLayout = column().apply {
        background = shape(Color.WHITE, 20, line)
        setPadding(dp(18), dp(18), dp(18), dp(18))
        add(this, label(title, 19f, ink, true))
        add(this, label(subtitle, 13f, muted), 5)
        add(root, this, 14)
    }
    private fun styleButton(b: Button, primary: Boolean = false, destructive: Boolean = false) {
        val bg = if (primary) accent else if (destructive) Color.rgb(255, 247, 247) else pale
        val fg = if (primary) Color.WHITE else if (destructive) danger else accent
        b.setTextColor(ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()), intArrayOf(muted, fg)))
        b.background = RippleDrawable(ColorStateList.valueOf(0x22000000), shape(bg, 12), shape(Color.WHITE, 12))
    }
    private fun action(parent: LinearLayout, value: String, primary: Boolean = false, destructive: Boolean = false, click: () -> Unit): Button = Button(this).apply {
        text = value; textSize = 14f; isAllCaps = false; minHeight = dp(50)
        setPadding(dp(12), dp(10), dp(12), dp(10)); elevation = 0f; stateListAnimator = null
        styleButton(this, primary, destructive); setOnClickListener { click() }; add(parent, this, 10)
    }
    private fun setting(parent: LinearLayout, title: String, description: String): Switch = Switch(this).apply {
        text = title; textSize = 15f; setTextColor(ink); minHeight = dp(48); gravity = Gravity.CENTER_VERTICAL
        switchMinWidth = dp(48); switchPadding = dp(12)
        add(parent, this, 12); add(parent, label(description, 12f, muted), 0)
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val root = object : LinearLayout(this) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val available = View.MeasureSpec.getSize(widthMeasureSpec)
                val width = minOf(available, dp(620))
                super.onMeasure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), heightMeasureSpec)
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            isFocusableInTouchMode = true
            descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS
        }
        val frame = FrameLayout(this).apply {
            addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true; setBackgroundColor(canvas); clipToPadding = false
            addView(frame, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        setContentView(scroll)
        if (android.os.Build.VERSION.SDK_INT >= 35) {
            scroll.setOnApplyWindowInsetsListener { v, insets ->
                val b = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
                v.setPadding(b.left, b.top, b.right, b.bottom); insets
            }
            scroll.requestApplyInsets()
        }
        val hero = column().apply {
            background = shape(Color.rgb(20, 67, 65), 24)
            setPadding(dp(20), dp(22), dp(20), dp(20))
        }
        add(root, hero)
        add(hero, label(getString(R.string.app_name), 14f, Color.rgb(171, 224, 214), true))
        add(hero, label("مدیریت پیامک بانکی", 25f, Color.WHITE, true), 8)
        add(hero, label("ارسال خودکار پیامک‌های تراکنشی", 14f, Color.rgb(207, 232, 226)), 5)
        stateLabel = label("", 15f, Color.WHITE, true).apply {
            background = shape(Color.rgb(35, 91, 87), 12); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        add(hero, stateLabel, 18)
        val overview = card(root, "وضعیت ارسال", "نمای کلی سرویس و صف پیام‌ها")
        queueLabel = label("", 29f, accent, true)
        add(overview, queueLabel, 12)
        add(overview, label("پیام در انتظار ارسال", 13f, muted))
        status = label("", 13f, ink).apply {
            background = shape(pale, 12); setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        add(overview, status, 12)
        val server = card(root, "تنظیمات سرور", "مقصد دریافت پیامک‌ها و بررسی اتصال")
        add(server, label("آدرس کامل سرور", 14f, ink, true), 16)
        endpoint = EditText(this).apply {
            hint = "https://example.com/v1/messages"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            layoutDirection = View.LAYOUT_DIRECTION_LTR; textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.LEFT or Gravity.CENTER_VERTICAL
            setSingleLine(true); textSize = 14f; setTextColor(ink); setHintTextColor(muted)
            minHeight = dp(52); setPadding(dp(12), dp(12), dp(12), dp(12)); background = shape(Color.WHITE, 12, line)
        }
        add(server, endpoint, 8)
        http = setting(server, "اجازه اتصال HTTP", "فقط برای سرور آزمایشی در محیط توسعه")
        action(server, "ذخیره تنظیمات", primary = true) { if (saveSettings() != null) { if (RelayStore.count(this) > 0) Scheduler.schedule(this); toast("تنظیمات ذخیره شد.") } }
        test = action(server, "تست اتصال به سرور") { testServer() }
        val service = card(root, "دریافت خودکار", "پیامک تراکنشی از هر فرستنده؛ بدون انتقال پیام‌های ورود و احراز هویت")
        permissionLabel = label("", 14f, muted, true)
        add(service, permissionLabel, 14)
        permissionButton = action(service, "درخواست مجوز دریافت SMS") { if (!permitted()) requestPermissions(arrayOf(Manifest.permission.RECEIVE_SMS), 11) else toast("مجوز فعال است.") }
        auto = setting(service, "شروع خودکار پس از روشن‌شدن گوشی", "برای اعمال تغییر، تنظیمات را ذخیره کنید.")
        toggle = action(service, "فعال‌سازی ارسال خودکار", primary = true) { toggleRelay() }
        val tools = card(root, "مدیریت صف", "کنترل پیام‌های ارسال‌نشده")
        action(tools, "تلاش مجدد صف") { if (RelayStore.count(this) > 0 && Scheduler.schedule(this)) toast("صف زمان‌بندی شد.") else toast("صف خالی است یا ارسال غیرفعال است.") }
        action(tools, "پاک کردن صف", destructive = true) {
            AlertDialog.Builder(this).setMessage("پیام‌های ارسال‌نشده حذف شوند؟")
                .setNegativeButton("انصراف", null).setPositiveButton("حذف") { _, _ ->
                    Scheduler.cancel(this); RelayStore.clear(this); updateStatus()
                }.show()
        }
        add(root, label("تراکنش · 0.2.3-dev", 12f, muted).apply { gravity = Gravity.CENTER }, 20)
        val s = RelayStore.settings(this)
        endpoint.setText(s.endpoint); http.isChecked = s.allowHttp; auto.isChecked = s.autoStart
        // Do not let the server input take focus and pull the scroll position on launch.
        root.requestFocus()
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
    private fun TextView.updateText(value: String) {
        if (text.toString() != value) text = value
    }
    private fun updateStatus() {
        val enabled = RelayStore.settings(this).enabled
        val granted = permitted()
        val active = enabled && granted
        val count = RelayStore.count(this)
        // Avoid requesting layout/focus every second for unchanged status values.
        if (lastEnabled != enabled) {
            toggle.updateText(if (enabled) "توقف ارسال خودکار" else "فعال‌سازی ارسال خودکار")
            styleButton(toggle, primary = !enabled, destructive = enabled)
            lastEnabled = enabled
        }
        stateLabel.updateText(if (active) "●  ارسال خودکار فعال است" else "○  ارسال خودکار غیرفعال است")
        queueLabel.updateText(java.text.NumberFormat.getIntegerInstance(java.util.Locale("fa")).format(count))
        if (lastGranted != granted) {
            permissionLabel.updateText(if (granted) "مجوز دریافت پیامک داده شده است" else "مجوز دریافت پیامک لازم است")
            permissionLabel.setTextColor(if (granted) accent else danger)
            permissionButton.updateText(if (granted) "مجوز فعال است" else "درخواست مجوز دریافت SMS")
            permissionButton.isEnabled = !granted
            lastGranted = granted
        }
        status.updateText(RelayStore.status(this))
    }
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    override fun onResume() { super.onResume(); handler.post(refresh) }
    override fun onPause() { handler.removeCallbacks(refresh); super.onPause() }
    override fun onDestroy() { executor.shutdownNow(); super.onDestroy() }
}
