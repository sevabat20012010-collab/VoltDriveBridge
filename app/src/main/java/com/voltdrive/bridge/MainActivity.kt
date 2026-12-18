package com.voltdrive.bridge

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.telephony.SmsManager
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private lateinit var phoneInput: EditText
private lateinit var statusView: TextView
private lateinit var historyView: TextView
private lateinit var relayView: TextView

private var pendingCommand: String? = null

private val history = mutableListOf<String>()

companion object {
    private const val SMS_PERMISSION_REQUEST = 501
    private const val BG = 0xFF101827.toInt()
    private const val CARD = 0xFF1F2937.toInt()
    private const val GREEN = 0xFF16A34A.toInt()
    private const val BLUE = 0xFF2563EB.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val GREY = 0xFF9CA3AF.toInt()
}

override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(24, 32, 24, 24)
        setBackgroundColor(BG)
    }

    val scroll = ScrollView(this)
    scroll.addView(root)

    val title = TextView(this).apply {
        text = "⚡️ VoltDrive"
        textSize = 29f
        setTextColor(WHITE)
    }
    root.addView(title)

    val subtitle = TextView(this).apply {
        text = "BRIDGE • ПАНЕЛЬ УПРАВЛЕНИЯ"
        textSize = 13f
        setTextColor(GREY)
    }
    root.addView(subtitle)

    addSpace(root, 22)

    val scooterCard = card(root)
    scooterCard.addView(text("ВЫБРАННЫЙ СКУТЕР", 12f, GREY))
    scooterCard.addView(text("Wenbox U2", 23f, WHITE))

    phoneInput = EditText(this).apply {
        hint = "Номер SIM трекера"
        setHintTextColor(GREY)
        setTextColor(WHITE)
        setSingleLine(true)
        inputType =
            android.text.InputType.TYPE_CLASS_PHONE
    }
    scooterCard.addView(phoneInput)

    addSpace(root, 18)

    root.addView(text("СОСТОЯНИЕ РЕЛЕ", 14f, WHITE))

    val relayCard = card(root)

    relayView = text(
        "Состояние неизвестно — ожидается ответ трекера",
        15f,
        GREY
    )
    relayCard.addView(relayView)

    val relayButtons = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
    }

    val lockButton = Button(this).apply {
        text = "🔒 Блокировка"
        setOnClickListener {
            showRelayInfo()
        }
    }

    val unlockButton = Button(this).apply {
        text = "🔓 Разблокировка"
        setOnClickListener {
            showRelayInfo()
        }
    }

    relayButtons.addView(
        lockButton,
        LinearLayout.LayoutParams(0, -2, 1f)
    )
    relayButtons.addView(
        unlockButton,
        LinearLayout.LayoutParams(0, -2, 1f)
    )

    relayCard.addView(relayButtons)

    addSpace(root, 20)

    root.addView(text("ДИАГНОСТИКА", 14f, WHITE))

    val commands = listOf(
        "STATUS#",
        "WHERE#",
        "PARAM#",
        "RESET#"
    )

    for (command in commands) {
        val button = Button(this).apply {
            text = command
            textSize = 15f
            setTextColor(WHITE)
            setBackgroundColor(BLUE)

            setOnClickListener {
                sendCommand(command)
            }
        }

        root.addView(button)
    }

    addSpace(root, 18)

    root.addView(text("ПОСЛЕДНИЙ СТАТУС", 14f, WHITE))

    statusView = text("Готово к работе", 14f, GREY)
    root.addView(statusView)

    addSpace(root, 18)

    root.addView(text("ИСТОРИЯ SMS", 14f, WHITE))

    historyView = text("Отправок пока нет", 13f, GREY)
    root.addView(historyView)

    addSpace(root, 20)

    root.addView(
        text(
            "VoltDrive Bridge 0.3 • SMS-шлюз",
            11f,
            GREY
        )
    )

    setContentView(scroll)
}

private fun card(parent: LinearLayout): LinearLayout {
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(18, 16, 18, 16)
        setBackgroundColor(CARD)
    }

    val params = LinearLayout.LayoutParams(
        -1,
        -2
    )
    params.bottomMargin = 10

    parent.addView(box, params)
    return box
}

private fun text(
    value: String,
    size: Float,
    color: Int
): TextView {
    return TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        setPadding(0, 5, 0, 5)
    }
}

private fun addSpace(
    parent: LinearLayout,
    height: Int
) {
    val space = TextView(this)
    parent.addView(
        space,
        LinearLayout.LayoutParams(1, height)
    )
}

private fun showRelayInfo() {
    AlertDialog.Builder(this)
        .setTitle("Состояние реле")
        .setMessage(
            "Команды RELAY,1# и RELAY,0# " +
            "не отправляются из этой версии. " +
            "Здесь будет отображаться состояние, " +
            "полученное от трекера."
        )
        .setPositiveButton("Понятно", null)
        .show()
}

private fun sendCommand(command: String) {
    val number = phoneInput.text.toString().trim()

    if (number.isEmpty()) {
        phoneInput.error = "Введи номер SIM трекера"
        return
    }

    if (command == "RESET#") {
        AlertDialog.Builder(this)
            .setTitle("Перезагрузка трекера")
            .setMessage(
                "Связь с трекером может временно пропасть. Продолжить?"
            )
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Продолжить") { _, _ ->
                requestSmsAccess(command, number)
            }
            .show()
    } else {
        requestSmsAccess(command, number)
    }
}

private fun requestSmsAccess(
    command: String,
    number: String
) {
    pendingCommand = command

    if (
        checkSelfPermission(Manifest.permission.SEND_SMS) !=
        PackageManager.PERMISSION_GRANTED
    ) {
        requestPermissions(
            arrayOf(Manifest.permission.SEND_SMS),
            SMS_PERMISSION_REQUEST
        )
    } else {
        performSend(command, number)
    }
}

private fun performSend(
    command: String,
    number: String
) {
    try {
        @Suppress("DEPRECATION")
        val manager = SmsManager.getDefault()

        manager.sendTextMessage(
            number,
            null,
            command,
            null,
            null
        )

        statusView.text = "Запрос передан Android: $command"

        history.add(0, "$command → $number")

        historyView.text = history
            .take(10)
            .joinToString("\n")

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
            grantResults[0] ==
            PackageManager.PERMISSION_GRANTED &&
            command != null
        ) {
            performSend(
                command,
                phoneInput.text.toString().trim()
            )
        } else {
            statusView.text =
                "Разрешение на SMS не предоставлено"
        }
    }
}
}

