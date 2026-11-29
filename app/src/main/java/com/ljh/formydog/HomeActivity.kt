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

    private val dogRepository = DogFirestoreRepository()

    private lateinit var dogCountText: TextView
    private lateinit var dogNameText: TextView
    private lateinit var dogInfoText: TextView
    private lateinit var dogIndexText: TextView

    // 반려견 사진과 기본 그림
    private lateinit var dogProfileImage: ImageView
    private lateinit var defaultDogProfile: TextView

    // 등록된 반려견 목록과 현재 선택한 순서
    private var dogList: List<HomeDog> = emptyList()
    private var selectedIndex = 0

    // 현재 선택한 반려견 정보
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

        // 이전에 선택했던 반려견 정보 가져오기
        val savedInfo = getSharedPreferences("DogInfo", MODE_PRIVATE)

        selectedDogId = savedInfo.getString("dogDocumentId", "") ?: ""
        selectedDogName = savedInfo.getString("dogName", "") ?: ""

        // 화면에 있는 글자 가져오기
        dogCountText = findViewById(R.id.txtDogCount)
        dogNameText = findViewById(R.id.txtHomeDogName)
        dogInfoText = findViewById(R.id.txtHomeDogInfo)
        dogIndexText = findViewById(R.id.txtDogIndex)

        // 반려견 사진과 기본 그림 가져오기
        dogProfileImage = findViewById(R.id.imgHomeDogProfile)
        defaultDogProfile = findViewById(R.id.txtDefaultDogProfile)

        // 화면에 있는 버튼 가져오기
        val previousButton = findViewById<Button>(R.id.btnPrevDog)
        val nextButton = findViewById<Button>(R.id.btnNextDog)
        val addDogButton = findViewById<Button>(R.id.btnAddDog)
        val walkHistoryButton = findViewById<Button>(R.id.btnWalkHistory)

        // 이전 반려견 보기
        previousButton.setOnClickListener {

            if (dogList.isNotEmpty()) {

                selectedIndex--

                if (selectedIndex < 0) {
                    selectedIndex = dogList.size - 1
                }

                showDog()
            }
        }

        // 다음 반려견 보기
        nextButton.setOnClickListener {

            if (dogList.isNotEmpty()) {

                selectedIndex++

                if (selectedIndex >= dogList.size) {
                    selectedIndex = 0
                }

                showDog()
            }
        }

        // 반려견 추가 및 관리 화면으로 이동
        addDogButton.setOnClickListener {

            val nextScreen = Intent(this, DogManageActivity::class.java)
            startActivity(nextScreen)
        }

        // 선택한 반려견의 산책 기록 확인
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

        // 화면 아래쪽 메뉴 연결
        setupBottomNavigation()

        // 등록된 반려견 목록 불러오기
        loadHomeDogs()
    }

    // 다른 화면에서 돌아오면 반려견 정보 다시 불러오기
    override fun onResume() {
        super.onResume()

        if (::dogNameText.isInitialized) {

            val savedInfo = getSharedPreferences("DogInfo", MODE_PRIVATE)

            selectedDogId = savedInfo.getString("dogDocumentId", "") ?: ""
            selectedDogName = savedInfo.getString("dogName", "") ?: ""

            loadHomeDogs()
        }
    }

    // 화면 아래쪽 메뉴 연결
    private fun setupBottomNavigation() {

        val homeMenu = findViewById<TextView>(R.id.navHome)
        val walkMenu = findViewById<TextView>(R.id.navWalk)
        val calendarMenu = findViewById<TextView>(R.id.navCalendar)

        // 홈 메뉴를 누르면 현재 화면 유지
        homeMenu.setOnClickListener {
            // 이미 홈 화면이므로 이동하지 않음
        }

        // 산책 메뉴를 누르면 산책 화면으로 이동
        walkMenu.setOnClickListener {

            if (selectedDogId.isNotEmpty()) {

                val nextScreen = Intent(
                    this,
                    WalkActivity::class.java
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

        // 캘린더 메뉴를 누르면 캘린더 화면으로 이동
        calendarMenu.setOnClickListener {

            val nextScreen = Intent(
                this,
                CalendarActivity::class.java
            )

            startActivity(nextScreen)
        }
    }

    // Firestore에서 반려견 목록 불러오기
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

                // 이전에 선택했던 반려견 찾기
                val savedIndex = dogList.indexOfFirst {
                    it.documentId == selectedDogId
                }

                if (savedIndex >= 0) {
                    selectedIndex = savedIndex
                } else {
                    selectedIndex = 0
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

    // Firestore에서 가져온 정보를 반려견 정보로 정리하기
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

    // 반려견 목록 화면에 보여주기
    private fun showHomeDogs() {

        if (dogList.isEmpty()) {

            dogCountText.text = "등록된 반려견 0마리"
            dogNameText.text = "반려견을 등록해주세요."
            dogInfoText.text = ""
            dogIndexText.text = "0 / 0"

            // 등록된 사진이 없을 때 기본 그림 보여주기
            showDefaultDogProfile()

            return
        }

        dogCountText.text = "등록된 반려견 ${dogList.size}마리"

        showDog()
    }

    // 현재 선택한 반려견 정보 보여주기
    private fun showDog() {

        if (dogList.isEmpty()) return

        val dog = dogList[selectedIndex]

        // 반려견 이름과 정보 표시
        dogNameText.text = dog.name

        dogInfoText.text =
            "${dog.size} · ${dog.age}살 · ${dog.weight}kg"

        dogIndexText.text =
            "${selectedIndex + 1} / ${dogList.size}"

        // 반려견 사진 불러오기
        loadDogProfileImage(dog.documentId)

        // 현재 반려견을 선택한 반려견으로 저장
        selectedDogId = dog.documentId
        selectedDogName = dog.name

        // 선택한 반려견 정보 저장하기
        getSharedPreferences(
            "DogInfo",
            MODE_PRIVATE
        ).edit()
            .putString("dogDocumentId", selectedDogId)
            .putString("dogName", selectedDogName)
            .apply()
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

                // 등록한 사진 보여주기
                dogProfileImage.setImageBitmap(picture)
                dogProfileImage.visibility = ImageView.VISIBLE

                // 기본 그림 숨기기
                defaultDogProfile.visibility = TextView.GONE

            } else {

                showDefaultDogProfile()
            }

        } else {

            // 사진이 없으면 기본 그림 보여주기
            showDefaultDogProfile()
        }
    }

    // 기본 강아지 그림 보여주기
    private fun showDefaultDogProfile() {

        dogProfileImage.visibility = ImageView.GONE
        defaultDogProfile.visibility = TextView.VISIBLE
    }
}
