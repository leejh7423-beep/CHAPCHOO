package com.ljh.formydog.data
//asdsad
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
import com.google.android.gms.location.*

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

    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private var elapsedWalkTime = 0L
    private var totalDistance = 0f
    private var trackingStartTime = 0L
    private var previousLocation: Location? = null

    private val handler = Handler(Looper.getMainLooper())

    private val timerRunnable = object : Runnable {
        override fun run() {
            if (trackingStartTime != 0L) {
                val currentElapsed =
                    elapsedWalkTime +
                            (SystemClock.elapsedRealtime() - trackingStartTime)

                saveTrackingData(currentElapsed, totalDistance)
                sendTrackingUpdate(currentElapsed, totalDistance)

                handler.postDelayed(this, 1000)
            }
        }
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (location in result.locations) {

                // 정확도가 20m보다 나쁘면 제외
                if (location.accuracy > 20f) continue

                val previous = previousLocation

                if (previous != null) {
                    val distance = previous.distanceTo(location)

                    // 1m 미만의 이동은 제외
                    if (distance >= 1f) {
                        totalDistance += distance
                    }
                }

                previousLocation = location

                val currentElapsed =
                    elapsedWalkTime +
                            (SystemClock.elapsedRealtime() - trackingStartTime)

                sendTrackingUpdate(currentElapsed, totalDistance)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        fusedLocationClient =
            LocationServices.getFusedLocationProviderClient(this)

        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {

            ACTION_START -> {
                startTracking(intent)
            }

            ACTION_PAUSE -> {
                pauseTracking()
            }

            ACTION_STOP -> {
                stopTracking()
            }
        }

        return START_NOT_STICKY
    }

    // 산책 시작 또는 재개
    private fun startTracking(intent: Intent) {

        elapsedWalkTime =
            intent.getLongExtra(EXTRA_ELAPSED_TIME, elapsedWalkTime)

        totalDistance =
            intent.getFloatExtra(EXTRA_DISTANCE, totalDistance)

        trackingStartTime =
            SystemClock.elapsedRealtime()

        val savedStartTime =
            intent.getLongExtra(EXTRA_START_TIME, 0L)

        saveTrackingData(
            elapsedWalkTime,
            totalDistance,
            savedStartTime
        )

        startForeground(
            NOTIFICATION_ID,
            createNotification()
        )

        previousLocation = null

        startLocationUpdates()

        handler.removeCallbacks(timerRunnable)
        handler.post(timerRunnable)
    }

    // GPS 위치 측정 시작
    private fun startLocationUpdates() {

        val hasFineLocation =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        val hasCoarseLocation =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        if (!hasFineLocation && !hasCoarseLocation) {
            stopSelf()
            return
        }

        val locationRequest =
            LocationRequest.Builder(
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
            stopSelf()
        }
    }

    // 산책 일시정지
    private fun pauseTracking() {

        if (trackingStartTime != 0L) {
            elapsedWalkTime +=
                SystemClock.elapsedRealtime() - trackingStartTime
        }

        trackingStartTime = 0L

        handler.removeCallbacks(timerRunnable)
        fusedLocationClient.removeLocationUpdates(locationCallback)

        previousLocation = null

        saveTrackingData(elapsedWalkTime, totalDistance)

        sendTrackingUpdate(elapsedWalkTime, totalDistance)

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // 산책 종료
    private fun stopTracking() {

        if (trackingStartTime != 0L) {
            elapsedWalkTime +=
                SystemClock.elapsedRealtime() - trackingStartTime
        }

        trackingStartTime = 0L

        handler.removeCallbacks(timerRunnable)
        fusedLocationClient.removeLocationUpdates(locationCallback)

        previousLocation = null

        saveTrackingData(elapsedWalkTime, totalDistance)

        sendTrackingUpdate(elapsedWalkTime, totalDistance)

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // 측정 데이터 저장
    private fun saveTrackingData(
        elapsedTime: Long,
        distance: Float,
        startTime: Long? = null
    ) {

        val preferences =
            getSharedPreferences(PREF_NAME, MODE_PRIVATE)

        val editor = preferences.edit()

        editor.putLong(KEY_ELAPSED_TIME, elapsedTime)
        editor.putFloat(KEY_DISTANCE, distance)
        editor.putBoolean(KEY_IS_WALKING, trackingStartTime != 0L)

        if (startTime != null && startTime != 0L) {
            editor.putLong(KEY_START_TIME, startTime)
        }

        editor.apply()
    }

    // Activity 화면에 측정 결과 전달
    private fun sendTrackingUpdate(
        elapsedTime: Long,
        distance: Float
    ) {

        val intent = Intent(ACTION_UPDATE)

        intent.setPackage(packageName)

        intent.putExtra(EXTRA_ELAPSED_TIME, elapsedTime)
        intent.putExtra(EXTRA_DISTANCE, distance)

        sendBroadcast(intent)
    }

    // 상단 알림 생성
    private fun createNotification(): Notification {

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("포마독 산책 측정 중")
            .setContentText("산책 시간과 이동 거리를 측정하고 있습니다.")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    // 알림 채널 생성
    private fun createNotificationChannel() {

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

    override fun onDestroy() {
        handler.removeCallbacks(timerRunnable)
        fusedLocationClient.removeLocationUpdates(locationCallback)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}