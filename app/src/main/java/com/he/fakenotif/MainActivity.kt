package com.he.fakenotif

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import java.io.InputStream

class MainActivity : AppCompatActivity() {

    private var selectedIconUri: Uri? = null
    private lateinit var imgPreview: ImageView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etTitle = findViewById<EditText>(R.id.etTitle)
        val etBody = findViewById<EditText>(R.id.etBody)
        val etAppName = findViewById<EditText>(R.id.etAppName)
        val btnPickIcon = findViewById<Button>(R.id.btnPickIcon)
        val btnSend = findViewById<Button>(R.id.btnSend)
        imgPreview = findViewById(R.id.imgPreview)

        requestNotifPermission()

        btnPickIcon.setOnClickListener {
            val intent = android.content.Intent(android.content.Intent.ACTION_GET_CONTENT)
            intent.type = "image/*"
            startActivityForResult(intent, 100)
        }

        btnSend.setOnClickListener {
            val title = etTitle.text.toString().ifEmpty { "Notifikasi" }
            val body = etBody.text.toString().ifEmpty { "Isi notifikasi" }
            val appName = etAppName.text.toString().ifEmpty { "FakeApp" }
            sendFakeNotification(appName, title, body)
        }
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
        if (requestCode == 100 && resultCode == RESULT_OK && data != null) {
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

    private fun sendFakeNotification(appName: String, title: String, body: String) {
        val channelId = "fake_channel_$appName"
        val notifId = (System.currentTimeMillis() % 100000).toInt()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, appName, NotificationManager.IMPORTANCE_HIGH)
            manager.createNotificationChannel(channel)
        }

        var smallIcon: IconCompat = IconCompat.createWithResource(this, android.R.drawable.ic_dialog_info)

        if (selectedIconUri != null) {
            try {
                val inputStream = contentResolver.openInputStream(selectedIconUri!!)
                val rawBitmap = BitmapFactory.decodeStream(inputStream)
                val monochrome = makeMonochromeIcon(rawBitmap, 96)
                smallIcon = IconCompat.createWithBitmap(monochrome)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        val builder = NotificationCompat.Builder(this, channelId)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setSubText(appName)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            builder.setSmallIcon(smallIcon)
        } else {
            builder.setSmallIcon(android.R.drawable.ic_dialog_info)
        }

        if (ActivityCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED || Build.VERSION.SDK_INT < 33) {
            NotificationManagerCompat.from(this).notify(notifId, builder.build())
            Toast.makeText(this, "Notifikasi terkirim", Toast.LENGTH_SHORT).show()
        }
    }

    private fun makeMonochromeIcon(source: Bitmap, targetSize: Int): Bitmap {
        val output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val srcRect = Rect(0, 0, source.width, source.height)
        val dstRect = Rect(0, 0, targetSize, targetSize)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isFilterBitmap = true
        }

        canvas.drawBitmap(source, srcRect, dstRect, paint)

        val monoPaint = Paint()
        monoPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        monoPaint.color = Color.WHITE
        canvas.drawRect(dstRect, monoPaint)

        return output
    }
}
