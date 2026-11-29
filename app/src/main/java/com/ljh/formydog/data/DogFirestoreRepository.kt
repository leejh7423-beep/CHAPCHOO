
package com.ljh.formydog.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

class DogFirestoreRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    // 현재 로그인한 사용자의 반려견 컬렉션
    private fun getDogCollection() =
        db.collection("users")
            .document(auth.currentUser?.uid ?: "")
            .collection("dogs")

    // 반려견 등록
    // 등록 성공 시 생성된 문서 ID 반환
    fun saveDog(
        name: String,
        age: Int,
        size: String,
        weight: Float,
        onSuccess: (String) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        if (auth.currentUser == null) {
            onFailure(Exception("로그인이 필요합니다."))
            return
        }

        val dog = hashMapOf(
            "name" to name,
            "age" to age,
            "size" to size,
            "weight" to weight
        )

        getDogCollection()
            .add(dog)
            .addOnSuccessListener { document ->
                onSuccess(document.id)
            }
            .addOnFailureListener {
                onFailure(it)
            }
    }

    // 반려견 목록 조회
    fun getDogs(
        onSuccess: (List<DocumentSnapshot>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        if (auth.currentUser == null) {
            onFailure(Exception("로그인이 필요합니다."))
            return
        }

        getDogCollection()
            .get()
            .addOnSuccessListener { result ->
                onSuccess(result.documents)
            }
            .addOnFailureListener {
                onFailure(it)
            }
    }

    // 반려견 정보 수정
    fun updateDog(
        documentId: String,
        name: String,
        age: Int,
        size: String,
        weight: Float,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        if (auth.currentUser == null) {
            onFailure(Exception("로그인이 필요합니다."))
            return
        }

        val dog = hashMapOf(
            "name" to name,
            "age" to age,
            "size" to size,
            "weight" to weight
        )

        getDogCollection()
            .document(documentId)
            .update(dog as Map<String, Any>)
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener {
                onFailure(it)
            }
    }

    // 반려견 정보 삭제
    fun deleteDog(
        documentId: String,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        if (auth.currentUser == null) {
            onFailure(Exception("로그인이 필요합니다."))
            return
        }

        getDogCollection()
            .document(documentId)
            .delete()
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener {
                onFailure(it)
            }
    }
}
