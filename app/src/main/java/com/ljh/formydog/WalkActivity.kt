package com.ljh.formydog

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.widget.Button
import android.widget.Chronometer
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.ljh.formydog.data.DogFirestoreRepository
import com.ljh.formydog.data.WalkFirestoreRepository
import java.util.Calendar
import java.util.Locale

class WalkActivity : AppCompatActivity() {

    private val repository = WalkFirestoreRepository()
    private val dogRepository = DogFirestoreRepository()

    // 선택한 반려견 정보
    private var dogDocumentId = ""
    private var dogName = ""

    // 산책 시간
    private var startTime = 0L
    private var elapsedWalkTime = 0L
    private var isWalking = false

    // GPS 거리 측정
    private val fusedLocationClient by lazy {
        LocationServices.getFusedLocationProviderClient(this)
    }

    private var previousLocation: Location? = null
    private var totalDistance = 0f

    // 오늘의 산책 목표
    private var recommendedTime = 30
    private var todayWalkTime = 0L
    private var todayWalkDistance = 0.0

    private lateinit var txtWalkDistance: TextView
    private lateinit var chronometer: Chronometer
    private lateinit var btnStart: Button
    private lateinit var btnPause: Button
    private lateinit var btnEnd: Button

    // 오늘의 산책 목표 화면 요소
    private lateinit var txtWalkRecommendedTime: TextView
    private lateinit var txtWalkTodayTime: TextView
    private lateinit var txtWalkTodayDistance: TextView
    private lateinit var txtWalkTodayAchievement: TextView
    private lateinit var progressWalkToday: ProgressBar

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

    // GPS 위치 정보가 전달될 때 실행되는 콜백
    private val locationCallback = object : LocationCallback() {

        override fun onLocationResult(locationResult: LocationResult) {
            super.onLocationResult(locationResult)

            for (location in locationResult.locations) {

                // 정확도가 20m보다 나쁜 위치 정보는 제외
                if (location.hasAccuracy() && location.accuracy > 20f) {
                    continue
                }

                val previous = previousLocation

                if (previous != null) {
                    val distance = previous.distanceTo(location)

                    if (distance >= 1f) {
                        totalDistance += distance
                    }
                }

                previousLocation = location

                updateDistanceText()
                updateTodayGoal()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_walk)

        // 화면 요소 연결
        chronometer = findViewById(R.id.chronometer)
        btnStart = findViewById(R.id.btnStartWalk)
        btnPause = findViewById(R.id.btnPauseWalk)
        btnEnd = findViewById(R.id.btnEndWalk)
        txtWalkDistance = findViewById(R.id.txtWalkDistance)

        // 오늘의 산책 목표 화면 요소 연결
        val txtWalkDog = findViewById<TextView>(R.id.txtWalkDog)
        txtWalkRecommendedTime =
            findViewById(R.id.txtWalkRecommendedTime)
        txtWalkTodayTime =
            findViewById(R.id.txtWalkTodayTime)
        txtWalkTodayDistance =
            findViewById(R.id.txtWalkTodayDistance)
        txtWalkTodayAchievement =
            findViewById(R.id.txtWalkTodayAchievement)
        progressWalkToday =
            findViewById(R.id.progressWalkToday)

        // 디자인에 없는 반려견 이름 표시 영역 숨기기
        txtWalkDog.visibility = View.GONE

        // 하단 메뉴 연결
        val navHome = findViewById<TextView>(R.id.navHome)
        val navWalk = findViewById<TextView>(R.id.navWalk)
        val navCalendar = findViewById<TextView>(R.id.navCalendar)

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
            val intent = Intent(this, CalendarActivity::class.java)
            startActivity(intent)
        }

        // 선택한 반려견 정보 불러오기
        val prefs = getSharedPreferences("DogInfo", MODE_PRIVATE)

        dogDocumentId = intent.getStringExtra("dogDocumentId")
            ?: prefs.getString("dogDocumentId", "") ?: ""

        dogName = intent.getStringExtra("dogName")
            ?: prefs.getString("dogName", "") ?: ""

        // 초기 버튼 상태
        btnPause.isEnabled = false
        btnEnd.isEnabled = false

        updateDistanceText()

        // 오늘의 산책 목표 불러오기
        loadTodayGoal()

        // 타이머가 갱신될 때 목표 시간도 갱신
        chronometer.setOnChronometerTickListener {
            updateTodayGoal()
        }

        // 산책 시작 및 다시 시작 버튼
        btnStart.setOnClickListener {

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

        // 산책 일시정지 버튼
        btnPause.setOnClickListener {

            if (isWalking) {
                elapsedWalkTime =
                    SystemClock.elapsedRealtime() - chronometer.base

                chronometer.stop()
                stopLocationUpdates()
                previousLocation = null

                isWalking = false

                btnStart.isEnabled = true
                btnStart.text = "산책 다시 시작하기"
                btnPause.isEnabled = false

                updateTodayGoal()

                Toast.makeText(
                    this,
                    "산책이 일시정지되었습니다.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        // 산책 종료 버튼
        btnEnd.setOnClickListener {

            if (isWalking) {
                elapsedWalkTime =
                    SystemClock.elapsedRealtime() - chronometer.base
            }

            chronometer.stop()
            stopLocationUpdates()

            val endTime = System.currentTimeMillis()
            val duration = elapsedWalkTime
            val distanceMeters = totalDistance.toDouble()

            isWalking = false

            btnStart.isEnabled = true
            btnStart.text = "산책 시작하기"
            btnPause.isEnabled = false
            btnEnd.isEnabled = false

            // Firestore에 시간과 거리 저장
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

            // 다음 산책을 위해 값 초기화
            elapsedWalkTime = 0L
            totalDistance = 0f
            previousLocation = null
            startTime = 0L

            chronometer.base = SystemClock.elapsedRealtime()
            updateDistanceText()
            updateTodayGoal()
        }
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

    // 오늘의 산책 목표 화면 갱신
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
        txtWalkTodayAchievement.text = "오늘 목표 달성률 ${rate}%"
    }

    // 산책 시작 또는 재시작
    private fun startWalking() {

        if (startTime == 0L) {
            startTime = System.currentTimeMillis()
        }

        chronometer.base =
            SystemClock.elapsedRealtime() - elapsedWalkTime

        chronometer.start()
        isWalking = true

        startLocationUpdates()

        btnStart.isEnabled = false
        btnPause.isEnabled = true
        btnPause.text = "산책 일시정지"
        btnEnd.isEnabled = true

        updateTodayGoal()

        Toast.makeText(
            this,
            "산책을 시작합니다.",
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

    // GPS 위치 업데이트 시작
    private fun startLocationUpdates() {

        if (!hasLocationPermission()) return

        previousLocation = null

        // 5초 간격으로 위치 업데이트 요청
        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            5000L
        )
            .setMinUpdateIntervalMillis(5000L)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            Toast.makeText(
                this,
                "위치 권한을 확인해주세요.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // GPS 위치 업데이트 중단
    private fun stopLocationUpdates() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }

    // 누적 거리 화면 표시
    private fun updateDistanceText() {

        val distanceKm = totalDistance / 1000f

        txtWalkDistance.text = String.format(
            Locale.KOREA,
            "이동 거리: %.2f km",
            distanceKm
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        stopLocationUpdates()
    }
}
