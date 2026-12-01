package com.ljh.formydog

import android.os.Bundle
import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import android.widget.NumberPicker
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.ljh.formydog.data.DogFirestoreRepository
import com.ljh.formydog.data.WalkActivity
import java.io.File

class HomeActivity : AppCompatActivity() {

    private val dogRepository = DogFirestoreRepository()
    private val db = FirebaseFirestore.getInstance()

    private lateinit var dogCountText: TextView
    private lateinit var dogNameText: TextView
    private lateinit var dogInfoText: TextView
    private lateinit var dogIndexText: TextView

    // 하루 산책 목표 화면
    private lateinit var dailyGoalText: TextView
    private lateinit var goalButton: Button

    private lateinit var dogProfileImage: ImageView
    private lateinit var defaultDogProfile: TextView

    private var dogList: List<HomeDog> = emptyList()
    private var selectedIndex = 0

    private var selectedDogId = ""
    private var selectedDogName = ""

    // 반려견 정보
    data class HomeDog(
        val documentId: String,
        val name: String,
        val age: Int,
        val size: String,
        val weight: Float,
        val dailyGoalMinutes: Int?
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        val savedInfo = getSharedPreferences("DogInfo", MODE_PRIVATE)

        selectedDogId = savedInfo.getString("dogDocumentId", "") ?: ""
        selectedDogName = savedInfo.getString("dogName", "") ?: ""

        dogCountText = findViewById(R.id.txtDogCount)
        dogNameText = findViewById(R.id.txtHomeDogName)
        dogInfoText = findViewById(R.id.txtHomeDogInfo)
        dogIndexText = findViewById(R.id.txtDogIndex)

        // 하루 산책 목표 화면 연결
        dailyGoalText = findViewById(R.id.txtDailyGoal)
        goalButton = findViewById(R.id.btnSetDailyGoal)

        dogProfileImage = findViewById(R.id.imgHomeDogProfile)
        defaultDogProfile = findViewById(R.id.txtDefaultDogProfile)

        val previousButton = findViewById<Button>(R.id.btnPrevDog)
        val nextButton = findViewById<Button>(R.id.btnNextDog)
        val addDogButton = findViewById<Button>(R.id.btnAddDog)
        val walkHistoryButton = findViewById<Button>(R.id.btnWalkHistory)

        // 이전 반려견 선택
        previousButton.setOnClickListener {
            if (dogList.isNotEmpty()) {
                selectedIndex--

                if (selectedIndex < 0) {
                    selectedIndex = dogList.size - 1
                }

                showDog()
            }
        }

        // 다음 반려견 선택
        nextButton.setOnClickListener {
            if (dogList.isNotEmpty()) {
                selectedIndex++

                if (selectedIndex >= dogList.size) {
                    selectedIndex = 0
                }

                showDog()
            }
        }

        // 반려견 추가 및 관리
        addDogButton.setOnClickListener {
            val nextScreen = Intent(this, DogManageActivity::class.java)
            startActivity(nextScreen)
        }

        // 산책 기록 조회
        walkHistoryButton.setOnClickListener {
            if (selectedDogId.isNotEmpty()) {
                val nextScreen = Intent(
                    this,
                    WalkHistoryActivity::class.java
                )

                nextScreen.putExtra("dogDocumentId", selectedDogId)
                nextScreen.putExtra("dogName", selectedDogName)

                startActivity(nextScreen)
            } else {
                Toast.makeText(
                    this,
                    "반려견을 먼저 등록해주세요.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        // 하루 산책 목표 설정
        goalButton.setOnClickListener {
            if (dogList.isNotEmpty()) {
                showGoalSettingDialog()
            } else {
                Toast.makeText(
                    this,
                    "반려견을 먼저 등록해주세요.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        setupBottomNavigation()
        loadHomeDogs()
    }

    override fun onResume() {
        super.onResume()

        if (::dogNameText.isInitialized) {
            val savedInfo = getSharedPreferences("DogInfo", MODE_PRIVATE)

            selectedDogId = savedInfo.getString("dogDocumentId", "") ?: ""
            selectedDogName = savedInfo.getString("dogName", "") ?: ""

            loadHomeDogs()
        }
    }

    // 아래쪽 메뉴 연결
    private fun setupBottomNavigation() {

        val homeMenu = findViewById<TextView>(R.id.navHome)
        val walkMenu = findViewById<TextView>(R.id.navWalk)
        val calendarMenu = findViewById<TextView>(R.id.navCalendar)

        homeMenu.setOnClickListener {
            // 이미 홈 화면이므로 이동하지 않음
        }

        walkMenu.setOnClickListener {
            if (selectedDogId.isNotEmpty()) {
                val nextScreen = Intent(this, WalkActivity::class.java)

                nextScreen.putExtra("dogDocumentId", selectedDogId)
                nextScreen.putExtra("dogName", selectedDogName)

                startActivity(nextScreen)
            } else {
                Toast.makeText(
                    this,
                    "반려견을 먼저 등록해주세요.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        calendarMenu.setOnClickListener {
            val nextScreen = Intent(this, CalendarActivity::class.java)
            startActivity(nextScreen)
        }
    }

    // 반려견 목록 불러오기
    private fun loadHomeDogs() {

        dogRepository.getDogs(
            onSuccess = { documents ->

                dogList = documents.map { document ->
                    convertToHomeDog(document)
                }

                if (dogList.isEmpty()) {
                    selectedIndex = 0
                    selectedDogId = ""
                    selectedDogName = ""

                    showHomeDogs()
                    return@getDogs
                }

                val savedIndex = dogList.indexOfFirst {
                    it.documentId == selectedDogId
                }

                selectedIndex = if (savedIndex >= 0) {
                    savedIndex
                } else {
                    0
                }

                showHomeDogs()
            },

            onFailure = { error ->

                Toast.makeText(
                    this,
                    error.message ?: "반려견 정보를 불러오지 못했습니다.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    // 반려견 정보 정리하기
    private fun convertToHomeDog(
        document: DocumentSnapshot
    ): HomeDog {

        return HomeDog(
            documentId = document.id,
            name = document.getString("name") ?: "",
            age = (document.getLong("age") ?: 0L).toInt(),
            size = document.getString("size") ?: "",
            weight = (document.get("weight") as? Number)?.toFloat() ?: 0f,
            dailyGoalMinutes = document.getLong("dailyGoalMinutes")?.toInt()
        )
    }

    // 반려견 목록 보여주기
    private fun showHomeDogs() {

        if (dogList.isEmpty()) {

            dogCountText.text = "등록된 반려견 0마리"
            dogNameText.text = "반려견을 등록해주세요."
            dogInfoText.text = ""
            dogIndexText.text = "0 / 0"

            dailyGoalText.text = "하루 산책 목표: -"
            goalButton.isEnabled = false

            showDefaultDogProfile()
            return
        }

        dogCountText.text = "등록된 반려견 ${dogList.size}마리"

        showDog()
    }

    // 선택한 반려견 정보 보여주기
    private fun showDog() {

        if (dogList.isEmpty()) return

        val dog = dogList[selectedIndex]

        dogNameText.text = dog.name

        dogInfoText.text =
            "${dog.size} · ${dog.age}살 · ${dog.weight}kg"

        dogIndexText.text =
            "${selectedIndex + 1} / ${dogList.size}"

        // 설정한 산책 목표 시간 보여주기
        dailyGoalText.text = if (
            dog.dailyGoalMinutes != null &&
            dog.dailyGoalMinutes > 0
        ) {
            "하루 산책 목표: ${dog.dailyGoalMinutes}분"
        } else {
            "하루 산책 목표: 자동 권장 시간"
        }

        goalButton.isEnabled = true

        loadDogProfileImage(dog.documentId)

        selectedDogId = dog.documentId
        selectedDogName = dog.name

        getSharedPreferences(
            "DogInfo",
            MODE_PRIVATE
        ).edit()
            .putString("dogDocumentId", selectedDogId)
            .putString("dogName", selectedDogName)
            .apply()
    }

    // 산책 목표 시간 설정 창 열기
    private fun showGoalSettingDialog() {

        val dog = dogList[selectedIndex]

        val numberPicker = NumberPicker(this).apply {
            minValue = 1
            maxValue = 300
            value = dog.dailyGoalMinutes
                ?.takeIf { it in 1..300 } ?: 30
            wrapSelectorWheel = false
        }

        AlertDialog.Builder(this)
            .setTitle("${dog.name}의 하루 산책 목표")
            .setMessage("원하는 산책 시간을 분 단위로 설정해주세요.")
            .setView(numberPicker)
            .setPositiveButton("저장") { _, _ ->
                saveDailyGoal(numberPicker.value)
            }
            .setNegativeButton("취소", null)
            .show()
    }

    // 설정한 산책 목표 시간 저장하기
    private fun saveDailyGoal(minutes: Int) {

        val userId = FirebaseAuth.getInstance().currentUser?.uid

        if (userId == null) {
            Toast.makeText(
                this,
                "로그인 정보를 확인할 수 없습니다.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val dogId = selectedDogId

        db.collection("users")
            .document(userId)
            .collection("dogs")
            .document(dogId)
            .update("dailyGoalMinutes", minutes)
            .addOnSuccessListener {

                val updatedList = dogList.toMutableList()

                updatedList[selectedIndex] =
                    updatedList[selectedIndex].copy(
                        dailyGoalMinutes = minutes
                    )

                dogList = updatedList

                showDog()

                Toast.makeText(
                    this,
                    "하루 산책 목표가 ${minutes}분으로 설정되었습니다.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .addOnFailureListener { error ->

                Toast.makeText(
                    this,
                    "산책 목표 저장에 실패했습니다: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // 반려견 사진 불러오기
    private fun loadDogProfileImage(documentId: String) {

        val imageFile = File(
            filesDir,
            "dog_profiles/$documentId.jpg"
        )

        if (imageFile.exists()) {

            val picture = BitmapFactory.decodeFile(
                imageFile.absolutePath
            )

            if (picture != null) {
                dogProfileImage.setImageBitmap(picture)
                dogProfileImage.visibility = ImageView.VISIBLE
                defaultDogProfile.visibility = TextView.GONE
            } else {
                showDefaultDogProfile()
            }

        } else {
            showDefaultDogProfile()
        }
    }

    // 기본 강아지 그림 보여주기
    private fun showDefaultDogProfile() {

        dogProfileImage.visibility = ImageView.GONE
        defaultDogProfile.visibility = TextView.VISIBLE
    }
}
