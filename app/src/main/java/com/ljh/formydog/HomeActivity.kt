package com.ljh.formydog

import android.os.Bundle
import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.DocumentSnapshot
import com.ljh.formydog.data.DogFirestoreRepository
import com.ljh.formydog.data.WalkActivity
import java.io.File

class HomeActivity : AppCompatActivity() {

    private val repository = DogFirestoreRepository()

    private lateinit var txtDogCount: TextView
    private lateinit var txtDogName: TextView
    private lateinit var txtDogInfo: TextView
    private lateinit var txtDogIndex: TextView

    // 반려견 프로필 사진
    private lateinit var imgHomeDogProfile: ImageView

    // 기본 강아지 프로필
    private lateinit var txtDefaultDogProfile: TextView

    private var dogs: List<HomeDog> = emptyList()
    private var currentIndex = 0

    private var selectedDogId = ""
    private var selectedDogName = ""

    data class HomeDog(
        val documentId: String,
        val name: String,
        val age: Int,
        val size: String,
        val weight: Float
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        // 저장된 반려견 정보 가져오기
        val prefs = getSharedPreferences("DogInfo", MODE_PRIVATE)

        selectedDogId =
            prefs.getString("dogDocumentId", "") ?: ""

        selectedDogName =
            prefs.getString("dogName", "") ?: ""

        // 화면 요소 연결
        txtDogCount = findViewById(R.id.txtDogCount)
        txtDogName = findViewById(R.id.txtDogName)
        txtDogInfo = findViewById(R.id.txtDogInfo)
        txtDogIndex = findViewById(R.id.txtDogIndex)

        // 프로필 사진 연결
        imgHomeDogProfile =
            findViewById(R.id.imgHomeDogProfile)

        // 기본 프로필 연결
        txtDefaultDogProfile =
            findViewById(R.id.txtDefaultDogProfile)

        // 버튼 연결
        val btnPrevDog = findViewById<Button>(R.id.btnPrevDog)
        val btnNextDog = findViewById<Button>(R.id.btnNextDog)
        val btnAddDog = findViewById<Button>(R.id.btnAddDog)
        val btnWalkHistory = findViewById<Button>(R.id.btnWalkHistory)

        // 이전 반려견
        btnPrevDog.setOnClickListener {

            if (dogs.isNotEmpty()) {

                currentIndex--

                if (currentIndex < 0) {
                    currentIndex = dogs.size - 1
                }

                showDog()
            }
        }

        // 다음 반려견
        btnNextDog.setOnClickListener {

            if (dogs.isNotEmpty()) {

                currentIndex++

                if (currentIndex >= dogs.size) {
                    currentIndex = 0
                }

                showDog()
            }
        }

        // 반려견 추가 등록
        btnAddDog.setOnClickListener {

            val intent = Intent(
                this,
                DogManageActivity::class.java
            )

            startActivity(intent)
        }

        // 산책 기록 페이지 이동
        btnWalkHistory.setOnClickListener {

            if (selectedDogId.isNotEmpty()) {

                val intent = Intent(
                    this,
                    WalkHistoryActivity::class.java
                )

                intent.putExtra("dogDocumentId", selectedDogId)
                intent.putExtra("dogName", selectedDogName)

                startActivity(intent)

            } else {

                Toast.makeText(
                    this,
                    "반려견을 먼저 등록해주세요.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        // 하단 메뉴 연결
        setupBottomNavigation()

        // 반려견 목록 불러오기
        loadHomeDogs()
    }

    // 화면으로 돌아올 때 반려견 정보 갱신
    override fun onResume() {
        super.onResume()

        if (::txtDogName.isInitialized) {

            val prefs = getSharedPreferences("DogInfo", MODE_PRIVATE)

            selectedDogId =
                prefs.getString("dogDocumentId", "") ?: ""

            selectedDogName =
                prefs.getString("dogName", "") ?: ""

            loadHomeDogs()
        }
    }

    // 하단 메뉴 페이지 이동
    private fun setupBottomNavigation() {

        val navHome = findViewById<TextView>(R.id.navHome)
        val navWalk = findViewById<TextView>(R.id.navWalk)
        val navCalendar = findViewById<TextView>(R.id.navCalendar)

        // 홈 이동
        navHome.setOnClickListener {
            // 현재 홈 화면
        }

        // 산책 화면 이동
        navWalk.setOnClickListener {

            if (selectedDogId.isNotEmpty()) {

                val intent = Intent(
                    this,
                    WalkActivity::class.java
                )

                intent.putExtra("dogDocumentId", selectedDogId)
                intent.putExtra("dogName", selectedDogName)

                startActivity(intent)

            } else {

                Toast.makeText(
                    this,
                    "반려견을 먼저 등록해주세요.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        // 캘린더 화면 이동
        navCalendar.setOnClickListener {

            val intent = Intent(
                this,
                CalendarActivity::class.java
            )

            startActivity(intent)
        }
    }

    // 반려견 목록 불러오기
    private fun loadHomeDogs() {

        repository.getDogs(

            onSuccess = { documents ->

                dogs = documents.map { document ->
                    convertToHomeDog(document)
                }

                if (dogs.isEmpty()) {

                    currentIndex = 0
                    selectedDogId = ""
                    selectedDogName = ""

                    showHomeDogs()
                    return@getDogs
                }

                // 저장된 반려견 선택
                val savedIndex = dogs.indexOfFirst {
                    it.documentId == selectedDogId
                }

                currentIndex = if (savedIndex >= 0) {
                    savedIndex
                } else {
                    0
                }

                showHomeDogs()
            },

            onFailure = { exception ->

                Toast.makeText(
                    this,
                    exception.message
                        ?: "반려견 정보를 불러오지 못했습니다.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    // Firestore 데이터를 HomeDog로 변환
    private fun convertToHomeDog(
        document: DocumentSnapshot
    ): HomeDog {

        return HomeDog(
            documentId = document.id,
            name = document.getString("name") ?: "",
            age = (document.getLong("age") ?: 0L).toInt(),
            size = document.getString("size") ?: "",
            weight = (document.get("weight") as? Number)?.toFloat() ?: 0f
        )
    }

    // 반려견 목록 화면 표시
    private fun showHomeDogs() {

        if (dogs.isEmpty()) {

            txtDogCount.text = "등록된 반려견 0마리"
            txtDogName.text = "반려견을 등록해주세요."
            txtDogInfo.text = ""
            txtDogIndex.text = "0 / 0"

            // 기본 강아지 프로필 표시
            showDefaultDogProfile()

            return
        }

        txtDogCount.text = "등록된 반려견 ${dogs.size}마리"

        showDog()
    }

    // 현재 반려견 정보 표시 및 자동 선택 저장
    private fun showDog() {

        if (dogs.isEmpty()) return

        val dog = dogs[currentIndex]

        // 반려견 정보 표시
        txtDogName.text = dog.name

        txtDogInfo.text =
            "${dog.size} · ${dog.age}살 · ${dog.weight}kg"

        txtDogIndex.text =
            "${currentIndex + 1} / ${dogs.size}"

        // 현재 반려견 프로필 사진 불러오기
        loadDogProfileImage(dog.documentId)

        // 현재 반려견을 선택된 반려견으로 변경
        selectedDogId = dog.documentId
        selectedDogName = dog.name

        // 선택한 반려견 정보 자동 저장
        getSharedPreferences(
            "DogInfo",
            MODE_PRIVATE
        ).edit()
            .putString("dogDocumentId", selectedDogId)
            .putString("dogName", selectedDogName)
            .apply()
    }

    // 반려견 프로필 사진 불러오기
    private fun loadDogProfileImage(documentId: String) {

        val imageFile = File(
            filesDir,
            "dog_profiles/$documentId.jpg"
        )

        if (imageFile.exists()) {

            val bitmap = BitmapFactory.decodeFile(
                imageFile.absolutePath
            )

            if (bitmap != null) {

                // 등록한 사진 표시
                imgHomeDogProfile.setImageBitmap(bitmap)
                imgHomeDogProfile.visibility = ImageView.VISIBLE

                // 기본 프로필 숨기기
                txtDefaultDogProfile.visibility = TextView.GONE

            } else {

                showDefaultDogProfile()
            }

        } else {

            // 사진이 없으면 기본 프로필 표시
            showDefaultDogProfile()
        }
    }

    // 기본 강아지 프로필 표시
    private fun showDefaultDogProfile() {

        imgHomeDogProfile.visibility = ImageView.GONE
        txtDefaultDogProfile.visibility = TextView.VISIBLE
    }
}
