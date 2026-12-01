package com.ljh.formydog.data

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.widget.Button
import android.widget.Chronometer
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.ljh.formydog.CalendarActivity
import com.ljh.formydog.HomeActivity
import com.ljh.formydog.R
import com.ljh.formydog.WalkTrackingService
import java.util.Calendar
import java.util.Locale

class WalkActivity : AppCompatActivity() {

    private val walkRepository = WalkFirestoreRepository()
    private val dogRepository = DogFirestoreRepository()

    // 현재 선택한 반려견 정보
    private var dogId = ""
    private var dogName = ""

    // 산책 시간과 거리
    private var startTime = 0L
    private var walkTime = 0L
    private var walkDistance = 0f
    private var walking = false

    // 화면에 표시할 내용
    private lateinit var walkDistanceText: TextView
    private lateinit var dogNameText: TextView
    private lateinit var walkTimer: Chronometer

    private lateinit var startButton: Button
    private lateinit var endButton: Button

    private lateinit var goalTimeText: TextView
    private lateinit var todayTimeText: TextView
    private lateinit var todayDistanceText: TextView
    private lateinit var goalPercentText: TextView
    private lateinit var goalProgress: ProgressBar

    // 하루 권장 산책 시간과 오늘 산책 기록
    private var goalTime = 30
    private var todayTime = 0L
    private var todayDistance = 0.0

    // 방송 수신 등록 여부
    private var receiverRegistered = false

