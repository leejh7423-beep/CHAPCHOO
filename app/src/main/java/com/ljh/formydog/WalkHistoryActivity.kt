package com.ljh.formydog

import android.content.Intent
import android.os.Bundle
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.DocumentSnapshot
import com.ljh.formydog.data.DogFirestoreRepository
import com.ljh.formydog.data.WalkActivity
import com.ljh.formydog.data.WalkFirestoreRepository
import java.util.Calendar
import java.util.Locale

class WalkHistoryActivity : AppCompatActivity() {

    private val dogRepository = DogFirestoreRepository()
    private val walkRepository = WalkFirestoreRepository()

    // 화면에 표시할 글자
    private lateinit var historyDogName: TextView
    private lateinit var weeklyTotalTime: TextView

    // 현재 선택한 반려견 정보
    private var dogId = ""
    private var dogName = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_walk_history)

        // 화면에 있는 글자 연결
        historyDogName = findViewById(R.id.txtHistoryDogName)
        weeklyTotalTime = findViewById(R.id.txtWeeklyTotal)

        // 마지막으로 선택한 반려견 정보 가져오기
        val savedInfo = getSharedPreferences("DogInfo", MODE_PRIVATE)

        dogId = intent.getStringExtra("dogDocumentId")
            ?: savedInfo.getString("dogDocumentId", "") ?: ""

        dogName = intent.getStringExtra("dogName")
            ?: savedInfo.getString("dogName", "") ?: ""

        // 반려견을 선택하지 않았다면 이전 화면으로 돌아가기
        if (dogId.isEmpty()) {
            Toast.makeText(
                this,
                "반려견을 먼저 선택해주세요.",
                Toast.LENGTH_SHORT
            ).show()

            finish()
            return
        }

        // 선택한 반려견 이름 표시
        historyDogName.text = "${dogName}의 산책 기록"

        // 뒤로 가기 버튼
        val backButton = findViewById<TextView>(R.id.btnBack)

        backButton.setOnClickListener {
            finish()
        }

        // 화면 아래쪽 메뉴 연결
        setupBottomNavigation()

        // 반려견 정보와 산책 기록 불러오기
        loadWalkRecords()
    }

    // 화면 아래쪽 메뉴를 눌렀을 때 이동하기
    private fun setupBottomNavigation() {

        val homeMenu = findViewById<TextView>(R.id.navHome)
        val walkMenu = findViewById<TextView>(R.id.navWalk)
        val calendarMenu = findViewById<TextView>(R.id.navCalendar)

        // 홈 화면으로 이동
        homeMenu.setOnClickListener {
            val nextScreen = Intent(this, HomeActivity::class.java)
            startActivity(nextScreen)
            finish()
        }

        // 산책 화면으로 이동
        walkMenu.setOnClickListener {
            val nextScreen = Intent(this, WalkActivity::class.java)

            nextScreen.putExtra("dogDocumentId", dogId)
            nextScreen.putExtra("dogName", dogName)

            startActivity(nextScreen)
            finish()
        }

        // 캘린더 화면으로 이동
        calendarMenu.setOnClickListener {
            val nextScreen = Intent(this, CalendarActivity::class.java)
            startActivity(nextScreen)
            finish()
        }
    }

    // 선택한 반려견 정보와 산책 기록 불러오기
    private fun loadWalkRecords() {

        dogRepository.getDogs(
            onSuccess = { dogList ->

                // 선택한 반려견 찾기
                val selectedDog = dogList.find {
                    it.id == dogId
                }

                if (selectedDog == null) {
                    Toast.makeText(
                        this,
                        "반려견 정보를 찾을 수 없습니다.",
                        Toast.LENGTH_SHORT
                    ).show()

                    return@getDogs
                }

                // 반려견의 크기와 나이 가져오기
                val dogSize = selectedDog.getString("size") ?: ""
                val dogAge = (selectedDog.getLong("age") ?: 0L).toInt()

                // 사용자가 직접 설정한 하루 산책 시간 가져오기
                val savedGoalTime =
                    (selectedDog.getLong("dailyGoalMinutes") ?: 0L).toInt()

                // 직접 설정한 시간이 있으면 사용하고, 없으면 자동 계산
                val recommendedTime = if (savedGoalTime > 0) {
                    savedGoalTime
                } else {
                    getRecommendedWalkTime(dogSize, dogAge)
                }

                // 산책 기록 불러오기
                loadWalkRecordsFromFirestore(recommendedTime)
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

    // 반려견의 크기와 나이에 따라 하루 권장 산책 시간 정하기
    private fun getRecommendedWalkTime(
        dogSize: String,
        dogAge: Int
    ): Int {

        // 1살 이하인 강아지
        if (dogAge <= 1) return 15

        return when {
            // 소형견
            dogSize.contains("소형") ->
                if (dogAge >= 10) 20 else 30

            // 중형견
            dogSize.contains("중형") ->
                if (dogAge >= 9) 30 else 45

            // 대형견
            dogSize.contains("대형") ->
                if (dogAge >= 8) 30 else 60

            // 크기를 알 수 없는 경우
            else -> 30
        }
    }

    // 선택한 반려견의 산책 기록 불러오기
    private fun loadWalkRecordsFromFirestore(
        recommendedTime: Int
    ) {

        walkRepository.getWalks(
            dogId,

            onSuccess = { walkList ->

                // 이번 주 산책 기록 그래프 표시
                updateWeeklyGraph(walkList, recommendedTime)
            },

            onFailure = { error ->

                Toast.makeText(
                    this,
                    error.message ?: "산책 기록을 불러오지 못했습니다.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    // 이번 주 월요일부터 일요일까지 산책 시간 계산하기
    private fun updateWeeklyGraph(
        walkList: List<DocumentSnapshot>,
        recommendedTime: Int
    ) {

        val calendar = Calendar.getInstance()

        // 이번 주 월요일 날짜 구하기
        val today = calendar.get(Calendar.DAY_OF_WEEK)
        val daysFromMonday = (today + 5) % 7

        calendar.add(Calendar.DAY_OF_MONTH, -daysFromMonday)

        // 월요일 0시로 맞추기
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)

        val mondayTime = calendar.timeInMillis

        // 다음 주 월요일 날짜 구하기
        calendar.add(Calendar.DAY_OF_MONTH, 7)

        val nextMondayTime = calendar.timeInMillis

        // 월요일부터 일요일까지 산책 시간 저장하기
        val dailyWalkTimes = LongArray(7)

        walkList.forEach { walk ->

            val startTime = walk.getLong("startTime") ?: 0L
            val duration = walk.getLong("duration") ?: 0L

            // 이번 주에 기록한 산책인지 확인
            if (startTime >= mondayTime && startTime < nextMondayTime) {

                val walkDate = Calendar.getInstance()
                walkDate.timeInMillis = startTime

                // 산책한 요일 찾기
                val dayIndex =
                    (walkDate.get(Calendar.DAY_OF_WEEK) + 5) % 7

                dailyWalkTimes[dayIndex] += duration
            }
        }

        // 요일별 막대그래프 연결
        val progressIds = intArrayOf(
            R.id.progressMon,
            R.id.progressTue,
            R.id.progressWed,
            R.id.progressThu,
            R.id.progressFri,
            R.id.progressSat,
            R.id.progressSun
        )

        // 요일별 산책 시간 글자 연결
        val textIds = intArrayOf(
            R.id.txtMon,
            R.id.txtTue,
            R.id.txtWed,
            R.id.txtThu,
            R.id.txtFri,
            R.id.txtSat,
            R.id.txtSun
        )

        // 요일별 달성률 글자 연결
        val achievementTextIds = intArrayOf(
            R.id.txtMonAchievement,
            R.id.txtTueAchievement,
            R.id.txtWedAchievement,
            R.id.txtThuAchievement,
            R.id.txtFriAchievement,
            R.id.txtSatAchievement,
            R.id.txtSunAchievement
        )

        // 하루 권장 산책 시간을 밀리초로 바꾸기
        val recommendedTimeMillis = recommendedTime * 60000L

        var totalWalkTime = 0L

        // 월요일부터 일요일까지 차례대로 표시
        for (i in 0 until 7) {

            val walkTime = dailyWalkTimes[i]

            // 이번 주 전체 산책 시간 더하기
            totalWalkTime += walkTime

            // 하루 권장 산책 시간 대비 달성률 계산
            val achievement = if (recommendedTimeMillis > 0L) {
                ((walkTime.toDouble() / recommendedTimeMillis) * 100)
                    .coerceAtMost(100.0)
            } else {
                0.0
            }

            val progressBar =
                findViewById<ProgressBar>(progressIds[i])

            val timeText =
                findViewById<TextView>(textIds[i])

            val achievementText =
                findViewById<TextView>(achievementTextIds[i])

            // 그래프에 달성률 반영
            // ProgressBar는 정수만 사용하므로 정수로 변환
            progressBar.progress = achievement.toInt()

            // 실제 산책 시간 표시
            val minutes = walkTime / 60000.0

            timeText.text = String.format(
                Locale.getDefault(),
                "%.2f분",
                minutes
            )

            // 달성률을 소수점 둘째 자리까지 표시
            achievementText.text = String.format(
                Locale.getDefault(),
                "%.2f%%",
                achievement
            )
        }

        // 이번 주 전체 산책 시간 계산
        val totalMinutes = totalWalkTime / 60000.0

        weeklyTotalTime.text = String.format(
            Locale.getDefault(),
            "이번 주 총 산책 시간 %.2f분",
            totalMinutes
        )
    }
}
