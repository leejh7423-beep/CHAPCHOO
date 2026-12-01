package com.ljh.formydog

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

class WalkTrackingService : Service() {

    companion object {

        const val ACTION_START = "com.ljh.formydog.ACTION_START"
        const val ACTION_PAUSE = "com.ljh.formydog.ACTION_PAUSE"
        const val ACTION_STOP = "com.ljh.formydog.ACTION_STOP"
        const val ACTION_UPDATE = "com.ljh.formydog.ACTION_UPDATE"

        const val EXTRA_ELAPSED_TIME = "elapsedTime"
        const val EXTRA_DISTANCE = "distance"
        const val EXTRA_START_TIME = "startTime"

        private const val CHANNEL_ID = "walk_tracking_channel"
        private const val NOTIFICATION_ID = 1001

        const val PREF_NAME = "WalkTracking"
        const val KEY_ELAPSED_TIME = "elapsedWalkTime"
        const val KEY_DISTANCE = "totalDistance"
        const val KEY_START_TIME = "startTime"
        const val KEY_IS_WALKING = "isWalking"
    }

    private lateinit var locationClient:
            com.google.android.gms.location.FusedLocationProviderClient

    private var locationCallback: LocationCallback? = null
    private var previousLocation: Location? = null

    private val handler = Handler(Looper.getMainLooper())

    // 산책 시간과 거리
    private var walkTime = 0L
    private var walkDistance = 0f
    private var startClock = 0L
    private var startTime = 0L

    // 1초마다 산책 시간과 거리 저장 및 전달
    private val timer = object : Runnable {

        override fun run() {

            if (startClock != 0L) {

                val nowTime = walkTime +
                        (SystemClock.elapsedRealtime() - startClock)

                // 최신 정보를 휴대폰에 저장
                saveWalkInfo()

                // 산책 화면에 최신 정보 전달
                sendWalkInfo(nowTime, walkDistance)

                handler.postDelayed(this, 1000)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        locationClient =
            LocationServices.getFusedLocationProviderClient(this)

        makeNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {

            // 산책 시작
            ACTION_START -> {

                val savedTime = intent.getLongExtra(
                    EXTRA_ELAPSED_TIME,
                    0L
                )

                val savedDistance = intent.getFloatExtra(
                    EXTRA_DISTANCE,
                    0f
                )

                val savedStartTime = intent.getLongExtra(
                    EXTRA_START_TIME,
                    0L
                )

                startWalking(
                    savedTime,
                    savedDistance,
                    savedStartTime
                )
            }

            // 산책 일시정지
            ACTION_PAUSE -> {
                pauseWalking()
            }

            // 산책 종료
            ACTION_STOP -> {
                stopWalking()
            }
        }

        return START_NOT_STICKY
    }

    // 산책 측정 시작하기
    private fun startWalking(
        savedTime: Long,
        savedDistance: Float,
        savedStartTime: Long
    ) {

        walkTime = savedTime
        walkDistance = savedDistance

        if (savedStartTime != 0L) {
            startTime = savedStartTime
        }

        // 현재부터 산책 시간 측정
        startClock = SystemClock.elapsedRealtime()

        // 산책 중 알림 표시
        startForeground(
            NOTIFICATION_ID,
            makeNotification()
        )

        // 이전 위치 초기화
        previousLocation = null

        // 시작 상태 저장 및 화면에 전달
        saveWalkInfo()
        sendWalkInfo(walkTime, walkDistance)

        // GPS 측정 시작
        startLocation()

        // 기존 타이머가 있다면 제거 후 다시 시작
        handler.removeCallbacks(timer)
        handler.post(timer)
    }

    // 5초마다 현재 위치 확인하기
    private fun startLocation() {

        val fineAllowed = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarseAllowed = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!fineAllowed && !coarseAllowed) {
            return
        }

        // 기존 위치 측정이 있다면 해제
        removeLocationUpdates()

        // 5초 간격으로 위치 가져오기
        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            5000L
        )
            .setMinUpdateIntervalMillis(5000L)
            .build()

        locationCallback = object : LocationCallback() {

            override fun onLocationResult(result: LocationResult) {

                for (location in result.locations) {

                    // 위치 오차가 20m보다 크면 사용하지 않기
                    if (location.accuracy > 20f) {
                        continue
                    }

                    val beforeLocation = previousLocation

                    if (beforeLocation != null) {

                        // 이전 위치와 현재 위치 사이의 거리 계산
                        val distance = beforeLocation.distanceTo(location)

                        // 1m 이상 이동했을 때만 거리 더하기
                        if (distance >= 1f) {
                            walkDistance += distance
                        }
                    }

                    previousLocation = location

                    // 위치가 갱신될 때마다 저장
                    saveWalkInfo()

                    val nowTime = walkTime +
                            (SystemClock.elapsedRealtime() - startClock)

                    // 산책 화면에 즉시 전달
                    sendWalkInfo(nowTime, walkDistance)
                }
            }
        }

        try {

            locationClient.requestLocationUpdates(
                request,
                locationCallback!!,
                Looper.getMainLooper()
            )

        } catch (e: SecurityException) {

            // 위치 권한이 없으면 측정하지 않기
        }
    }

