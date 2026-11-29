
package com.ljh.formydog.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class WalkFirestoreRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    // 산책 기록 저장
    fun saveWalk(
        dogDocumentId: String,
        dogName: String,
        startTime: Long,
        endTime: Long,
        duration: Long,
        distanceMeters: Double,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {

        val user = auth.currentUser

        if (user == null) {
            onFailure(Exception("로그인이 필요합니다."))
            return
        }

        // Firestore에 저장할 산책 데이터
        val walk = hashMapOf(
            "dogDocumentId" to dogDocumentId,
            "dogName" to dogName,
            "startTime" to startTime,
            "endTime" to endTime,
            "duration" to duration,
            "distanceMeters" to distanceMeters
        )

        db.collection("users")
            .document(user.uid)
            .collection("walks")
            .add(walk)
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener {
                onFailure(it)
            }
    }

    // 산책 기록 조회
    fun getWalks(
        dogDocumentId: String,
        onSuccess: (List<com.google.firebase.firestore.DocumentSnapshot>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {

        val user = auth.currentUser

        if (user == null) {
            onFailure(Exception("로그인이 필요합니다."))
            return
        }

        db.collection("users")
            .document(user.uid)
            .collection("walks")
            .whereEqualTo("dogDocumentId", dogDocumentId)
            .get()
            .addOnSuccessListener { result ->

                // 산책 시작 시간 기준으로 최신 기록부터 정렬
                val sortedWalks = result.documents.sortedByDescending {
                    it.getLong("startTime") ?: 0L
                }

                onSuccess(sortedWalks)
            }
            .addOnFailureListener { exception ->
                onFailure(exception)
            }
    }
}
