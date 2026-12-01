package com.ljh.formydog.data
//
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

class WalkFirestoreRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    // 산책 기록 저장하기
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

        // 로그인한 사용자 정보 가져오기
        val user = auth.currentUser

        // 로그인하지 않았다면 저장하지 않기
        if (user == null) {
            onFailure(Exception("로그인이 필요합니다."))
            return
        }

        // 저장할 산책 정보 만들기
        val walkInfo = hashMapOf(
            "dogDocumentId" to dogDocumentId,
            "dogName" to dogName,
            "startTime" to startTime,
            "endTime" to endTime,
            "duration" to duration,
            "distanceMeters" to distanceMeters
        )

        // Firestore에 산책 기록 저장하기
        db.collection("users")
            .document(user.uid)
            .collection("walks")
            .add(walkInfo)
            .addOnSuccessListener {

                // 저장이 끝나면 성공 알리기
                onSuccess()
            }
            .addOnFailureListener { error ->

                // 저장에 실패하면 이유 전달하기
                onFailure(error)
            }
    }

    // 선택한 반려견의 산책 기록 불러오기
    fun getWalks(
        dogDocumentId: String,
        onSuccess: (List<DocumentSnapshot>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {

        // 로그인한 사용자 정보 가져오기
        val user = auth.currentUser

        // 로그인하지 않았다면 기록을 불러오지 않기
        if (user == null) {
            onFailure(Exception("로그인이 필요합니다."))
            return
        }

        // Firestore에서 해당 반려견의 산책 기록만 가져오기
        db.collection("users")
            .document(user.uid)
            .collection("walks")
            .whereEqualTo("dogDocumentId", dogDocumentId)
            .get()
            .addOnSuccessListener { result ->

                // 산책을 시작한 시간이 최근인 기록부터 정렬하기
                val sortedWalks = result.documents.sortedByDescending {
                    it.getLong("startTime") ?: 0L
                }

                // 정렬된 산책 기록 전달하기
                onSuccess(sortedWalks)
            }
            .addOnFailureListener { error ->

                // 기록을 불러오지 못한 이유 전달하기
                onFailure(error)
            }
    }
}
