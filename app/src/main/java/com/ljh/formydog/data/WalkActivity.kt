package com.ljh.formydog.data

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.Button
import android.widget.Chronometer
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.card.MaterialCardView
import com.ljh.formydog.CalendarActivity
import com.ljh.formydog.HomeActivity
import com.ljh.formydog.R
import com.ljh.formydog.WalkTrackingService
import java.io.File
import java.util.Calendar
import java.util.Locale

class WalkActivity : AppCompatActivity() {

    private val repository = WalkFirestoreRepository()
    private val dogRepository = DogFirestoreRepository()

    // 반려견 정보
    private var dogDocumentId = ""
    private var dogName = ""

    // 산책 시간과 거리
    private var startTime = 0L
    private var elapsedWalkTime = 0L
    private var totalDistance = 0f
    private var isWalking = false

    // 화면 요소 (시작/일시정지 통합 버튼 + 종료 버튼)
    private lateinit var txtWalkDistance: TextView
    private lateinit var chronometer: Chronometer
    private lateinit var btnStart: Button
    private lateinit var btnEnd: Button

    // 오늘의 산책 목표 화면 요소
    private lateinit var txtWalkRecommendedTime: TextView
    private lateinit var txtWalkTodayTime: TextView
    private lateinit var txtWalkTodayDistance: TextView
    private lateinit var txtWalkTodayAchievement: TextView
    private lateinit var progressWalkToday: ProgressBar

    private var recommendedTime = 30
    private var todayWalkTime = 0L
    private var todayWalkDistance = 0.0

