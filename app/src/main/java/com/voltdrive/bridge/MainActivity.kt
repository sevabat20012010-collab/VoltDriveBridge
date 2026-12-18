package com.voltdrive.bridge

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.telephony.SmsManager
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var phoneInput: EditText
    private lateinit var status: TextView
    private var pendingCommand: String? = null
    private val requestSmsPermission = 501

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 40, 32, 24)
            gravity = Gravity.TOP
        }

        val heading = TextView(this).apply {
            text = "VoltDrive Bridge"
            textSize = 26f
        }
        layout.addView(heading)

        val hint = TextView(this).apply {
            text = "SMS-шлюз • диагностические команды"
            textSize = 15f
            setPadding(0, 8, 0, 24)
        }
        layout.addView(hint)

        phoneInput = EditText(this).apply {
            hint = "Номер SIM трекера, например +7..."
            inputType = android.text.InputType.TYPE_CLASS_PHONE
        }
        layout.addView(phoneInput)

        listOf("STATUS#", "WHERE#", "PARAM#").forEach { command ->
            val button = Button(this).apply {
                text = "Отправить $command"
                setOnClickListener { sendCommand(command) }
            }
            layout.addView(button)
        }

        status = TextView(this).apply {
            text = "Готово к отправке"
            textSize = 14f
            setPadding(0, 20, 0, 0)
        }
        layout.addView(status)

        val note = TextView(this).apply {
            text = "Отправка доступна только для диагностических запросов. Статус означает принятие запроса Android, а не подтверждение доставки SMS."
            textSize = 12f
            setPadding(0, 20, 0, 0)
        }
        layout.addView(note)

        setContentView(layout)
    }

    private fun sendCommand(command: String) {
        val number = phoneInput.text.toString().trim()
        if (number.isEmpty()) {
            phoneInput.error = "Укажи номер SIM трекера"
            return
        }
        pendingCommand = command
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.SEND_SMS), requestSmsPermission)
        } else {
            performSend(command, number)
        }
    }

    private fun performSend(command: String, number: String) {
        try {
            @Suppress("DEPRECATION")
            val manager = SmsManager.getDefault()
            manager.sendTextMessage(number, null, command, null, null)
            status.text = "Android принял запрос на отправку: $command"
            Toast.makeText(this, "Запрос передан Android", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            status.text = "Ошибка отправки: ${e.message ?: "неизвестная ошибка"}"
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == requestSmsPermission) {
            val command = pendingCommand
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED && command != null) {
                performSend(command, phoneInput.text.toString().trim())
            } else {
                status.text = "Разрешение на отправку SMS не предоставлено"
            }
        }
    }
}
