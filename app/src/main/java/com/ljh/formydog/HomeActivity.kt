package com.ljh.formydog

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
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
            val intent = Intent(this, DogManageActivity::class.java)
            startActivity(intent)
        }

        // 산책 기록 페이지 이동
        btnWalkHistory.setOnClickListener {
            if (selectedDogId.isNotEmpty()) {
                val intent = Intent(this, WalkHistoryActivity::class.java)
                intent.putExtra("dogDocumentId", selectedDogId)
                intent.putExtra("dogName", selectedDogName)
                startActivity(intent)
            } else {
                Toast.makeText(this, "반려견을 먼저 등록해주세요.", Toast.LENGTH_SHORT).show()
            }
        }

        // 상단 메뉴
        val txtTopDogName = findViewById<TextView>(R.id.txtTopDogName)
        val imgTopDogPhoto = findViewById<ImageView>(R.id.imgTopDogPhoto)
        val txtTopDogDefault = findViewById<TextView>(R.id.txtTopDogDefault)

        if (txtTopDogName != null && imgTopDogPhoto != null && txtTopDogDefault != null) {
            if (selectedDogId.isEmpty() || selectedDogName.isEmpty()) {
                txtTopDogName.text = "반려견 없음"
                imgTopDogPhoto.visibility = View.GONE
                txtTopDogDefault.visibility = View.VISIBLE
            } else {
                txtTopDogName.text = selectedDogName
                val topImageFile = File(filesDir, "dog_profiles/$selectedDogId.jpg")
                if (topImageFile.exists()) {
                    val bitmap = BitmapFactory.decodeFile(topImageFile.absolutePath)
                    if (bitmap != null) {
                        imgTopDogPhoto.setImageBitmap(bitmap)
                        imgTopDogPhoto.visibility = View.VISIBLE
                        txtTopDogDefault.visibility = View.GONE
                    } else {
                        imgTopDogPhoto.visibility = View.GONE
                        txtTopDogDefault.visibility = View.VISIBLE
                    }
                } else {
                    imgTopDogPhoto.visibility = View.GONE
                    txtTopDogDefault.visibility = View.VISIBLE
                }
            }
        }

        // 하단 메뉴
        val navHome = findViewById<MaterialCardView>(R.id.navHome)
        val navWalk = findViewById<MaterialCardView>(R.id.navWalk)
        val navCalendar = findViewById<MaterialCardView>(R.id.navCalendar)

        val tvHome = findViewById<TextView>(R.id.tvHome)
        val tvWalk = findViewById<TextView>(R.id.tvWalk)
        val tvCalendar = findViewById<TextView>(R.id.tvCalendar)

        // 현재 화면(홈) 탭 활성화
        navHome.setCardBackgroundColor(Color.parseColor("#355E47"))
        tvHome.setTextColor(Color.WHITE)
        navWalk.setCardBackgroundColor(Color.TRANSPARENT)
        tvWalk.setTextColor(Color.parseColor("#7A7F7B"))
        navCalendar.setCardBackgroundColor(Color.TRANSPARENT)
        tvCalendar.setTextColor(Color.parseColor("#7A7F7B"))

        navHome.setOnClickListener {
            // 현재 홈 화면
        }

        navWalk.setOnClickListener {
            if (selectedDogId.isNotEmpty()) {
                val intent = Intent(this, WalkActivity::class.java)
                intent.putExtra("dogDocumentId", selectedDogId)
                intent.putExtra("dogName", selectedDogName)
                startActivity(intent)
            } else {
                Toast.makeText(this, "반려견을 먼저 등록해주세요.", Toast.LENGTH_SHORT).show()
            }
        }

        navCalendar.setOnClickListener {
            val intent = Intent(this, CalendarActivity::class.java)
            startActivity(intent)
        }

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
                    exception.message ?: "반려견 정보를 불러오지 못했습니다.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    // Firestore 데이터를 HomeDog로 변환
    private fun convertToHomeDog(document: DocumentSnapshot): HomeDog {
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

            showDefaultDogProfile()

            // 상단 메뉴 초기화
            findViewById<TextView>(R.id.txtTopDogName)?.text = "반려견 없음"
            findViewById<ImageView>(R.id.imgTopDogPhoto)?.visibility = View.GONE
            findViewById<TextView>(R.id.txtTopDogDefault)?.visibility = View.VISIBLE
            return
        }

        txtDogCount.text = "등록된 반려견 ${dogs.size}마리"
        showDog()
    }

    // 현재 반려견 정보 표시 및 자동 선택 저장
    private fun showDog() {
        if (dogs.isEmpty()) return

        val dog = dogs[currentIndex]

        txtDogName.text = dog.name
        txtDogInfo.text = "${dog.size} · ${dog.age}살 · ${dog.weight}kg"
        txtDogIndex.text = "${currentIndex + 1} /${dogs.size}"

        loadDogProfileImage(dog.documentId)

        selectedDogId = dog.documentId
        selectedDogName = dog.name

        getSharedPreferences("DogInfo", MODE_PRIVATE).edit()
            .putString("dogDocumentId", selectedDogId)
            .putString("dogName", selectedDogName)
            .apply()

        // 상단 메뉴도 함께 갱신
        findViewById<TextView>(R.id.txtTopDogName)?.text = dog.name
        val topImg = findViewById<ImageView>(R.id.imgTopDogPhoto)
        val topDef = findViewById<TextView>(R.id.txtTopDogDefault)
        val topFile = File(filesDir, "dog_profiles/${dog.documentId}.jpg")
        if (topFile.exists()) {
            val bitmap = BitmapFactory.decodeFile(topFile.absolutePath)
            if (bitmap != null) {
                topImg?.setImageBitmap(bitmap)
                topImg?.visibility = View.VISIBLE
                topDef?.visibility = View.GONE
            } else {
                topImg?.visibility = View.GONE
                topDef?.visibility = View.VISIBLE
            }
        } else {
            topImg?.visibility = View.GONE
            topDef?.visibility = View.VISIBLE
        }
    }

    // 반려견 프로필 사진 불러오기
    private fun loadDogProfileImage(documentId: String) {
        val imageFile = File(filesDir, "dog_profiles/$documentId.jpg")

        if (imageFile.exists()) {
            val bitmap = BitmapFactory.decodeFile(imageFile.absolutePath)
            if (bitmap != null) {
                imgHomeDogProfile.setImageBitmap(bitmap)
                imgHomeDogProfile.visibility = ImageView.VISIBLE
                txtDefaultDogProfile.visibility = TextView.GONE
            } else {
                showDefaultDogProfile()
            }
        } else {
            showDefaultDogProfile()
        }
    }

    // 기본 강아지 프로필 표시
    private fun showDefaultDogProfile() {
        imgHomeDogProfile.visibility = ImageView.GONE
        txtDefaultDogProfile.visibility = TextView.VISIBLE
    }
}