    // 서비스 측정 결과 수신
    private val trackingReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context?, intent: Intent?) {

            if (intent?.action != WalkTrackingService.ACTION_UPDATE) {
                return
            }

            elapsedWalkTime = intent.getLongExtra(
                WalkTrackingService.EXTRA_ELAPSED_TIME,
                elapsedWalkTime
            )

            totalDistance = intent.getFloatExtra(
                WalkTrackingService.EXTRA_DISTANCE,
                totalDistance
            )

            updateDistanceText()
            updateTodayGoal()
        }
    }

    // 위치 권한 요청
    private val locationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->

            val fineGranted =
                permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true

            val coarseGranted =
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

            if (fineGranted || coarseGranted) {
                startWalking()
            } else {
                Toast.makeText(
                    this,
                    "거리 측정을 위해 위치 권한이 필요합니다.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    // 알림 권한 요청
    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->

            if (isGranted) {
                Toast.makeText(
                    this,
                    "산책 측정 알림이 허용되었습니다.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_walk)

        // Android 13 이상 알림 권한 요청
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(
                    Manifest.permission.POST_NOTIFICATIONS
                )
            }
        }

        // 화면 요소 연결
        chronometer = findViewById(R.id.chronometer)
        btnStart = findViewById(R.id.btnStartWalk)
        btnEnd = findViewById(R.id.btnEndWalk)
        txtWalkDistance = findViewById(R.id.txtWalkDistance)

        val txtWalkDog = findViewById<TextView?>(R.id.txtWalkDog)
        txtWalkDog?.visibility = View.GONE

        txtWalkRecommendedTime = findViewById(R.id.txtWalkRecommendedTime)
        txtWalkTodayTime = findViewById(R.id.txtWalkTodayTime)
        txtWalkTodayDistance = findViewById(R.id.txtWalkTodayDistance)
        txtWalkTodayAchievement = findViewById(R.id.txtWalkTodayAchievement)
        progressWalkToday = findViewById(R.id.progressWalkToday)

        // 선택한 반려견 정보 불러오기
        val prefs = getSharedPreferences("DogInfo", MODE_PRIVATE)

        dogDocumentId =
            intent.getStringExtra("dogDocumentId")
                ?: prefs.getString("dogDocumentId", "") ?: ""

        dogName =
            intent.getStringExtra("dogName")
                ?: prefs.getString("dogName", "") ?: ""

        // 상단 메뉴 반려견 프로필 연결
        updateTopDogProfile()

        // 하단 메뉴 (MaterialCardView / TextView 모두 안전하게 동작하도록 View로 연결)
        val navHome = findViewById<View>(R.id.navHome)
        val navWalk = findViewById<View>(R.id.navWalk)
        val navCalendar = findViewById<View>(R.id.navCalendar)

        // 현재 화면(산책) 탭 활성화 스타일 적용
        (navHome as? MaterialCardView)?.setCardBackgroundColor(Color.TRANSPARENT)
        findViewById<TextView?>(R.id.tvHome)?.setTextColor(Color.parseColor("#7A7F7B"))
        (navWalk as? MaterialCardView)?.setCardBackgroundColor(Color.parseColor("#355E47"))
        findViewById<TextView?>(R.id.tvWalk)?.setTextColor(Color.WHITE)
        (navCalendar as? MaterialCardView)?.setCardBackgroundColor(Color.TRANSPARENT)
        findViewById<TextView?>(R.id.tvCalendar)?.setTextColor(Color.parseColor("#7A7F7B"))

        navHome.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
            startActivity(intent)
        }

        navWalk.setOnClickListener {
            Toast.makeText(
                this,
                "현재 산책 화면입니다.",
                Toast.LENGTH_SHORT
            ).show()
        }

        navCalendar.setOnClickListener {
            startActivity(
                Intent(this, CalendarActivity::class.java)
            )
        }

        // 초기 버튼 상태
        btnStart.isEnabled = true
        btnStart.text = "산책 시작하기"
        btnEnd.isEnabled = false

        updateDistanceText()
        loadTodayGoal()

        chronometer.setOnChronometerTickListener {
            updateTodayGoal()
        }

        // 산책 시작 / 일시정지 토글 버튼
        btnStart.setOnClickListener {
            if (isWalking) {
                pauseWalking()
                return@setOnClickListener
            }

            if (dogDocumentId.isEmpty()) {
                Toast.makeText(
                    this,
                    "먼저 홈 화면에서 강아지를 선택해주세요.",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            if (hasLocationPermission()) {
                startWalking()
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }

        // 산책 종료
        btnEnd.setOnClickListener {

            if (isWalking) {
                elapsedWalkTime =
                    SystemClock.elapsedRealtime() - chronometer.base
            }

            chronometer.stop()

            // GPS 측정 서비스 종료
            stopService(
                Intent(this, WalkTrackingService::class.java)
            )

            val endTime = System.currentTimeMillis()
            val duration = elapsedWalkTime
            val distanceMeters = totalDistance.toDouble()

            isWalking = false

            btnStart.isEnabled = true
            btnStart.text = "산책 시작하기"
            btnEnd.isEnabled = false

            // Firestore에 산책 기록 저장
            if (startTime != 0L) {
                repository.saveWalk(
                    dogDocumentId = dogDocumentId,
                    dogName = dogName,
                    startTime = startTime,
                    endTime = endTime,
                    duration = duration,
                    distanceMeters = distanceMeters,

                    onSuccess = {
                        Toast.makeText(
                            this,
                            "산책 기록이 저장되었습니다.",
                            Toast.LENGTH_SHORT
                        ).show()

                        loadTodayWalkRecords()
                    },

                    onFailure = { error ->
                        Toast.makeText(
                            this,
                            "산책 기록 저장 실패: ${error.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                )
            }

            // 측정 데이터 초기화
            elapsedWalkTime = 0L
            totalDistance = 0f
            startTime = 0L

            val trackingPrefs = getSharedPreferences(
                WalkTrackingService.PREF_NAME,
                MODE_PRIVATE
            )
            trackingPrefs.edit().clear().apply()

            chronometer.base = SystemClock.elapsedRealtime()

            updateDistanceText()
            updateTodayGoal()
        }
    }

    // 상단바 반려견 프로필 갱신
    private fun updateTopDogProfile() {
        val txtTopDogName = findViewById<TextView?>(R.id.txtTopDogName)
        val imgTopDogPhoto = findViewById<ImageView?>(R.id.imgTopDogPhoto)
        val txtTopDogDefault = findViewById<TextView?>(R.id.txtTopDogDefault)

        if (txtTopDogName != null && imgTopDogPhoto != null && txtTopDogDefault != null) {
            if (dogDocumentId.isEmpty() || dogName.isEmpty()) {
                txtTopDogName.text = "반려견 없음"
                imgTopDogPhoto.visibility = View.GONE
                txtTopDogDefault.visibility = View.VISIBLE
            } else {
                txtTopDogName.text = dogName
                val topImageFile = File(filesDir, "dog_profiles/$dogDocumentId.jpg")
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
    }

    // 서비스 시작 또는 재시작
    private fun startWalking() {

        if (startTime == 0L) {
            startTime = System.currentTimeMillis()
        }

        chronometer.base =
            SystemClock.elapsedRealtime() - elapsedWalkTime

        chronometer.start()

        isWalking = true

        val serviceIntent = Intent(
            this,
            WalkTrackingService::class.java
        ).apply {
            action = WalkTrackingService.ACTION_START

            putExtra(
                WalkTrackingService.EXTRA_ELAPSED_TIME,
                elapsedWalkTime
            )

            putExtra(
                WalkTrackingService.EXTRA_DISTANCE,
                totalDistance
            )

            putExtra(
                WalkTrackingService.EXTRA_START_TIME,
                startTime
            )
        }

        try {
            ContextCompat.startForegroundService(
                this,
                serviceIntent
            )
        } catch (e: Exception) {
            chronometer.stop()
            isWalking = false

            Toast.makeText(
                this,
                "산책 서비스를 시작하지 못했습니다: ${e.message}",
                Toast.LENGTH_LONG
            ).show()

            return
        }

        btnStart.isEnabled = true
        btnStart.text = "산책 일시정지"
        btnEnd.isEnabled = true

        updateTodayGoal()

        Toast.makeText(
            this,
            "산책을 시작합니다.",
            Toast.LENGTH_SHORT
        ).show()
    }

    // 산책 일시정지
    private fun pauseWalking() {

        elapsedWalkTime =
            SystemClock.elapsedRealtime() - chronometer.base

        chronometer.stop()

        val serviceIntent = Intent(
            this,
            WalkTrackingService::class.java
        ).apply {
            action = WalkTrackingService.ACTION_PAUSE
        }

        startService(serviceIntent)

        isWalking = false

        btnStart.isEnabled = true
        btnStart.text = "산책 다시 시작하기"

        updateTodayGoal()

        Toast.makeText(
            this,
            "산책이 일시정지되었습니다.",
            Toast.LENGTH_SHORT
        ).show()
    }

    // 위치 권한 확인
    private fun hasLocationPermission(): Boolean {

        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return fineGranted || coarseGranted
    }

    // 오늘의 산책 목표 불러오기
    private fun loadTodayGoal() {

        if (dogDocumentId.isEmpty()) return

        dogRepository.getDogs(
            onSuccess = { dogs ->

                val dog = dogs.find {
                    it.id == dogDocumentId
                } ?: return@getDogs

                val size = dog.getString("size") ?: ""
                val age = (dog.getLong("age") ?: 0L).toInt()

                recommendedTime = if (age <= 1) {
                    15
                } else {
                    when {
                        size.contains("소형") ->
                            if (age >= 10) 20 else 30

                        size.contains("중형") ->
                            if (age >= 9) 30 else 45

                        size.contains("대형") ->
                            if (age >= 8) 30 else 60

                        else -> 30
                    }
                }

                txtWalkRecommendedTime.text =
                    "하루 권장 산책 시간 ${recommendedTime}분"

                loadTodayWalkRecords()
            },

            onFailure = { error ->
                Toast.makeText(
                    this,
                    error.message,
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    // 오늘 저장된 산책 기록 합산
    private fun loadTodayWalkRecords() {

        repository.getWalks(
            dogDocumentId,

            onSuccess = { walks ->

                val calendar = Calendar.getInstance()

                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)

                val todayStart = calendar.timeInMillis

                calendar.add(Calendar.DAY_OF_MONTH, 1)

                val tomorrowStart = calendar.timeInMillis

                todayWalkTime = 0L
                todayWalkDistance = 0.0

                walks.forEach { document ->

                    val walkStart =
                        document.getLong("startTime") ?: 0L

                    if (walkStart >= todayStart &&
                        walkStart < tomorrowStart
                    ) {
                        todayWalkTime +=
                            document.getLong("duration") ?: 0L

                        todayWalkDistance +=
                            (document.get("distanceMeters") as? Number)
                                ?.toDouble() ?: 0.0
                    }
                }

                updateTodayGoal()
            },

            onFailure = { error ->
                Toast.makeText(
                    this,
                    error.message,
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    // 오늘의 산책 목표 갱신
    private fun updateTodayGoal() {

        val currentTime = if (isWalking) {
            SystemClock.elapsedRealtime() - chronometer.base
        } else {
            elapsedWalkTime
        }

        val totalTime = todayWalkTime + currentTime

        val totalDistanceToday =
            todayWalkDistance + totalDistance.toDouble()

        val minutes = totalTime / 60000.0
        val distanceKm = totalDistanceToday / 1000.0

        txtWalkTodayTime.text = String.format(
            Locale.KOREA,
            "오늘 산책 시간 %.2f분",
            minutes
        )

        txtWalkTodayDistance.text = String.format(
            Locale.KOREA,
            "오늘 산책 거리 %.2fkm",
            distanceKm
        )

        val rate = ((minutes / recommendedTime) * 100)
            .toInt()
            .coerceIn(0, 100)

        progressWalkToday.progress = rate

        txtWalkTodayAchievement.text =
            "오늘 목표 달성률 ${rate}%"
    }

    // 거리 표시
    private fun updateDistanceText() {

        val distanceKm = totalDistance / 1000f

        txtWalkDistance.text = String.format(
            Locale.KOREA,
            "이동 거리: %.2f km",
            distanceKm
        )
    }

    // 서비스가 화면 밖에서 측정한 값 복원
    private fun restoreTrackingState() {

        val prefs = getSharedPreferences(
            WalkTrackingService.PREF_NAME,
            MODE_PRIVATE
        )

        elapsedWalkTime = prefs.getLong(
            WalkTrackingService.KEY_ELAPSED_TIME,
            0L
        )

        totalDistance = prefs.getFloat(
            WalkTrackingService.KEY_DISTANCE,
            0f
        )

        startTime = prefs.getLong(
            WalkTrackingService.KEY_START_TIME,
            0L
        )

        isWalking = prefs.getBoolean(
            WalkTrackingService.KEY_IS_WALKING,
            false
        )

        if (isWalking) {

            chronometer.base =
                SystemClock.elapsedRealtime() - elapsedWalkTime

            chronometer.start()

            btnStart.isEnabled = true
            btnStart.text = "산책 일시정지"
            btnEnd.isEnabled = true

        } else {

            chronometer.stop()

            chronometer.base =
                SystemClock.elapsedRealtime() - elapsedWalkTime

            btnStart.isEnabled = true
            btnEnd.isEnabled = elapsedWalkTime > 0L

            btnStart.text = if (elapsedWalkTime > 0L) {
                "산책 다시 시작하기"
            } else {
                "산책 시작하기"
            }
        }

        updateDistanceText()
        updateTodayGoal()
    }

    // 화면에 다시 진입했을 때 서비스 데이터 및 상단바 복원
    override fun onResume() {
        super.onResume()
        updateTopDogProfile()
        restoreTrackingState()
    }

    // 화면이 보일 때 서비스 측정 결과 수신
    override fun onStart() {
        super.onStart()

        val filter = IntentFilter(
            WalkTrackingService.ACTION_UPDATE
        )

        ContextCompat.registerReceiver(
            this,
            trackingReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    // 화면이 보이지 않을 때 수신 해제
    override fun onStop() {
        try {
            unregisterReceiver(trackingReceiver)
        } catch (e: IllegalArgumentException) {
            // 이미 해제된 경우
        }

        super.onStop()
    }
}