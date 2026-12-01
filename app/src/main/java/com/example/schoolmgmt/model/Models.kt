package com.example.schoolmgmt.model

data class User(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "",
    val classId: String = "",
    val classTeacher: Boolean = false,
    val teachingAssignments: List<Map<String, String>> = emptyList(),

    // Student-only fields
    val rollNo: String = "",
    val admissionNo: String = "",
    val dob: String = "",
    val gender: String = "",
    val guardianName: String = "",
    val guardianPhone: String = "",

    // Teacher-only fields
    val employeeId: String = "",
    val qualification: String = "",
    val dateOfJoining: String = "",

    // Shared by both
    val address: String = "",
    val phone: String = "" ,
    val feePaid: Double = 0.0   // total paid so far; kept in sync for the Reports screen
)
data class LeaveRequest(
    val requestId: String = "",
    val requesterUid: String = "",
    val requesterName: String = "",
    val requesterRole: String = "",   // "teacher" | "student"
    val classId: String = "",         // set for students, empty for teachers
    val extraInfo: String = "",       // teacher: "Class Teacher of 5A" or "Teaches: 5A:English, 6B:Maths"
    val reason: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val status: String = "pending",
    val timestamp: Long = System.currentTimeMillis()
)
data class ChatSummary(
    val chatId: String = "",
    val teacherUid: String = "",
    val teacherName: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val classId: String = "",
    val lastMessage: String = "",
    val lastSenderRole: String = "",   // teacher | parent | student
    val lastTimestamp: Long = 0L,
    val teacherUnread: Long = 0L,
    val studentUnread: Long = 0L       // shared by the student and their parents
)

data class ChatMessage(
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = "",
    val text: String = "",
    val timestamp: Long = 0L
)

data class ClassPost(
    val postId: String = "",
    val classId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val timestamp: Long = 0L
)
data class StudyMaterial(
    val materialId: String = "",
    val classId: String = "",
    val subject: String = "",
    val title: String = "",
    val description: String = "",
    val url: String = "",
    val postedBy: String = "",
    val teacherUid: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class AppNotification(
    val notificationId: String = "",
    val type: String = "leave_request",
    val title: String = "",
    val message: String = "",
    val audience: String = "",   // "admin" | "classTeacher"
    val classId: String = "",    // used when audience is "classTeacher"
    val seen: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
data class FeeStructure(
    val classId: String = "",
    val totalFee: Double = 0.0,
    val dueDate: String = "",        // last date to pay, YYYY-MM-DD
    val updatedBy: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class FeePayment(
    val paymentId: String = "",
    val studentId: String = "",
    val amount: Double = 0.0,
    val date: String = "",
    val note: String = "",
    val recordedBy: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
data class Timetable(
    val classId: String = "",
    val days: Map<String, String> = emptyMap(), // "Monday" -> "9-10 English, 10-11 Maths"
    val updatedBy: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
data class Homework(
    val homeworkId: String = "",
    val classId: String = "",
    val subject: String = "",
    val title: String = "",
    val description: String = "",
    val postedBy: String = "",
    val teacherUid: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class SchoolClass(
    val classId: String = "",
    val name: String = "",
    val section: String = ""
)

data class Notice(
    val noticeId: String = "",
    val title: String = "",
    val message: String = "",
    val postedBy: String = "",
    val audience: String = "all",   // "student" | "teacher" | "all"
    val timestamp: Long = System.currentTimeMillis()
)

data class AttendanceRecord(
    val studentId: String = "",
    val studentName: String = "",
    val status: String = "present" // "present" | "absent"
)
data class Mark(
    val studentId: String = "",
    val subject: String = "",
    val examType: String = "",
    val score: Double = 0.0,
    val maxScore: Double = 100.0,   // new: marks are out of this (old marks default to 100)
    val timestamp: Long = System.currentTimeMillis()
)

data class ExamEntry(
    val subject: String = "",
    val date: String = "",    // YYYY-MM-DD
    val time: String = ""     // e.g. 9:00-12:00
)
data class SupportTicket(
    val ticketId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val classId: String = "",
    val subject: String = "",
    val message: String = "",
    val status: String = "open",   // "open" | "resolved"
    val reply: String = "",
    val repliedAt: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)
data class ExamSchedule(
    val classId: String = "",
    val examName: String = "",
    val instructions: String = "",
    val exams: List<ExamEntry> = emptyList(),
    val updatedBy: String = "",
    val timestamp: Long = System.currentTimeMillis()
)