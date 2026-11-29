package com.ljh.formydog

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.DocumentSnapshot
import com.ljh.formydog.data.DogFirestoreRepository
import com.ljh.formydog.data.WalkActivity
import com.ljh.formydog.data.WalkFirestoreRepository
import java.io.File
import java.util.Calendar

class WalkHistoryActivity : AppCompatActivity() {

    private val dogRepository = DogFirestoreRepository()
    private val walkRepository = WalkFirestoreRepository()

    private lateinit var txtHistoryDogName: TextView
    private lateinit var txtWeeklyTotal: TextView

    private var dogDocumentId = ""
    private var dogName = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_walk_history)

        // 반려견 정보 가져오기
        val prefs = getSharedPreferences("DogInfo", MODE_PRIVATE)

        dogDocumentId = intent.getStringExtra("dogDocumentId")
            ?: prefs.getString("dogDocumentId", "") ?: ""

        dogName = intent.getStringExtra("dogName")
            ?: prefs.getString("dogName", "") ?: ""

        // 뒤로 가기 버튼
        val btnBack = findViewById<TextView>(R.id.btnBack)
        btnBack.setOnClickListener {
            finish()
        }

        // 상단 메뉴
        val txtTopDogName = findViewById<TextView>(R.id.txtTopDogName)
        val imgTopDogPhoto = findViewById<ImageView>(R.id.imgTopDogPhoto)
        val txtTopDogDefault = findViewById<TextView>(R.id.txtTopDogDefault)

        if (txtTopDogName != null && imgTopDogPhoto != null && txtTopDogDefault != null) {
            val topDogId = prefs.getString("dogDocumentId", "") ?: ""
            val topDogName = prefs.getString("dogName", "") ?: ""

            if (topDogId.isEmpty() || topDogName.isEmpty()) {
                txtTopDogName.text = "반려견 없음"
                imgTopDogPhoto.visibility = View.GONE
                txtTopDogDefault.visibility = View.VISIBLE
            } else {
                txtTopDogName.text = topDogName
                val topImageFile = File(filesDir, "dog_profiles/$topDogId.jpg")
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

        // 산책 관련 화면이므로 산책 탭 활성화
        navHome.setCardBackgroundColor(Color.TRANSPARENT)
        tvHome.setTextColor(Color.parseColor("#7A7F7B"))
        navWalk.setCardBackgroundColor(Color.parseColor("#355E47"))
        tvWalk.setTextColor(Color.WHITE)
        navCalendar.setCardBackgroundColor(Color.TRANSPARENT)
        tvCalendar.setTextColor(Color.parseColor("#7A7F7B"))

        navHome.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            startActivity(intent)
            finish()
        }

        navWalk.setOnClickListener {
            val intent = Intent(this, WalkActivity::class.java)
            intent.putExtra("dogDocumentId", dogDocumentId)
            intent.putExtra("dogName", dogName)
            startActivity(intent)
            finish()
        }

        navCalendar.setOnClickListener {
            val intent = Intent(this, CalendarActivity::class.java)
            startActivity(intent)
            finish()
        }

        // 화면 요소 연결
        txtHistoryDogName = findViewById(R.id.txtHistoryDogName)
        txtWeeklyTotal = findViewById(R.id.txtWeeklyTotal)

        if (dogDocumentId.isEmpty()) {
            Toast.makeText(this, "반려견을 먼저 선택해주세요.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        txtHistoryDogName.text = "${dogName}의 산책 기록"

        loadDogInfo()
    }

    // 반려견 정보 불러오기
    private fun loadDogInfo() {
        dogRepository.getDogs(
            onSuccess = { dogs ->
                val selectedDog = dogs.find { it.id == dogDocumentId }

                if (selectedDog == null) {
                    Toast.makeText(this, "반려견 정보를 찾을 수 없습니다.", Toast.LENGTH_SHORT).show()
                    return@getDogs
                }

                val size = selectedDog.getString("size") ?: ""
                val age = (selectedDog.getLong("age") ?: 0L).toInt()

                val recommendedTime = getRecommendedWalkTime(size, age)
                loadWalkRecords(recommendedTime)
            },
            onFailure = { exception ->
                Toast.makeText(this, exception.message, Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 하루 권장 산책 시간 계산
    private fun getRecommendedWalkTime(size: String, age: Int): Int {
        if (age <= 1) return 15

        return when {
            size.contains("소형") -> if (age >= 10) 20 else 30
            size.contains("중형") -> if (age >= 9) 30 else 45
            size.contains("대형") -> if (age >= 8) 30 else 60
            else -> 30
        }
    }

    // 산책 기록 불러오기
    private fun loadWalkRecords(recommendedTime: Int) {
        walkRepository.getWalks(
            dogDocumentId,
            onSuccess = { walks ->
                updateWeeklyGraph(walks, recommendedTime)
            },
            onFailure = { exception ->
                Toast.makeText(this, exception.message, Toast.LENGTH_SHORT).show()
            }
        )
    }

    // 이번 주 산책 그래프 업데이트
    private fun updateWeeklyGraph(
        walks: List<DocumentSnapshot>,
        recommendedTime: Int
    ) {
        val calendar = Calendar.getInstance()
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        val daysFromMonday = (dayOfWeek + 5) % 7

        calendar.add(Calendar.DAY_OF_MONTH, -daysFromMonday)
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)

        val weekStart = calendar.timeInMillis
        calendar.add(Calendar.DAY_OF_MONTH, 7)
        val nextWeekStart = calendar.timeInMillis

        val dailyWalkTimes = LongArray(7)

        walks.forEach { document ->
            val startTime = document.getLong("startTime") ?: 0L
            val duration = document.getLong("duration") ?: 0L

            if (startTime >= weekStart && startTime < nextWeekStart) {
                val recordCalendar = Calendar.getInstance()
                recordCalendar.timeInMillis = startTime
                val index = (recordCalendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
                dailyWalkTimes[index] += duration
            }
        }

        val progressIds = intArrayOf(
            R.id.progressMon,
            R.id.progressTue,
            R.id.progressWed,
            R.id.progressThu,
            R.id.progressFri,
            R.id.progressSat,
            R.id.progressSun
        )

        val textIds = intArrayOf(
            R.id.txtMon,
            R.id.txtTue,
            R.id.txtWed,
            R.id.txtThu,
            R.id.txtFri,
            R.id.txtSat,
            R.id.txtSun
        )

        var weeklyTotal = 0L

        for (i in 0 until 7) {
            val minutes = dailyWalkTimes[i] / 60000.0
            weeklyTotal += dailyWalkTimes[i]

            val progressBar = findViewById<ProgressBar>(progressIds[i])
            val timeText = findViewById<TextView>(textIds[i])

            val rate = if (recommendedTime > 0) {
                ((minutes / recommendedTime) * 100)
                    .toInt()
                    .coerceAtMost(100)
            } else {
                0
            }

            progressBar.progress = rate
            timeText.text = String.format("%.2f분", minutes)
        }

        val totalMinutes = weeklyTotal / 60000.0
        txtWeeklyTotal.text =
            String.format("이번 주 총 산책 시간 %.2f분", totalMinutes)
    }
}