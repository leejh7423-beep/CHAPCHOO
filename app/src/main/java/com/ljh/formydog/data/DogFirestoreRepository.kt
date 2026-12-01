package com.ljh.formydog.data
//
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

class DogFirestoreRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    // 현재 로그인한 사용자의 반려견 정보가 저장되는 곳
    private fun getDogCollection() =
        db.collection("users")
            .document(auth.currentUser?.uid ?: "")
            .collection("dogs")

    // 반려견 정보 저장하기
    // 저장이 끝나면 새로 만들어진 문서 번호 전달하기
    fun saveDog(
        name: String,
        age: Int,
        size: String,
        weight: Float,
        onSuccess: (String) -> Unit,
        onFailure: (Exception) -> Unit
    ) {

        // 로그인 상태인지 확인하기
        if (auth.currentUser == null) {
            onFailure(Exception("로그인이 필요합니다."))
            return
        }

        // 저장할 반려견 정보 만들기
        val dogInfo = hashMapOf(
            "name" to name,
            "age" to age,
            "size" to size,
            "weight" to weight
        )

        // Firestore에 반려견 정보 저장하기
        getDogCollection()
            .add(dogInfo)
            .addOnSuccessListener { document ->

                // 저장된 반려견의 문서 번호 전달하기
                onSuccess(document.id)
            }
            .addOnFailureListener { error ->

                onFailure(error)
            }
    }

    // 등록된 반려견 목록 불러오기
    fun getDogs(
        onSuccess: (List<DocumentSnapshot>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {

        // 로그인 상태인지 확인하기
        if (auth.currentUser == null) {
            onFailure(Exception("로그인이 필요합니다."))
            return
        }

        // Firestore에서 반려견 목록 가져오기
        getDogCollection()
            .get()
            .addOnSuccessListener { result ->

                // 불러온 반려견 목록 전달하기
                onSuccess(result.documents)
            }
            .addOnFailureListener { error ->

                onFailure(error)
            }
    }

    // 선택한 반려견 정보 수정하기
    fun updateDog(
        documentId: String,
        name: String,
        age: Int,
        size: String,
        weight: Float,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {

        // 로그인 상태인지 확인하기
        if (auth.currentUser == null) {
            onFailure(Exception("로그인이 필요합니다."))
            return
        }

        // 수정할 반려견 정보 만들기
        val dogInfo = hashMapOf<String, Any>(
            "name" to name,
            "age" to age,
            "size" to size,
            "weight" to weight
        )

        // Firestore에 저장된 정보 수정하기
        getDogCollection()
            .document(documentId)
            .update(dogInfo)
            .addOnSuccessListener {

                onSuccess()
            }
            .addOnFailureListener { error ->

                onFailure(error)
            }
    }

    // 선택한 반려견 정보 삭제하기
    fun deleteDog(
        documentId: String,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {

        // 로그인 상태인지 확인하기
        if (auth.currentUser == null) {
            onFailure(Exception("로그인이 필요합니다."))
            return
        }

        // Firestore에서 반려견 정보 삭제하기
        getDogCollection()
            .document(documentId)
            .delete()
            .addOnSuccessListener {

                onSuccess()
            }
            .addOnFailureListener { error ->

                onFailure(error)
            }
    }
}
