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
private lateinit var statusView: TextView
private var pendingCommand: String? = null

companion object {
    private const val SMS_PERMISSION_REQUEST = 501
}

override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    val layout = LinearLayout(this)
    layout.orientation = LinearLayout.VERTICAL
    layout.setPadding(32, 40, 32, 24)
    layout.gravity = Gravity.TOP

    val heading = TextView(this)
    heading.text = "VoltDrive Bridge"
    heading.textSize = 26f
    layout.addView(heading)

    val subtitle = TextView(this)
    subtitle.text = "SMS-шлюз • диагностические команды"
    subtitle.textSize = 15f
    layout.addView(subtitle)

    phoneInput = EditText(this)
    phoneInput.hint = "Номер SIM трекера, например +7..."
    phoneInput.inputType = android.text.InputType.TYPE_CLASS_PHONE
    layout.addView(phoneInput)

    val commands = listOf("STATUS#", "WHERE#", "PARAM#")

    for (command in commands) {
        val button = Button(this)
        button.text = "Отправить $command"
        button.setOnClickListener {
            sendCommand(command)
        }
        layout.addView(button)
    }

    statusView = TextView(this)
    statusView.text = "Готово к отправке"
    statusView.textSize = 14f
    layout.addView(statusView)

    val note = TextView(this)
    note.text = "Статус означает принятие запроса Android, а не подтверждение доставки SMS."
    note.textSize = 12f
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

    if (checkSelfPermission(Manifest.permission.SEND_SMS)
        != PackageManager.PERMISSION_GRANTED
    ) {
        requestPermissions(
            arrayOf(Manifest.permission.SEND_SMS),
            SMS_PERMISSION_REQUEST
        )
    } else {
        performSend(command, number)
    }
}

private fun performSend(command: String, number: String) {
    try {
        @Suppress("DEPRECATION")
        val smsManager = SmsManager.getDefault()

        smsManager.sendTextMessage(
            number,
            null,
            command,
            null,
            null
        )

        statusView.text = "Android принял запрос: $command"
        Toast.makeText(
            this,
            "Запрос передан Android",
            Toast.LENGTH_SHORT
        ).show()

    } catch (e: Exception) {
        statusView.text = "Ошибка: ${e.message}"
    }
}

override fun onRequestPermissionsResult(
    requestCode: Int,
    permissions: Array<out String>,
    grantResults: IntArray
) {
    super.onRequestPermissionsResult(
        requestCode,
        permissions,
        grantResults
    )

    if (requestCode == SMS_PERMISSION_REQUEST) {
        val command = pendingCommand

        if (
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED &&
            command != null
        ) {
            performSend(command, phoneInput.text.toString().trim())
        } else {
            statusView.text = "Разрешение на SMS не предоставлено"
        }
    }
}
}
