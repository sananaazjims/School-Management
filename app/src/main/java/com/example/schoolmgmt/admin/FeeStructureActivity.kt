package com.example.schoolmgmt.admin

import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.schoolmgmt.R
import com.example.schoolmgmt.model.FeeStructure
import com.example.schoolmgmt.util.DateUtil
import com.example.schoolmgmt.util.FirebaseHelper
import com.example.schoolmgmt.util.PdfBuilders
import java.util.Calendar
import java.util.Locale

class FeeStructureActivity : AppCompatActivity() {

    private lateinit var classIdField: EditText
    private lateinit var totalFeeField: EditText
    private lateinit var dueDateField: EditText
    private lateinit var saveButton: Button
    private lateinit var structuresContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_fee_structure)

        classIdField = findViewById(R.id.classIdField)
        totalFeeField = findViewById(R.id.totalFeeField)
        dueDateField = findViewById(R.id.dueDateField)
        saveButton = findViewById(R.id.saveButton)
        structuresContainer = findViewById(R.id.structuresContainer)

        dueDateField.setOnClickListener { pickDueDate() }
        saveButton.setOnClickListener { saveStructure() }
        loadStructures()
    }

    private fun pickDueDate() {
        val c = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, y, m, d -> dueDateField.setText(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)) },
            c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun saveStructure() {
        val classId = classIdField.text.toString().trim()
        val totalFee = totalFeeField.text.toString().trim().toDoubleOrNull()

        if (classId.isEmpty() || totalFee == null) {
            Toast.makeText(this, "Enter a Class ID and a valid fee amount", Toast.LENGTH_SHORT).show()
            return
        }

        saveButton.isEnabled = false
        val structure = FeeStructure(
            classId = classId,
            totalFee = totalFee,
            dueDate = dueDateField.text.toString().trim(),
            updatedBy = FirebaseHelper.auth.currentUser?.email ?: "admin"
        )

        FirebaseHelper.firestore.collection(FirebaseHelper.COL_FEE_STRUCTURES)
            .document(classId)
            .set(structure)
            .addOnSuccessListener {
                saveButton.isEnabled = true
                Toast.makeText(this, "Fee structure saved for $classId", Toast.LENGTH_SHORT).show()
                classIdField.text.clear()
                totalFeeField.text.clear()
                dueDateField.text.clear()
                loadStructures()
            }
            .addOnFailureListener { e ->
                saveButton.isEnabled = true
                Toast.makeText(this, "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun loadStructures() {
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_FEE_STRUCTURES)
            .get()
            .addOnSuccessListener { snapshot ->
                val structures = snapshot.documents.mapNotNull { it.toObject(FeeStructure::class.java) }
                    .sortedBy { it.classId }
                render(structures)
            }
    }

    private fun render(structures: List<FeeStructure>) {
        structuresContainer.removeAllViews()
        if (structures.isEmpty()) {
            val tv = TextView(this)
            tv.text = "No fee structures set yet"
            structuresContainer.addView(tv)
            return
        }

        for (s in structures) {
            val tv = TextView(this)
            val duePart = if (s.dueDate.isNotEmpty()) "  ·  Last date ${DateUtil.pretty(s.dueDate)}" else ""
            tv.text = "Class ${s.classId}: ${PdfBuilders.money(s.totalFee)}$duePart"
            tv.textSize = 15f
            tv.setPadding(0, 12, 0, 12)
            tv.setOnClickListener {
                classIdField.setText(s.classId)
                totalFeeField.setText(s.totalFee.toString())
                dueDateField.setText(s.dueDate)
            }
            structuresContainer.addView(tv)
        }
    }
}