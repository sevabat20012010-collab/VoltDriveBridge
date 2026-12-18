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
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    data class Contact(
    val name: String,
    val phone: String
)

private lateinit var phoneInput: EditText
private lateinit var statusView: TextView
private lateinit var historyView: TextView
private lateinit var spinner: Spinner

private val contacts = mutableListOf<Contact>()
private val history = mutableListOf<String>()

private val prefs by lazy {
    getSharedPreferences("voltdrive_data", MODE_PRIVATE)
}

private var pendingCommand: String? = null

companion object {
    private const val SMS_PERMISSION_REQUEST = 501
    private const val BG = 0xFF101827.toInt()
    private const val CARD = 0xFF1F2937.toInt()
    private const val BLUE = 0xFF2563EB.toInt()
    private const val GREEN = 0xFF16A34A.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val GREY = 0xFF9CA3AF.toInt()
}

override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    loadContacts()

    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(24, 32, 24, 24)
        setBackgroundColor(BG)
    }

    val scroll = ScrollView(this)
    scroll.addView(root)

    root.addView(text("⚡️ VoltDrive", 29f, WHITE))
    root.addView(text("BRIDGE • ПАНЕЛЬ УПРАВЛЕНИЯ", 13f, GREY))

    addSpace(root, 18)

    root.addView(text("ТЕЛЕФОННАЯ КНИГА", 14f, WHITE))

    spinner = Spinner(this)
    root.addView(spinner)

    val contactButtons = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
    }

    contactButtons.addView(
        makeButton("Добавить") { showContactDialog() },
        LinearLayout.LayoutParams(0, -2, 1f)
    )

    contactButtons.addView(
        makeButton("Изменить") { editSelectedContact() },
        LinearLayout.LayoutParams(0, -2, 1f)
    )

    contactButtons.addView(
        makeButton("Удалить") { deleteSelectedContact() },
        LinearLayout.LayoutParams(0, -2, 1f)
    )

    root.addView(contactButtons)

    phoneInput = EditText(this).apply {
        hint = "Номер SIM трекера"
        setHintTextColor(GREY)
        setTextColor(WHITE)
        setSingleLine(true)
        inputType =
            android.text.InputType.TYPE_CLASS_PHONE
    }
    root.addView(phoneInput)

    updateSpinner()

    addSpace(root, 20)

    root.addView(text("УПРАВЛЕНИЕ ФАРОЙ", 15f, WHITE))

    val lightCard = card(root)

    lightCard.addView(
        makeButton("💡 ВКЛЮЧИТЬ ФАРУ") {
            sendCommand("RELAY,0#")
        }
    )

    lightCard.addView(
        makeButton("Выключить фару") {
            sendCommand("RELAY,1#")
        }
    )

    addSpace(root, 18)

    root.addView(text("ДИАГНОСТИКА", 15f, WHITE))

    val commands = listOf(
        "STATUS#",
        "WHERE#",
        "PARAM#"
    )

    for (command in commands) {
        root.addView(
            makeButton(command) {
                sendCommand(command)
            }
        )
    }

    root.addView(
        makeButton("RESET#") {
            confirmReset()
        }
    )

    addSpace(root, 18)

    root.addView(text("СТАТУС", 14f, WHITE))

    statusView = text("Готово к работе", 14f, GREY)
    root.addView(statusView)

    addSpace(root, 12)

    root.addView(text("ИСТОРИЯ SMS", 14f, WHITE))

    historyView = text("Отправок пока нет", 13f, GREY)
    root.addView(historyView)

    root.addView(
        text(
            "VoltDrive Bridge 0.4",
            11f,
            GREY
        )
    )

    setContentView(scroll)
}

private fun card(parent: LinearLayout): LinearLayout {
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(14, 12, 14, 12)
        setBackgroundColor(CARD)
    }

    parent.addView(
        box,
        LinearLayout.LayoutParams(-1, -2)
    )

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
        setPadding(0, 6, 0, 6)
    }
}

private fun makeButton(
    label: String,
    action: () -> Unit
): Button {
    return Button(this).apply {
        text = label
        setTextColor(WHITE)
        setBackgroundColor(BLUE)
        setOnClickListener { action() }
    }
}

private fun addSpace(
    parent: LinearLayout,
    height: Int
) {
    parent.addView(
        TextView(this),
        LinearLayout.LayoutParams(1, height)
    )
}

