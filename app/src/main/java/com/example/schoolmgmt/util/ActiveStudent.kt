package com.example.schoolmgmt.util

import com.google.android.gms.tasks.Tasks

/** Remembers whether a parent is logged in and which child they are looking at. */
object ActiveStudent {
    var ready = false
        private set
    var isParent = false
        private set
    var childUids: List<String> = emptyList()
        private set
    var childNames: Map<String, String> = emptyMap()
        private set
    var uid: String? = null   // the selected child (parents only)

    fun startForStudent() {
        ready = true; isParent = false; childUids = emptyList(); childNames = emptyMap(); uid = null
    }

    fun startForParent(children: List<String>) {
        ready = true; isParent = true; childUids = children; childNames = emptyMap(); uid = children.firstOrNull()
    }

    fun clear() {
        ready = false; isParent = false; childUids = emptyList(); childNames = emptyMap(); uid = null
    }

    /** Makes sure we know who is logged in (also after Android restarts the app), then calls onReady. */
    fun ensureLoaded(onReady: () -> Unit) {
        if (ready) {
            loadNames(onReady)
            return
        }
        val me = FirebaseHelper.auth.currentUser?.uid ?: return
        FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(me).get()
            .addOnSuccessListener { doc ->
                if (doc.getString("role") == "parent") {
                    val children = (doc.get("childUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                    startForParent(children)
                } else {
                    startForStudent()
                }
                loadNames(onReady)
            }
            .addOnFailureListener { onReady() }
    }

    private fun loadNames(onReady: () -> Unit) {
        if (!isParent || childNames.isNotEmpty() || childUids.isEmpty()) {
            onReady()
            return
        }
        val tasks = childUids.map {
            FirebaseHelper.firestore.collection(FirebaseHelper.COL_USERS).document(it).get()
        }
        Tasks.whenAllComplete(tasks).addOnSuccessListener {
            val names = mutableMapOf<String, String>()
            childUids.forEachIndexed { i, id ->
                val t = tasks[i]
                if (t.isSuccessful) names[id] = t.result.getString("name") ?: "Child"
            }
            childNames = names
            onReady()
        }
    }
}