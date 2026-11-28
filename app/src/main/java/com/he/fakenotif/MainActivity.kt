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

    private data class ShopifyRequest(
        val appName: String,
        val title: String,
        val storeName: String,
        val itemCount: Int,
        val fixedTotal: Double,
        val randomTotal: Boolean,
        val minTotal: Double,
        val maxTotal: Double,
        val count: Int,
        val delayMillis: Long
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etTitle = findViewById<EditText>(R.id.etTitle)
        val etAppName = findViewById<EditText>(R.id.etAppName)
        val etStoreName = findViewById<EditText>(R.id.etStoreName)
        val etItemCount = findViewById<EditText>(R.id.etItemCount)
        val etTotal = findViewById<EditText>(R.id.etTotal)
        val cbRandomTotal = findViewById<CheckBox>(R.id.cbRandomTotal)
        val etMinTotal = findViewById<EditText>(R.id.etMinTotal)
        val etMaxTotal = findViewById<EditText>(R.id.etMaxTotal)
        val etNotificationCount = findViewById<EditText>(R.id.etNotificationCount)
        val etDelaySeconds = findViewById<EditText>(R.id.etDelaySeconds)
        val btnPickIcon = findViewById<Button>(R.id.btnPickIcon)
        btnSend = findViewById(R.id.btnSend)
        btnStop = findViewById(R.id.btnStop)
        imgPreview = findViewById(R.id.imgPreview)
        randomRangeLayout = findViewById(R.id.randomRangeLayout)

        requestNotifPermission()

        cbRandomTotal.setOnCheckedChangeListener { _, checked ->
            randomRangeLayout.visibility = if (checked) View.VISIBLE else View.GONE
        }

        btnPickIcon.setOnClickListener {
            val intent = android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
            }
            startActivityForResult(intent, 100)
        }

        btnSend.setOnClickListener {
            val request = parseRequest(
                appName = etAppName.text.toString(),
                title = etTitle.text.toString(),
                storeName = etStoreName.text.toString(),
                itemText = etItemCount.text.toString(),
                totalText = etTotal.text.toString(),
                randomTotal = cbRandomTotal.isChecked,
                minText = etMinTotal.text.toString(),
                maxText = etMaxTotal.text.toString(),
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
        storeName: String,
        itemText: String,
        totalText: String,
        randomTotal: Boolean,
        minText: String,
        maxText: String,
        countText: String,
        delayText: String
    ): ShopifyRequest? {
        val itemCount = itemText.toIntOrNull()
        val fixedTotal = totalText.toDoubleOrNull()
        val count = countText.toIntOrNull()
        val delaySeconds = delayText.toDoubleOrNull()

        if (itemCount == null || itemCount < 1) {
            showInputError("Jumlah item harus berupa angka minimal 1")
            return null
        }
        if (fixedTotal == null || fixedTotal < 0) {
            showInputError("Total harga harus berupa angka nol atau lebih")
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

        var minTotal = fixedTotal
        var maxTotal = fixedTotal
        if (randomTotal) {
            minTotal = minText.toDoubleOrNull() ?: Double.NaN
            maxTotal = maxText.toDoubleOrNull() ?: Double.NaN
            if (!minTotal.isFinite() || !maxTotal.isFinite() || minTotal < 0 || maxTotal < minTotal) {
                showInputError("Rentang total tidak valid. Pastikan minimum dan maksimum benar")
                return null
            }
        }

        return ShopifyRequest(
            appName = appName.trim().ifEmpty { "Shopify" },
            title = title.trim().ifEmpty { "Shopify" },
            storeName = storeName.trim().ifEmpty { "EvA Co" },
            itemCount = itemCount,
            fixedTotal = fixedTotal,
            randomTotal = randomTotal,
            minTotal = minTotal,
            maxTotal = maxTotal,
            count = count,
            delayMillis = (delaySeconds * 1000).toLong()
        )
    }

    private fun startNotificationQueue(request: ShopifyRequest) {
        stopNotificationQueue()
        btnSend.isEnabled = false
        btnStop.isEnabled = true
        sendNextNotification(request, 0)
    }

    private fun sendNextNotification(request: ShopifyRequest, index: Int) {
        val total = if (request.randomTotal && request.maxTotal > request.minTotal) {
            request.minTotal + Random.nextDouble() * (request.maxTotal - request.minTotal)
        } else {
            request.fixedTotal
        }

        sendShopifyNotification(
            appName = request.appName,
            title = request.title,
            storeName = request.storeName,
            itemCount = request.itemCount,
            total = total
        )

        if (index + 1 < request.count) {
            pendingSend = Runnable { sendNextNotification(request, index + 1) }
            handler.postDelayed(pendingSend!!, request.delayMillis)
        } else {
            pendingSend = null
            btnSend.isEnabled = true
            btnStop.isEnabled = false
            Toast.makeText(this, "${request.count} notifikasi terkirim", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopNotificationQueue() {
        pendingSend?.let { handler.removeCallbacks(it) }
        pendingSend = null
        btnSend.isEnabled = true
        btnStop.isEnabled = false
    }

    private fun sendShopifyNotification(
        appName: String,
        title: String,
        storeName: String,
        itemCount: Int,
        total: Double
    ) {
        val channelId = "shopify_channel_${appName.lowercase(Locale.US).replace("[^a-z0-9]+".toRegex(), "_")}"
        val body = String.format(
            Locale.US,
            "%s has a new order for %d items totaling $%.2f from Online Store.",
            storeName,
            itemCount,
            total
        )
        val notifId = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, appName, NotificationManager.IMPORTANCE_HIGH)
            manager.createNotificationChannel(channel)
        }

        val smallIcon = loadSelectedIcon()
        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(smallIcon)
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
                if (rawBitmap != null) {
                    return IconCompat.createWithBitmap(rawBitmap)
                }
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK && data?.data != null) {
            selectedIconUri = data.data
            try {
                val inputStream: InputStream = contentResolver.openInputStream(selectedIconUri!!)!!
                val bitmap = BitmapFactory.decodeStream(inputStream)
                imgPreview.setImageBitmap(bitmap)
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