private fun loadContacts() {
    contacts.clear()

    val saved = prefs.getString("contacts", "[]") ?: "[]"

    try {
        val array = JSONArray(saved)

        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)

            contacts.add(
                Contact(
                    item.getString("name"),
                    item.getString("phone")
                )
            )
        }
    } catch (_: Exception) {
        contacts.clear()
    }
}

private fun saveContacts() {
    val array = JSONArray()

    contacts.forEach { contact ->
        val item = JSONObject()
        item.put("name", contact.name)
        item.put("phone", contact.phone)
        array.put(item)
    }

    prefs.edit()
        .putString("contacts", array.toString())
        .apply()

    updateSpinner()
}

private fun updateSpinner() {
    val labels = if (contacts.isEmpty()) {
        listOf("Нет сохранённых номеров")
    } else {
        contacts.map {
            "${it.name} — ${it.phone}"
        }
    }

    val adapter = ArrayAdapter(
        this,
        android.R.layout.simple_spinner_item,
        labels
    )

    adapter.setDropDownViewResource(
        android.R.layout.simple_spinner_dropdown_item
    )

    spinner.adapter = adapter

    spinner.onItemSelectedListener =
        object : android.widget.AdapterView.OnItemSelectedListener {

            override fun onNothingSelected(
                parent: android.widget.AdapterView<*>?
            ) {}

            override fun onItemSelected(
                parent: android.widget.AdapterView<*>?,
                view: android.view.View?,
                position: Int,
                id: Long
            ) {
                if (position < contacts.size) {
                    phoneInput.setText(
                        contacts[position].phone
                    )
                }
            }
        }
}

private fun showContactDialog(
    existing: Contact? = null
) {
    val form = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(24, 8, 24, 0)
    }

    val nameInput = EditText(this).apply {
        hint = "Имя скутера"
        setText(existing?.name ?: "")
    }

    val numberInput = EditText(this).apply {
        hint = "Номер SIM"
        setText(existing?.phone ?: "")
        inputType =
            android.text.InputType.TYPE_CLASS_PHONE
    }

    form.addView(nameInput)
    form.addView(numberInput)

    AlertDialog.Builder(this)
        .setTitle(
            if (existing == null) {
                "Новый скутер"
            } else {
                "Изменить запись"
            }
        )
        .setView(form)
        .setNegativeButton("Отмена", null)
        .setPositiveButton("Сохранить") { _, _ ->

            val name = nameInput.text.toString().trim()
            val number = numberInput.text.toString().trim()

            if (name.isEmpty() || number.isEmpty()) {
                Toast.makeText(
                    this,
                    "Заполни имя и номер",
                    Toast.LENGTH_SHORT
                ).show()
                return@setPositiveButton
            }

            if (existing != null) {
                val index = contacts.indexOf(existing)
                if (index >= 0) {
                    contacts[index] = Contact(name, number)
}
            } else {
                contacts.add(Contact(name, number))
            }

            saveContacts()
        }
        .show()
}

private fun editSelectedContact() {
    val position = spinner.selectedItemPosition

    if (position !in contacts.indices) {
        return
    }

    showContactDialog(contacts[position])
}

private fun deleteSelectedContact() {
    val position = spinner.selectedItemPosition

    if (position !in contacts.indices) {
        return
    }

    AlertDialog.Builder(this)
        .setTitle("Удалить запись?")
        .setMessage(contacts[position].name)
        .setNegativeButton("Отмена", null)
        .setPositiveButton("Удалить") { _, _ ->
            contacts.removeAt(position)
            saveContacts()
            phoneInput.setText("")
        }
        .show()
}

private fun confirmReset() {
    AlertDialog.Builder(this)
        .setTitle("Перезагрузка трекера")
        .setMessage(
            "Связь с трекером может временно пропасть. Продолжить?"
        )
        .setNegativeButton("Отмена", null)
        .setPositiveButton("Продолжить") { _, _ ->
            sendCommand("RESET#")
        }
        .show()
}

private fun sendCommand(command: String) {
    val number = phoneInput.text.toString().trim()

    if (number.isEmpty()) {
        phoneInput.error = "Выбери скутер или введи номер"
        return
    }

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

        statusView.text =
            "Android принял запрос: $command"

        history.add(
            0,
            "$command → $number"
        )

        historyView.text = history
            .take(15)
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
