package com.example.a214083_zhaoxinyu_drnorizal_project2

import com.google.firebase.firestore.FirebaseFirestore

// Firestore 云端共享学习卡片模型（字段必须带默认值）
data class CommunityCard(
    val id: String = "",
    val title: String = "",
    val subject: String = "",
    val hours: Int = 1,
    val notes: String = "",
    val author: String = "Zhao Xinyu"
)

class CloudRepository {
    private val collection = FirebaseFirestore.getInstance().collection("community_cards")

    // 上传卡片到 Firebase Firestore
    fun uploadCard(
        card: CommunityCard,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val docRef = collection.document()
        val cardWithId = card.copy(id = docRef.id)
        docRef.set(cardWithId)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onError(e.message ?: "Upload failed") }
    }

    // 实时监听 Firestore 云端集合变化
    fun listenToCommunityCards(onUpdate: (List<CommunityCard>) -> Unit) {
        collection.addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null) return@addSnapshotListener
            val list = snapshot.documents.mapNotNull { it.toObject(CommunityCard::class.java) }
            onUpdate(list)
        }
    }
}