    // 산책 서비스에서 보내주는 시간과 거리 받기
    private val walkReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context?, intent: Intent?) {

            if (intent?.action != WalkTrackingService.ACTION_UPDATE) {
                return
            }

            // 서비스에서 전달한 최신 시간 가져오기
            walkTime = intent.getLongExtra(
                WalkTrackingService.EXTRA_ELAPSED_TIME,
                walkTime
            )

            // 서비스에서 전달한 최신 거리 가져오기
            walkDistance = intent.getFloatExtra(
                WalkTrackingService.EXTRA_DISTANCE,
                walkDistance
            )

            // 화면 즉시 갱신
            showDistance()
            showTodayGoal()
        }
    }

    // 위치 권한 허용 여부 확인하기
    private val locationPermission =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { result ->

            val fineAllowed =
                result[Manifest.permission.ACCESS_FINE_LOCATION] == true

            val coarseAllowed =
                result[Manifest.permission.ACCESS_COARSE_LOCATION] == true

            if (fineAllowed || coarseAllowed) {

                startWalking()

            } else {

                Toast.makeText(
                    this,
                    "산책 거리 측정을 위해 위치 권한이 필요합니다.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    // 알림 권한 확인하기
    private val notificationPermission =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { allowed ->

            if (!allowed) {

                Toast.makeText(
                    this,
                    "산책 알림이 허용되지 않았습니다.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_walk)

        // Android 13 이상이면 알림 권한 요청하기
        if (Build.VERSION.SDK_INT >= 33) {

            if (
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {

                notificationPermission.launch(
                    Manifest.permission.POST_NOTIFICATIONS
                )
            }
        }

        walkTimer = findViewById(R.id.chronometer)

        // 산책 시간을 시:분:초 형식으로 표시하기
        walkTimer.setOnChronometerTickListener {

            val elapsedTime =
                SystemClock.elapsedRealtime() - walkTimer.base

            val totalSeconds = elapsedTime / 1000

            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60

            walkTimer.text = String.format(
                Locale.KOREA,
                "%02d:%02d:%02d",
                hours,
                minutes,
                seconds
            )

            showTodayGoal()
        }

        startButton = findViewById(R.id.btnStartWalk)
        endButton = findViewById(R.id.btnEndWalk)

        walkDistanceText = findViewById(R.id.txtWalkDistance)
        dogNameText = findViewById(R.id.txtWalkDog)

        goalTimeText = findViewById(R.id.txtWalkRecommendedTime)
        todayTimeText = findViewById(R.id.txtWalkTodayTime)
        todayDistanceText = findViewById(R.id.txtWalkTodayDistance)
        goalPercentText = findViewById(R.id.txtWalkTodayAchievement)
        goalProgress = findViewById(R.id.progressWalkToday)

        // 화면 아래쪽 메뉴 연결
        val homeMenu = findViewById<TextView>(R.id.navHome)
        val walkMenu = findViewById<TextView>(R.id.navWalk)
        val calendarMenu = findViewById<TextView>(R.id.navCalendar)

        // 홈 메뉴를 누르면 홈 화면으로 이동하기
        homeMenu.setOnClickListener {

            val intent = Intent(this, HomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP

            startActivity(intent)
        }

        // 현재 산책 화면에서는 이동하지 않기
        walkMenu.setOnClickListener {

            Toast.makeText(
                this,
                "현재 산책 화면입니다.",
                Toast.LENGTH_SHORT
            ).show()
        }

        // 캘린더 메뉴를 누르면 캘린더 화면으로 이동하기
        calendarMenu.setOnClickListener {

            startActivity(
                Intent(this, CalendarActivity::class.java)
            )
        }

        // 마지막으로 선택한 반려견 정보 가져오기
        val dogPrefs = getSharedPreferences(
            "DogInfo",
            MODE_PRIVATE
        )

        dogId = intent.getStringExtra("dogDocumentId")
            ?: dogPrefs.getString("dogDocumentId", "") ?: ""

        dogName = intent.getStringExtra("dogName")
            ?: dogPrefs.getString("dogName", "") ?: ""

        // 선택한 반려견 이름 표시하기
        if (dogName.isNotBlank()) {

            dogNameText.text = "🐾 ${dogName}의 오늘의 산책 목표"

        } else {

            dogNameText.text = "🐾 오늘의 산책 목표"
        }

        startButton.text = "산책 시작하기"
        endButton.isEnabled = false

        showDistance()
        loadGoalTime()

        // 산책 시작 또는 일시정지 버튼
        startButton.setOnClickListener {

            if (dogId.isEmpty()) {

                Toast.makeText(
                    this,
                    "먼저 홈 화면에서 반려견을 선택해주세요.",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            if (walking) {

                pauseWalking()

            } else {

                if (hasLocationPermission()) {

                    startWalking()

                } else {

                    locationPermission.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            }
        }

        // 산책 종료 버튼
        endButton.setOnClickListener {

            endWalking()
        }
    }

    // 산책 시작하거나 다시 시작하기
    private fun startWalking() {

        if (startTime == 0L) {
            startTime = System.currentTimeMillis()
        }

        // 이전 산책 시간에 이어서 측정하기
        walkTimer.base =
            SystemClock.elapsedRealtime() - walkTime

        walkTimer.start()
        walking = true

        // 산책 측정 서비스 시작하기
        val serviceIntent = Intent(
            this,
            WalkTrackingService::class.java
        ).apply {

            action = WalkTrackingService.ACTION_START

            putExtra(
                WalkTrackingService.EXTRA_ELAPSED_TIME,
                walkTime
            )

            putExtra(
                WalkTrackingService.EXTRA_DISTANCE,
                walkDistance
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

            walkTimer.stop()
            walking = false

            Toast.makeText(
                this,
                "산책을 시작하지 못했습니다: ${e.message}",
                Toast.LENGTH_LONG
            ).show()

            return
        }

        startButton.text = "산책 일시정지"

        startButton.backgroundTintList =
            android.content.res.ColorStateList.valueOf(
                android.graphics.Color.parseColor("#E6B566")
            )

        endButton.isEnabled = true

        showTodayGoal()

        Toast.makeText(
            this,
            "산책을 시작합니다.",
            Toast.LENGTH_SHORT
        ).show()
    }

    // 산책 잠시 멈추기
    private fun pauseWalking() {

        walkTime =
            SystemClock.elapsedRealtime() - walkTimer.base

        walkTimer.stop()

        // 산책 측정 서비스에 일시정지 알리기
        val serviceIntent = Intent(
            this,
            WalkTrackingService::class.java
        ).apply {

            action = WalkTrackingService.ACTION_PAUSE
        }

        startService(serviceIntent)

        walking = false

        startButton.text = "산책 다시 시작하기"

        startButton.backgroundTintList =
            android.content.res.ColorStateList.valueOf(
                android.graphics.Color.parseColor("#C9E5BC")
            )

        showTodayGoal()

        Toast.makeText(
            this,
            "산책이 일시정지되었습니다.",
            Toast.LENGTH_SHORT
        ).show()
    }

    // 산책 끝내고 기록 저장하기
    private fun endWalking() {

        if (walking) {

            walkTime =
                SystemClock.elapsedRealtime() - walkTimer.base
        }

        walkTimer.stop()

        // 산책 측정 서비스 종료하기
        stopService(
            Intent(this, WalkTrackingService::class.java)
        )

        val endTime = System.currentTimeMillis()
        val distance = walkDistance.toDouble()

        walking = false

        startButton.isEnabled = true
        startButton.text = "산책 시작하기"

        startButton.backgroundTintList =
            android.content.res.ColorStateList.valueOf(
                android.graphics.Color.parseColor("#C9E5BC")
            )

        endButton.isEnabled = false

        // 산책 기록 저장하기
        if (startTime != 0L) {

            walkRepository.saveWalk(
                dogDocumentId = dogId,
                dogName = dogName,
                startTime = startTime,
                endTime = endTime,
                duration = walkTime,
                distanceMeters = distance,

                onSuccess = {

                    Toast.makeText(
                        this,
                        "산책 기록이 저장되었습니다.",
                        Toast.LENGTH_SHORT
                    ).show()

                    loadTodayWalks()
                },

                onFailure = { error ->

                    Toast.makeText(
                        this,
                        "기록 저장에 실패했습니다: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }

        // 다음 산책을 위해 시간과 거리 초기화하기
        walkTime = 0L
        walkDistance = 0f
        startTime = 0L

        val walkPrefs = getSharedPreferences(
            WalkTrackingService.PREF_NAME,
            MODE_PRIVATE
        )

        walkPrefs.edit().clear().apply()

        walkTimer.base = SystemClock.elapsedRealtime()

        showDistance()
        showTodayGoal()
    }

    // 위치 권한이 있는지 확인하기
    private fun hasLocationPermission(): Boolean {

        val fineAllowed = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarseAllowed = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return fineAllowed || coarseAllowed
    }

    // 반려견에게 설정된 하루 산책 시간 가져오기
    private fun loadGoalTime() {

        if (dogId.isEmpty()) return

        dogRepository.getDogs(

            onSuccess = { dogs ->

                // 현재 선택한 반려견 찾기
                val dog = dogs.find {
                    it.id == dogId
                } ?: return@getDogs

                val size = dog.getString("size") ?: ""
                val age = (dog.getLong("age") ?: 0L).toInt()

                // 홈 화면에서 사용자가 설정한 시간이 있는지 확인
                val savedGoalTime =
                    (dog.get("dailyGoalMinutes") as? Number)?.toInt()

                // 설정한 시간이 있으면 사용하고, 없으면 자동으로 계산
                goalTime = if (savedGoalTime != null && savedGoalTime > 0) {

                    savedGoalTime

                } else {

                    // 반려견의 나이와 크기에 따라 권장 시간 계산
                    if (age <= 1) {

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
                }

                // 산책 화면에 권장 시간 표시
                goalTimeText.text =
                    "하루 권장 산책 시간 ${goalTime}분"

                // 오늘 산책 기록 불러오기
                loadTodayWalks()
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

    // 오늘 산책한 시간과 거리 가져오기
    private fun loadTodayWalks() {

        walkRepository.getWalks(
            dogId,

            onSuccess = { walks ->

                val calendar = Calendar.getInstance()

                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)

                val todayStart = calendar.timeInMillis

                calendar.add(Calendar.DAY_OF_MONTH, 1)

                val tomorrowStart = calendar.timeInMillis

                todayTime = 0L
                todayDistance = 0.0

                walks.forEach { record ->

                    val walkStart =
                        record.getLong("startTime") ?: 0L

                    if (
                        walkStart >= todayStart &&
                        walkStart < tomorrowStart
                    ) {

                        todayTime +=
                            record.getLong("duration") ?: 0L

                        todayDistance +=
                            (record.get("distanceMeters") as? Number)
                                ?.toDouble() ?: 0.0
                    }
                }

                showTodayGoal()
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

    // 오늘 산책 시간과 거리, 목표 달성률 보여주기
    private fun showTodayGoal() {

        val currentWalkTime = if (walking) {

            SystemClock.elapsedRealtime() - walkTimer.base

        } else {

            walkTime
        }

        val totalTime = todayTime + currentWalkTime

        val totalDistanceToday =
            todayDistance + walkDistance.toDouble()

        // 산책 시간을 시, 분, 초로 나누기
        val totalSeconds = totalTime / 1000

        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60

        // 오늘 산책 시간을 시:분:초 형식으로 표시하기
        todayTimeText.text = String.format(
            Locale.KOREA,
            "오늘 산책 시간 %02d:%02d:%02d",
            hours,
            minutes,
            seconds
        )

        // 오늘 산책 거리 표시하기
        val distanceKm = totalDistanceToday / 1000.0

        todayDistanceText.text = String.format(
            Locale.KOREA,
            "오늘 산책 거리 %.2fkm",
            distanceKm
        )

        // 목표 달성률 계산하기
        val percent = if (goalTime > 0) {

            (
                    (totalTime.toDouble() / (goalTime * 60000L)) * 100.0
                    ).coerceIn(0.0, 100.0)

        } else {

            0.0
        }

        // ProgressBar는 정수만 사용하므로 정수로 변환
        goalProgress.progress = percent.toInt()

        // 화면에는 소수점 둘째 자리까지 표시
        goalPercentText.text = String.format(
            Locale.KOREA,
            "오늘 목표 달성률 %.2f%%",
            percent
        )
    }

    // 현재까지 걸은 거리 보여주기
    private fun showDistance() {

        val distanceKm = walkDistance / 1000f

        walkDistanceText.text = String.format(
            Locale.KOREA,
            "이동 거리: %.2f km",
            distanceKm
        )
    }

    // 휴대폰에 저장된 산책 정보 불러오기
    private fun loadSavedWalk() {

        val walkPrefs = getSharedPreferences(
            WalkTrackingService.PREF_NAME,
            MODE_PRIVATE
        )

        // 서비스가 저장한 최신 산책 시간 가져오기
        walkTime = walkPrefs.getLong(
            WalkTrackingService.KEY_ELAPSED_TIME,
            0L
        )

        // 서비스가 저장한 최신 산책 거리 가져오기
        walkDistance = walkPrefs.getFloat(
            WalkTrackingService.KEY_DISTANCE,
            0f
        )

        startTime = walkPrefs.getLong(
            WalkTrackingService.KEY_START_TIME,
            0L
        )

        walking = walkPrefs.getBoolean(
            WalkTrackingService.KEY_IS_WALKING,
            false
        )

        if (walking) {

            walkTimer.base =
                SystemClock.elapsedRealtime() - walkTime

            walkTimer.start()

            startButton.isEnabled = true
            startButton.text = "산책 일시정지"

            startButton.backgroundTintList =
                android.content.res.ColorStateList.valueOf(
                    android.graphics.Color.parseColor("#E6B566")
                )

            endButton.isEnabled = true

        } else {

            walkTimer.stop()

            walkTimer.base =
                SystemClock.elapsedRealtime() - walkTime

            startButton.isEnabled = true

            startButton.text = if (walkTime > 0L) {
                "산책 다시 시작하기"
            } else {
                "산책 시작하기"
            }

            startButton.backgroundTintList =
                android.content.res.ColorStateList.valueOf(
                    android.graphics.Color.parseColor("#C9E5BC")
                )

            endButton.isEnabled = walkTime > 0L
        }

        // 저장된 최신 거리와 시간 화면에 반영
        showDistance()
        showTodayGoal()
    }

    // 산책 화면으로 돌아오면 저장된 정보 불러오기
    override fun onResume() {
        super.onResume()

        loadSavedWalk()
    }

    // 산책 서비스에서 보내는 정보 받기
    override fun onStart() {
        super.onStart()

        if (!receiverRegistered) {

            val filter = IntentFilter(
                WalkTrackingService.ACTION_UPDATE
            )

            ContextCompat.registerReceiver(
                this,
                walkReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )

            receiverRegistered = true
        }
    }

    // 화면을 벗어나면 정보 받는 기능 해제하기
    override fun onStop() {

        if (receiverRegistered) {

            unregisterReceiver(walkReceiver)
            receiverRegistered = false
        }

        super.onStop()
    }
}
