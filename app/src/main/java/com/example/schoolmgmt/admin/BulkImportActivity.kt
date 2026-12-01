package com.example.schoolmgmt.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.User
import com.example.schoolmgmt.util.FirebaseHelper

class BulkImportActivity : AppCompatActivity() {

    private data class ImportRow(val line: Int, val values: Map<String, String>, val raw: List<String>)

    private lateinit var defaultPasswordField: EditText
    private lateinit var chooseButton: Button
    private lateinit var importButton: Button
    private lateinit var shareFailedButton: Button
    private lateinit var fileInfoText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var progressText: TextView
    private lateinit var logText: TextView

    private var headerRaw: List<String> = emptyList()
    private val validRows = mutableListOf<ImportRow>()
    private val failedRaw = mutableListOf<List<String>>()
    private var created = 0
    private var failed = 0
    private var running = false
    private var defaultPassword = ""

    private val keys = listOf(
        "name", "email", "password", "classId", "rollNo", "admissionNo",
        "dob", "gender", "address", "phone", "guardianName", "guardianPhone"
    )

    private val aliases = mapOf(
        "name" to "name", "fullname" to "name", "studentname" to "name",
        "email" to "email", "emailid" to "email",
        "password" to "password",
        "classid" to "classId", "class" to "classId",
        "rollno" to "rollNo", "roll" to "rollNo", "rollnumber" to "rollNo",
        "admissionno" to "admissionNo", "admission" to "admissionNo", "admissionnumber" to "admissionNo",
        "dob" to "dob", "dateofbirth" to "dob",
        "gender" to "gender", "address" to "address",
        "phone" to "phone", "mobile" to "phone",
        "guardianname" to "guardianName", "parentname" to "guardianName",
        "guardianphone" to "guardianPhone", "parentphone" to "guardianPhone"
    )

    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readFile(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bulk_import)

