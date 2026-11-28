package com.he.fakenotif

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import java.io.InputStream
import java.util.Locale
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private var selectedIconUri: Uri? = null
    private lateinit var imgPreview: ImageView
    private lateinit var randomRangeLayout: LinearLayout
    private lateinit var btnSend: Button
    private lateinit var btnStop: Button
    private val handler = Handler(Looper.getMainLooper())
    private var pendingSend: Runnable? = null

    private data class DemoRequest(
        val appName: String,
        val title: String,
        val customMessage: String?,
        val fixedAmount: Double,
        val randomAmount: Boolean,
        val minAmount: Double,
        val maxAmount: Double,
        val count: Int,
        val delayMillis: Long
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etAppName = findViewById<EditText>(R.id.etAppName)
        val etTitle = findViewById<EditText>(R.id.etTitle)
        val rgMessageMode = findViewById<RadioGroup>(R.id.rgMessageMode)
        val etCustomMessage = findViewById<EditText>(R.id.etCustomMessage)
        val etAmount = findViewById<EditText>(R.id.etAmount)
        val cbRandomAmount = findViewById<CheckBox>(R.id.cbRandomAmount)
        val etMinAmount = findViewById<EditText>(R.id.etMinAmount)
        val etMaxAmount = findViewById<EditText>(R.id.etMaxAmount)
        val etNotificationCount = findViewById<EditText>(R.id.etNotificationCount)
        val etDelaySeconds = findViewById<EditText>(R.id.etDelaySeconds)
        val btnPickIcon = findViewById<Button>(R.id.btnPickIcon)
        btnSend = findViewById(R.id.btnSend)
        btnStop = findViewById(R.id.btnStop)
        imgPreview = findViewById(R.id.imgPreview)
        randomRangeLayout = findViewById(R.id.randomRangeLayout)

        requestNotifPermission()

        rgMessageMode.setOnCheckedChangeListener { _, checkedId ->
            etCustomMessage.visibility = if (checkedId == R.id.rbCustomMessage) View.VISIBLE else View.GONE
        }

        cbRandomAmount.setOnCheckedChangeListener { _, checked ->
            randomRangeLayout.visibility = if (checked) View.VISIBLE else View.GONE
        }

        btnPickIcon.setOnClickListener {
            val intent = android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
            }
            startActivityForResult(intent, 100)
        }

        btnSend.setOnClickListener {
            val customMessage = if (rgMessageMode.checkedRadioButtonId == R.id.rbCustomMessage) {
                etCustomMessage.text.toString()
            } else {
                null
            }
            val request = parseRequest(
                appName = etAppName.text.toString(),
                title = etTitle.text.toString(),
                customMessage = customMessage,
                amountText = etAmount.text.toString(),
                randomAmount = cbRandomAmount.isChecked,
                minText = etMinAmount.text.toString(),
                maxText = etMaxAmount.text.toString(),
                countText = etNotificationCount.text.toString(),
                delayText = etDelaySeconds.text.toString()
            ) ?: return@setOnClickListener
            startNotificationQueue(request)
        }

        btnStop.setOnClickListener {
            stopNotificationQueue()
            Toast.makeText(this, "Pengiriman dihentikan", Toast.LENGTH_SHORT).show()
        }
    }

    private fun parseRequest(
        appName: String,
        title: String,
        customMessage: String?,
        amountText: String,
        randomAmount: Boolean,
        minText: String,
        maxText: String,
        countText: String,
        delayText: String
    ): DemoRequest? {
        val fixedAmount = amountText.toDoubleOrNull()
        val count = countText.toIntOrNull()
        val delaySeconds = delayText.toDoubleOrNull()

        if (customMessage != null && customMessage.trim().isEmpty()) {
            showInputError("Pesan custom demo tidak boleh kosong")
            return null
        }
        if (fixedAmount == null || fixedAmount < 0) {
            showInputError("Nominal harus berupa angka nol atau lebih")
            return null
        }
        if (count == null || count < 1) {
            showInputError("Jumlah notifikasi harus minimal 1")
            return null
        }
        if (delaySeconds == null || delaySeconds < 0) {
            showInputError("Jeda harus berupa angka nol atau lebih")
            return null
        }

        var minAmount = fixedAmount
        var maxAmount = fixedAmount
        if (randomAmount) {
            minAmount = minText.toDoubleOrNull() ?: Double.NaN
            maxAmount = maxText.toDoubleOrNull() ?: Double.NaN
            if (!minAmount.isFinite() || !maxAmount.isFinite() || minAmount < 0 || maxAmount < minAmount) {
                showInputError("Rentang nominal tidak valid")
                return null
            }
        }

        return DemoRequest(
            appName = "${appName.trim().ifEmpty { "Bank Notification Demo" }} [DEMO]",
            title = "[DEMO] ${title.trim().removePrefix("[DEMO] ").ifEmpty { "Transfer Masuk" }}",
            customMessage = customMessage?.trim(),
            fixedAmount = fixedAmount,
            randomAmount = randomAmount,
            minAmount = minAmount,
            maxAmount = maxAmount,
            count = count,
            delayMillis = (delaySeconds * 1000).toLong()
        )
    }

    private fun startNotificationQueue(request: DemoRequest) {
        stopNotificationQueue()
        btnSend.isEnabled = false
        btnStop.isEnabled = true
        sendNextNotification(request, 0)
    }

    private fun sendNextNotification(request: DemoRequest, index: Int) {
        val amount = if (request.randomAmount && request.maxAmount > request.minAmount) {
            request.minAmount + Random.nextDouble() * (request.maxAmount - request.minAmount)
        } else {
            request.fixedAmount
        }

        sendDemoNotification(request.appName, request.title, request.customMessage, amount)

        if (index + 1 < request.count) {
            pendingSend = Runnable { sendNextNotification(request, index + 1) }
            handler.postDelayed(pendingSend!!, request.delayMillis)
        } else {
            pendingSend = null
            btnSend.isEnabled = true
            btnStop.isEnabled = false
            Toast.makeText(this, "${request.count} notifikasi DEMO terkirim", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopNotificationQueue() {
        pendingSend?.let { handler.removeCallbacks(it) }
        pendingSend = null
        if (::btnSend.isInitialized) btnSend.isEnabled = true
        if (::btnStop.isInitialized) btnStop.isEnabled = false
    }

    private fun sendDemoNotification(
        appName: String,
        title: String,
        customMessage: String?,
        amount: Double
    ) {
        val channelId = "demo_transfer_channel"
        val amountText = String.format(Locale.US, "Rp %,.2f", amount)
        val body = if (customMessage != null) {
            "[DEMO] ${customMessage.removePrefix("[DEMO] ")}"
        } else {
            "[DEMO] Simulasi dana masuk melalui layanan transfer sebesar $amountText"
        }
        val notifId = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Bank Notification Demo", NotificationManager.IMPORTANCE_HIGH)
            manager.createNotificationChannel(channel)
        }

        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(loadSelectedIcon())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setSubText(appName)

        if (ActivityCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED || Build.VERSION.SDK_INT < 33) {
            NotificationManagerCompat.from(this).notify(notifId, builder.build())
        }
    }

    private fun loadSelectedIcon(): IconCompat {
        if (selectedIconUri != null) {
            try {
                val inputStream = contentResolver.openInputStream(selectedIconUri!!)
                val rawBitmap = BitmapFactory.decodeStream(inputStream)
                if (rawBitmap != null) return IconCompat.createWithBitmap(rawBitmap)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return IconCompat.createWithResource(this, R.drawable.ic_launcher)
    }

    private fun showInputError(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun requestNotifPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK && data?.data != null) {
            selectedIconUri = data.data
            try {
                val inputStream: InputStream = contentResolver.openInputStream(selectedIconUri!!)!!
                imgPreview.setImageBitmap(BitmapFactory.decodeStream(inputStream))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onDestroy() {
        stopNotificationQueue()
        super.onDestroy()
    }
}
