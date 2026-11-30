package com.example.code.repositories

import androidx.compose.runtime.mutableStateListOf
import com.example.code.model.Message
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class MessageRepository(db: FirebaseFirestore = FirebaseFirestore.getInstance()) {
    private val messagesRef = db.collection("messages")
    private val _messages = mutableStateListOf<Message>()
    private var listener: ListenerRegistration? = null

    val messages: List<Message> get() = _messages

    fun listenToReservation(reservationId: String) {
        listener?.remove()
        listener = messagesRef.whereEqualTo("reservationId", reservationId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val loaded = snapshot.documents
                    .mapNotNull { doc -> runCatching { doc.toObject(Message::class.java) }.getOrNull()?.copy(id = doc.id) }
                    .sortedBy { it.sentAt }
                _messages.clear()
                _messages.addAll(loaded)
            }
    }

    fun stopListening() {
        listener?.remove()
        listener = null
    }

    fun sendMessage(reservationId: String, senderId: String, senderName: String, text: String, onResult: (Boolean) -> Unit) {
        val doc = messagesRef.document()
        val message = Message(
            id = doc.id,
            reservationId = reservationId,
            senderId = senderId,
            senderName = senderName,
            text = text,
            sentAt = System.currentTimeMillis()
        )
        doc.set(message)
            .addOnSuccessListener { onResult(true) }
            .addOnFailureListener { onResult(false) }
    }
}