        val header = findViewById<View>(R.id.headerLayout)
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            v.setPadding(v.paddingLeft, dp(20) + top, v.paddingRight, v.paddingBottom)
            insets
        }

        defaultPasswordField = findViewById(R.id.defaultPasswordField)
        chooseButton = findViewById(R.id.chooseButton)
        importButton = findViewById(R.id.importButton)
        shareFailedButton = findViewById(R.id.shareFailedButton)
        fileInfoText = findViewById(R.id.fileInfoText)
        progressBar = findViewById(R.id.progressBar)
        progressText = findViewById(R.id.progressText)
        logText = findViewById(R.id.logText)

        findViewById<TextView>(R.id.sampleHeaderText).text = SAMPLE_HEADER
        findViewById<Button>(R.id.copyHeaderButton).setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("header", SAMPLE_HEADER))
            Toast.makeText(this, "Heading row copied", Toast.LENGTH_SHORT).show()
        }

        chooseButton.setOnClickListener {
            pickFile.launch(arrayOf("text/*", "application/vnd.ms-excel", "application/octet-stream"))
        }
        importButton.setOnClickListener { confirmImport() }
        shareFailedButton.setOnClickListener { shareFailed() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (running) {
                    Toast.makeText(this@BulkImportActivity, "Import in progress, please wait", Toast.LENGTH_SHORT).show()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    // ---------------- Reading and checking the file ----------------

    private fun readFile(uri: Uri) {
        val text = try {
            contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        } catch (e: Exception) {
            null
        }
        if (text.isNullOrBlank()) {
            fileInfoText.text = "Could not read this file."
            importButton.isEnabled = false
            return
        }

        val rows = parseCsv(text, detectDelimiter(text))
        if (rows.size < 2) {
            fileInfoText.text = "The file needs a heading row and at least one student."
            importButton.isEnabled = false
            return
        }

        headerRaw = rows[0]
        val index = mutableMapOf<String, Int>()
        rows[0].forEachIndexed { i, h ->
            val key = aliases[h.lowercase().filter { it.isLetter() }]
            if (key != null && key !in index) index[key] = i
        }
        val missing = listOf("name", "email", "classId").filter { it !in index }
        if (missing.isNotEmpty()) {
            fileInfoText.text = "Missing column(s): ${missing.joinToString()}. Use the heading row shown above."
            importButton.isEnabled = false
            return
        }

        validRows.clear()
        failedRaw.clear()
        val problems = StringBuilder()
        val seenEmails = mutableSetOf<String>()
        val emailPattern = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

        for (i in 1 until rows.size) {
            val raw = rows[i]
            val values = keys.associateWith { key -> index[key]?.let { raw.getOrNull(it) } ?: "" }
            val email = values["email"].orEmpty().lowercase()
            val password = values["password"].orEmpty()

            val error = when {
                values["name"].isNullOrBlank() -> "name is empty"
                !emailPattern.matches(email) -> "invalid email"
                values["classId"].isNullOrBlank() -> "classId is empty"
                !seenEmails.add(email) -> "duplicate email in this file"
                password.isNotEmpty() && password.length < 6 -> "password is shorter than 6 characters"
                else -> null
            }

            if (error != null) {
                failedRaw.add(raw)
                problems.append("✗ Row ${i + 1}: $error\n")
            } else {
                validRows.add(ImportRow(i + 1, values + ("email" to email), raw))
            }
        }

        fileInfoText.text = "${validRows.size} students ready to import" +
                if (failedRaw.isNotEmpty()) ", ${failedRaw.size} rows have problems (listed below)" else ""
        logText.text = problems.toString()
        progressText.text = ""
        progressBar.visibility = View.GONE
        shareFailedButton.visibility = if (failedRaw.isNotEmpty()) View.VISIBLE else View.GONE
        importButton.isEnabled = validRows.isNotEmpty()
        failed = failedRaw.size
        created = 0
    }

    private fun detectDelimiter(text: String): Char {
        val first = text.removePrefix("\uFEFF").lineSequence().firstOrNull().orEmpty()
        val candidates = listOf(',', ';', '\t')
        return candidates.maxByOrNull { c -> first.count { it == c } } ?: ','
    }

    private fun parseCsv(input: String, delimiter: Char): List<List<String>> {
        val s = input.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < s.length) {
            val c = s[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < s.length && s[i + 1] == '"') {
                            cell.append('"'); i++
                        } else inQuotes = false
                    } else cell.append(c)
                }
                c == '"' -> inQuotes = true
                c == delimiter -> { row.add(cell.toString().trim()); cell.clear() }
                c == '\n' || c == '\r' -> {
                    if (c == '\r' && i + 1 < s.length && s[i + 1] == '\n') i++
                    row.add(cell.toString().trim()); cell.clear()
                    if (row.any { it.isNotEmpty() }) rows.add(row)
                    row = mutableListOf()
                }
                else -> cell.append(c)
            }
            i++
        }
        row.add(cell.toString().trim())
        if (row.any { it.isNotEmpty() }) rows.add(row)
        return rows
    }

    // ---------------- Importing ----------------

    private fun confirmImport() {
        defaultPassword = defaultPasswordField.text.toString().trim()
        val needsDefault = validRows.any { it.values["password"].isNullOrEmpty() }
        if (needsDefault && defaultPassword.length < 6) {
            Toast.makeText(this, "Enter a default password of at least 6 characters", Toast.LENGTH_LONG).show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Create ${validRows.size} student accounts?")
            .setMessage("Each student gets a login (their email and password) and a profile. This can take a few minutes. Please keep the app open.")
            .setPositiveButton("Start") { _, _ -> startImport() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun startImport() {
        running = true
        created = 0
        failed = failedRaw.size
        chooseButton.isEnabled = false
        importButton.isEnabled = false
        shareFailedButton.visibility = View.GONE
        progressBar.visibility = View.VISIBLE
        progressBar.max = validRows.size
        progressBar.progress = 0
        logText.text = logText.text.toString()
        importNext(0)
    }

    private fun importNext(index: Int) {
        if (index >= validRows.size) {
            finishImport()
            return
        }

        val row = validRows[index]
        val v = row.values
        val password = v["password"].orEmpty().ifEmpty { defaultPassword }
        progressText.text = "Importing ${index + 1} of ${validRows.size}: ${v["name"]}"
        progressBar.progress = index

        FirebaseHelper.secondaryAuth.createUserWithEmailAndPassword(v["email"].orEmpty(), password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid
                if (uid == null) {
                    recordFailure(row, "no account id returned")
                    next(index)
                    return@addOnSuccessListener
                }

                val gender = v["gender"].orEmpty().lowercase().replaceFirstChar { it.uppercase() }
                val user = User(
                    uid = uid,
                    name = v["name"].orEmpty(),
                    email = v["email"].orEmpty(),
                    role = "student",
                    classId = v["classId"].orEmpty(),
                    rollNo = v["rollNo"].orEmpty(),
                    admissionNo = v["admissionNo"].orEmpty(),
                    dob = v["dob"].orEmpty(),
                    gender = gender,
                    address = v["address"].orEmpty(),
                    phone = v["phone"].orEmpty(),
                    guardianName = v["guardianName"].orEmpty(),
                    guardianPhone = v["guardianPhone"].orEmpty()
                )

                FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(uid).set(user)
                    .addOnSuccessListener {
                        FirebaseHelper.secondaryAuth.signOut()
                        created++
                        logText.append("✓ Row ${row.line}: ${user.name}\n")
                        next(index)
                    }
                    .addOnFailureListener { e ->
                        FirebaseHelper.secondaryAuth.signOut()
                        recordFailure(row, "login created but profile failed (${e.message})")
                        next(index)
                    }
            }
            .addOnFailureListener { e ->
                val message = e.message ?: "unknown error"
                recordFailure(row, message)
                if (message.contains("too many", true) || message.contains("unusual activity", true)) {
                    // Firebase is rate-limiting us: stop and let the admin retry the rest later
                    for (i in index + 1 until validRows.size) {
                        failedRaw.add(validRows[i].raw)
                        failed++
                    }
                    logText.append("⚠ Stopped: Firebase is limiting sign-ups. Wait a few minutes, then re-import the failed rows.\n")
                    finishImport()
                } else {
                    next(index)
                }
            }
    }

    // A short pause between accounts keeps Firebase from rate-limiting us
    private fun next(index: Int) {
        Handler(Looper.getMainLooper()).postDelayed({ importNext(index + 1) }, 150)
    }

    private fun recordFailure(row: ImportRow, reason: String) {
        failed++
        failedRaw.add(row.raw)
        logText.append("✗ Row ${row.line} (${row.values["name"]}): $reason\n")
    }

    private fun finishImport() {
        running = false
        chooseButton.isEnabled = true
        progressBar.progress = progressBar.max
        progressText.text = "Done: $created created, $failed failed"
        shareFailedButton.visibility = if (failedRaw.isNotEmpty()) View.VISIBLE else View.GONE
        validRows.clear()

        AlertDialog.Builder(this)
            .setTitle("Import finished")
            .setMessage(
                "$created students created.\n$failed rows failed." +
                        "\n\nStudents can set their own password with \"Forgot password?\" on the login screen."
            )
            .setPositiveButton("OK", null)
            .show()
    }

    private fun shareFailed() {
        val sb = StringBuilder()
        sb.append(csvLine(headerRaw)).append('\n')
        for (r in failedRaw) sb.append(csvLine(r)).append('\n')

        val send = Intent(Intent.ACTION_SEND)
        send.type = "text/plain"
        send.putExtra(Intent.EXTRA_TEXT, sb.toString())
        startActivity(Intent.createChooser(send, "Share failed rows"))
    }

    private fun csvLine(fields: List<String>): String = fields.joinToString(",") { f ->
        if (f.contains(',') || f.contains('"') || f.contains('\n')) "\"" + f.replace("\"", "\"\"") + "\"" else f
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val SAMPLE_HEADER =
            "name,email,password,classId,rollNo,admissionNo,dob,gender,address,phone,guardianName,guardianPhone"
    }
}