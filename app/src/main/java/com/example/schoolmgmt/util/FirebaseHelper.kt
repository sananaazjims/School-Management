package com.example.schoolmgmt.util

import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseApp.getApps
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

object FirebaseHelper {

    val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    // Secondary FirebaseApp instance so Admin can create accounts
    // without getting logged out themselves
    private val secondaryApp: FirebaseApp by lazy {
        val existing = getApps(com.example.schoolmgmt.SchoolApp.appContext).firstOrNull { it.name == "Secondary" }
        existing ?: FirebaseApp.initializeApp(
            com.example.schoolmgmt.SchoolApp.appContext,
            FirebaseApp.getInstance().options,
            "Secondary"
        )
    }

    val secondaryAuth: FirebaseAuth by lazy { FirebaseAuth.getInstance(secondaryApp) }

    const val COL_EXAM_SCHEDULES = "examSchedules"
    const val COL_SUPPORT_TICKETS = "supportTickets"
    const val COL_NOTIFICATIONS = "notifications"
    const val COL_STAFF_ATTENDANCE = "staffAttendance"
    const val COL_PROMOTION_LOG = "promotionLog"
    const val COL_SYLLABUS = "syllabus"
    const val COL_QUIZZES = "quizzes"
    const val COL_SCHOOL = "school"
    const val COL_USERS = "users"
    const val COL_CLASSES = "classes"
    const val COL_NOTICES = "notices"
    const val COL_HOMEWORK = "homework"
    const val COL_LEAVE_REQUESTS = "leaveRequests"
    const val COL_TIMETABLES = "timetables"
    const val COL_FEE_STRUCTURES = "feeStructures"
    const val COL_FEE_PAYMENTS = "feePayments"
    const val COL_ATTENDANCE = "attendance"
    const val COL_MARKS = "marks"
    const val COL_CHATS = "chats"
    const val COL_CLASS_CHANNEL = "classChannel"
    const val COL_TEACHER_DIRECTORY = "teacherDirectory"
    const val COL_STUDY_MATERIALS = "studyMaterials"

    /** The student whose data is on screen: the logged-in student, or the child a parent has selected. */
    val studentUid: String?
        get() = ActiveStudent.uid ?: auth.currentUser?.uid
}