    // 위치 측정 해제하기
    private fun removeLocationUpdates() {

        locationCallback?.let {
            locationClient.removeLocationUpdates(it)
        }

        locationCallback = null
    }

    // 산책 일시정지하기
    private fun pauseWalking() {

        if (startClock != 0L) {

            walkTime +=
                SystemClock.elapsedRealtime() - startClock

            startClock = 0L
        }

        handler.removeCallbacks(timer)

        // GPS 위치 측정 중지
        removeLocationUpdates()

        previousLocation = null

        // 마지막 산책 정보 저장
        saveWalkInfo()
        sendWalkInfo(walkTime, walkDistance)

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // 산책 측정 종료하기
    private fun stopWalking() {

        if (startClock != 0L) {

            walkTime +=
                SystemClock.elapsedRealtime() - startClock

            startClock = 0L
        }

        handler.removeCallbacks(timer)

        removeLocationUpdates()

        previousLocation = null

        saveWalkInfo()
        sendWalkInfo(walkTime, walkDistance)

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // 현재 산책 시간과 거리를 휴대폰에 저장하기
    private fun saveWalkInfo() {

        val nowTime = if (startClock != 0L) {

            walkTime +
                    (SystemClock.elapsedRealtime() - startClock)

        } else {

            walkTime
        }

        val prefs = getSharedPreferences(
            PREF_NAME,
            MODE_PRIVATE
        )

        prefs.edit()
            .putLong(KEY_ELAPSED_TIME, nowTime)
            .putFloat(KEY_DISTANCE, walkDistance)
            .putLong(KEY_START_TIME, startTime)
            .putBoolean(KEY_IS_WALKING, startClock != 0L)
            .apply()
    }

    // 산책 화면에 시간과 거리 보내기
    private fun sendWalkInfo(
        time: Long,
        distance: Float
    ) {

        val updateIntent = Intent(ACTION_UPDATE).apply {

            // 같은 앱 안에서만 방송 전달
            setPackage(packageName)

            putExtra(EXTRA_ELAPSED_TIME, time)
            putExtra(EXTRA_DISTANCE, distance)
        }

        sendBroadcast(updateIntent)
    }

    // 산책 중 화면 위에 표시할 알림 만들기
    private fun makeNotification(): Notification {

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("포마독 산책 측정 중")
            .setContentText("산책 시간과 이동 거리를 측정하고 있습니다.")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .build()
    }

    // 산책 알림이 표시될 공간 만들기
    private fun makeNotificationChannel() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "산책 측정",
                NotificationManager.IMPORTANCE_LOW
            )

            val manager =
                getSystemService(NotificationManager::class.java)

            manager.createNotificationChannel(channel)
        }
    }

    // 서비스를 종료할 때 위치 측정도 정리하기
    override fun onDestroy() {
        super.onDestroy()

        handler.removeCallbacks(timer)
        removeLocationUpdates()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
