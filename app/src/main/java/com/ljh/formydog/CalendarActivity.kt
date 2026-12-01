
package com.ljh.formydog

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.ljh.formydog.data.WalkActivity
import java.io.File
import java.util.Calendar
import java.util.Locale

class CalendarActivity : AppCompatActivity() {

    // 캘린더 화면에 있는 요소
    private lateinit var weekdayGrid: GridLayout
    private lateinit var calendarGrid: GridLayout
    private lateinit var currentMonthText: TextView
    private lateinit var calendarDogNameText: TextView
    private lateinit var previousMonthButton: Button
    private lateinit var nextMonthButton: Button

    // 산책 일기 화면에 있는 요소
    private lateinit var diaryLayout: LinearLayout
    private lateinit var diaryDateText: TextView
    private lateinit var diaryMemoInput: EditText
    private lateinit var diaryImage: ImageView
    private lateinit var saveDiaryButton: Button
    private lateinit var selectPhotoButton: Button

    // 선택한 날짜의 산책 정보
    private lateinit var diaryWalkTimeText: TextView
    private lateinit var diaryWalkDistanceText: TextView

    // Firebase 연결
    private val auth by lazy {
        FirebaseAuth.getInstance()
    }

    private val db by lazy {
        FirebaseFirestore.getInstance()
    }

    // 현재 보여주는 달
    private var currentMonth = Calendar.getInstance()

    // 선택한 날짜
    private var selectedDate = ""

    // 현재 선택한 반려견 정보
    private var selectedDogId: String? = null
    private var selectedDogName = ""

    // 사진을 등록할 날짜
    private var photoTargetDate = ""

    // 선택한 사진의 저장 위치
    private var selectedPhotoPath: String? = null

    // 날짜별 사진 저장 위치
    private val monthPhotoPaths = mutableMapOf<String, String>()

    // 갤러리에서 사진 선택하기
    private val galleryLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == RESULT_OK) {

                val photoUri: Uri? = result.data?.data

                if (photoUri != null) {
                    savePhotoLocally(photoUri)
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendar)

        // 캘린더 화면 요소 연결
        weekdayGrid = findViewById(R.id.weekdayGrid)
        calendarGrid = findViewById(R.id.calendarGrid)
        currentMonthText = findViewById(R.id.txtCurrentMonth)
        calendarDogNameText = findViewById(R.id.txtCalendarDogName)
        previousMonthButton = findViewById(R.id.btnPrevMonth)
        nextMonthButton = findViewById(R.id.btnNextMonth)

        // 산책 일기 화면 요소 연결
        diaryLayout = findViewById(R.id.diaryLayout)
        diaryDateText = findViewById(R.id.txtDiaryDate)
        diaryMemoInput = findViewById(R.id.editDiaryMemo)
        diaryImage = findViewById(R.id.imgDiary)
        saveDiaryButton = findViewById(R.id.btnSaveDiary)
        selectPhotoButton = findViewById(R.id.btnSelectPhoto)

        // 산책 시간과 거리 화면 요소 연결
        diaryWalkTimeText = findViewById(R.id.txtDiaryWalkTime)
        diaryWalkDistanceText = findViewById(R.id.txtDiaryWalkDistance)

        // 선택한 반려견 정보 불러오기
        loadSelectedDog()

        // 화면 아래쪽 메뉴 연결
        val homeMenu = findViewById<TextView>(R.id.navHome)
        val walkMenu = findViewById<TextView>(R.id.navWalk)
        val calendarMenu = findViewById<TextView>(R.id.navCalendar)

        // 홈 화면으로 이동
        homeMenu.setOnClickListener {

            val nextScreen = Intent(this, HomeActivity::class.java)
            nextScreen.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
            startActivity(nextScreen)
        }

        // 산책 화면으로 이동
        walkMenu.setOnClickListener {

            val dogId = selectedDogId

            if (dogId.isNullOrEmpty()) {

                Toast.makeText(
                    this,
                    "홈 화면에서 강아지를 먼저 선택해주세요.",
                    Toast.LENGTH_SHORT
                ).show()

            } else {

                val nextScreen = Intent(this, WalkActivity::class.java)

                nextScreen.putExtra("dogDocumentId", dogId)
                nextScreen.putExtra("dogName", selectedDogName)

                startActivity(nextScreen)
            }
        }

        // 현재 캘린더 화면 안내
        calendarMenu.setOnClickListener {

            Toast.makeText(
                this,
                "현재 캘린더 화면입니다.",
                Toast.LENGTH_SHORT
            ).show()
        }

        // 요일 표시하기
        createWeekdays()

        // 이전 달 버튼
        previousMonthButton.setOnClickListener {

            currentMonth.add(Calendar.MONTH, -1)
            selectedDate = ""
            diaryLayout.visibility = View.GONE

            showCalendar()
        }

        // 다음 달 버튼
        nextMonthButton.setOnClickListener {

            currentMonth.add(Calendar.MONTH, 1)
            selectedDate = ""
            diaryLayout.visibility = View.GONE

            showCalendar()
        }

        // 사진 선택 버튼
        selectPhotoButton.setOnClickListener {

            if (selectedDate.isEmpty()) {

                Toast.makeText(
                    this,
                    "날짜를 먼저 선택해주세요.",
                    Toast.LENGTH_SHORT
                ).show()

            } else {

                photoTargetDate = selectedDate

                val nextScreen = Intent(Intent.ACTION_PICK).apply {
                    setDataAndType(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        "image/*"
                    )
                }

                galleryLauncher.launch(nextScreen)
            }
        }

        // 산책 일기 저장 버튼
        saveDiaryButton.setOnClickListener {

            if (selectedDate.isEmpty()) {

                Toast.makeText(
                    this,
                    "날짜를 먼저 선택해주세요.",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            val memo = diaryMemoInput.text.toString()

            if (memo.isBlank() && selectedPhotoPath == null) {

                Toast.makeText(
                    this,
                    "메모나 사진을 등록해주세요.",
                    Toast.LENGTH_SHORT
                ).show()

            } else {

                saveDiary(selectedDate, memo)
            }
        }

        showCalendar()
    }

    // 다른 화면에서 돌아오면 반려견 정보 다시 확인하기
    override fun onResume() {
        super.onResume()

        val previousDogId = selectedDogId

        loadSelectedDog()

        if (previousDogId != selectedDogId) {

            selectedDate = ""
            selectedPhotoPath = null
            monthPhotoPaths.clear()

            diaryLayout.visibility = View.GONE

            showCalendar()
        }
    }

    // 선택한 반려견 정보 불러오기
    private fun loadSelectedDog() {

        val savedInfo = getSharedPreferences(
            "DogInfo",
            MODE_PRIVATE
        )

        selectedDogId = savedInfo.getString("dogDocumentId", null)
        selectedDogName = savedInfo.getString("dogName", "") ?: ""

        // 선택한 반려견 이름 화면에 표시하기
        calendarDogNameText.text =
            if (selectedDogName.isNotBlank()) {
                "${selectedDogName}와 함께한 기록을 확인해 보세요."
            } else {
                "홈 화면에서 반려견을 선택해 주세요."
            }
    }

    // 날짜별 일기 저장 이름 만들기
    private fun getDiaryDocumentId(date: String): String {
        return "${selectedDogId}_$date"
    }

    // 일주일 요일 표시하기
    private fun createWeekdays() {

        weekdayGrid.removeAllViews()

        val weekdays = arrayOf(
            "일", "월", "화", "수", "목", "금", "토"
        )

        for (day in weekdays) {

            val dayText = TextView(this)

            dayText.text = day
            dayText.gravity = Gravity.CENTER
            dayText.textSize = 14f
            dayText.setTextColor(Color.parseColor("#344638"))

            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(40)
                columnSpec = GridLayout.spec(
                    GridLayout.UNDEFINED,
                    1f
                )
            }

            weekdayGrid.addView(dayText, params)
        }
    }

    // 현재 달력 보여주기
    private fun showCalendar() {

        val year = currentMonth.get(Calendar.YEAR)
        val month = currentMonth.get(Calendar.MONTH)

        currentMonthText.text = "${year}년 ${month + 1}월"

        calendarGrid.removeAllViews()

        val firstDay = currentMonth.clone() as Calendar
        firstDay.set(Calendar.DAY_OF_MONTH, 1)

        val startDay = firstDay.get(Calendar.DAY_OF_WEEK) - 1

        val lastDay = firstDay.getActualMaximum(
            Calendar.DAY_OF_MONTH
        )

        // 첫 번째 날짜 전까지 빈칸 만들기
        for (i in 0 until startDay) {
            addEmptyCell()
        }

        // 날짜 칸 만들기
        for (day in 1..lastDay) {

            val date = String.format(
                Locale.KOREA,
                "%04d-%02d-%02d",
                year,
                month + 1,
                day
            )

            addDateCell(date, day)
        }

        // 해당 달의 사진 불러오기
        loadMonthPhotos(year, month)
    }

    // 날짜가 시작되기 전 빈칸 만들기
    private fun addEmptyCell() {

        val emptyCell = TextView(this)

        val params = GridLayout.LayoutParams().apply {
            width = 0
            height = dp(64)
            columnSpec = GridLayout.spec(
                GridLayout.UNDEFINED,
                1f
            )
            setMargins(dp(2), dp(2), dp(2), dp(2))
        }

        calendarGrid.addView(emptyCell, params)
    }

    // 날짜 칸 만들기
    private fun addDateCell(date: String, day: Int) {

        val dateCell = FrameLayout(this)

        val params = GridLayout.LayoutParams().apply {
            width = 0
            height = dp(64)
            columnSpec = GridLayout.spec(
                GridLayout.UNDEFINED,
                1f
            )
            setMargins(dp(2), dp(2), dp(2), dp(2))
        }

        dateCell.setBackgroundColor(
            Color.parseColor("#F7F8F5")
        )

        // 해당 날짜에 사진이 있는지 확인하기
        val photoPath = monthPhotoPaths[date]

        if (!photoPath.isNullOrEmpty()) {

            val photoFile = File(photoPath)

            if (photoFile.exists()) {

                val photoView = ImageView(this)

                photoView.setImageURI(Uri.fromFile(photoFile))
                photoView.scaleType = ImageView.ScaleType.CENTER_CROP
                photoView.alpha = 0.55f

                dateCell.addView(
                    photoView,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
            }
        }

        // 날짜 숫자 표시하기
        val dateText = TextView(this)

        dateText.text = day.toString()
        dateText.gravity = Gravity.CENTER
        dateText.textSize = 15f

        dateText.setTextColor(
            Color.parseColor("#344638")
        )

        dateText.setBackgroundColor(
            Color.parseColor("#99FFFFFF")
        )

        dateCell.addView(
            dateText,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // 선택한 날짜 색상으로 표시하기
        if (date == selectedDate) {

            dateCell.setBackgroundColor(
                Color.parseColor("#C9E5BC")
            )

            dateText.setBackgroundColor(
                Color.parseColor("#99C9E5BC")
            )

            dateText.setTextColor(
                Color.parseColor("#344638")
            )
        }

        // 날짜를 누르면 해당 날짜의 일기 보여주기
        dateCell.setOnClickListener {

            selectedDate = date

            diaryLayout.visibility = View.VISIBLE

            diaryDateText.text =
                "${date.substring(0, 4)}년 " +
                        "${date.substring(5, 7).toInt()}월 " +
                        "${date.substring(8, 10).toInt()}일 산책 일기"

            diaryMemoInput.setText("")
            diaryImage.setImageDrawable(null)
            selectedPhotoPath = null

            // 날짜 선택 표시 갱신
            showCalendar()

            // 선택한 날짜의 일기 불러오기
            loadDiary(date)

            // 선택한 날짜의 산책 시간과 거리 불러오기
            loadWalkSummary(date)
        }

        calendarGrid.addView(dateCell, params)
    }

    // 해당 달에 저장한 사진 경로 불러오기
    private fun loadMonthPhotos(year: Int, month: Int) {

        val userId = auth.currentUser?.uid ?: return
        val dogId = selectedDogId ?: return

        val monthKey = String.format(
            Locale.KOREA,
            "%04d-%02d",
            year,
            month + 1
        )

        db.collection("users")
            .document(userId)
            .collection("diary")
            .whereEqualTo("dogDocumentId", dogId)
            .get()
            .addOnSuccessListener { documents ->

                val currentMonthKey = String.format(
                    Locale.KOREA,
                    "%04d-%02d",
                    currentMonth.get(Calendar.YEAR),
                    currentMonth.get(Calendar.MONTH) + 1
                )

                // 다른 달이나 다른 반려견 정보라면 화면에 적용하지 않기
                if (
                    monthKey != currentMonthKey ||
                    dogId != selectedDogId
                ) {
                    return@addOnSuccessListener
                }

                monthPhotoPaths.clear()

                for (document in documents) {

                    val date = document.getString("date")
                    val photoPath = document.getString("localPhotoPath")

                    if (
                        date != null &&
                        date.startsWith(monthKey) &&
                        !photoPath.isNullOrEmpty()
                    ) {

                        val photoFile = File(photoPath)

                        if (photoFile.exists()) {
                            monthPhotoPaths[date] = photoPath
                        }
                    }
                }

                // 사진을 불러온 뒤 달력 다시 보여주기
                renderCalendarCells()
            }
    }

    // 현재 달력 날짜 칸 다시 그리기
    private fun renderCalendarCells() {

        val year = currentMonth.get(Calendar.YEAR)
        val month = currentMonth.get(Calendar.MONTH)

        calendarGrid.removeAllViews()

        val firstDay = currentMonth.clone() as Calendar
        firstDay.set(Calendar.DAY_OF_MONTH, 1)

        val startDay = firstDay.get(Calendar.DAY_OF_WEEK) - 1

        val lastDay = firstDay.getActualMaximum(
            Calendar.DAY_OF_MONTH
        )

        for (i in 0 until startDay) {
            addEmptyCell()
        }

        for (day in 1..lastDay) {

            val date = String.format(
                Locale.KOREA,
                "%04d-%02d-%02d",
                year,
                month + 1,
                day
            )

            addDateCell(date, day)
        }
    }

    // 선택한 사진을 휴대폰에 저장하기
    private fun savePhotoLocally(uri: Uri) {

        val date = photoTargetDate
        val dogId = selectedDogId ?: return

        if (date.isEmpty()) return

        try {

            // 사진을 저장할 폴더 만들기
            val photoFolder = File(
                filesDir,
                "diary_photos"
            )

            if (!photoFolder.exists()) {
                photoFolder.mkdirs()
            }

            // 반려견 번호와 날짜로 사진 이름 만들기
            val photoFile = File(
                photoFolder,
                "${dogId}_$date.jpg"
            )

            contentResolver.openInputStream(uri)?.use { input ->

                photoFile.outputStream().use { output ->
                    input.copyTo(output)
                }

            } ?: throw Exception("사진 파일을 읽을 수 없습니다.")

            if (selectedDate == date) {

                selectedPhotoPath = photoFile.absolutePath

                diaryImage.setImageURI(null)

                diaryImage.setImageURI(
                    Uri.fromFile(photoFile)
                )
            }

            monthPhotoPaths[date] = photoFile.absolutePath

            renderCalendarCells()

            Toast.makeText(
                this,
                "사진을 선택했습니다.",
                Toast.LENGTH_SHORT
            ).show()

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "사진 저장 실패: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // 산책 일기를 Firebase에 저장하기
    private fun saveDiary(date: String, memo: String) {

        val userId = auth.currentUser?.uid

        if (userId == null) {

            Toast.makeText(
                this,
                "로그인이 필요합니다.",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        val dogId = selectedDogId

        if (dogId.isNullOrEmpty()) {

            Toast.makeText(
                this,
                "홈 화면에서 강아지를 먼저 선택해주세요.",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        saveDiaryButton.isEnabled = false

        val diaryData = hashMapOf(
            "date" to date,
            "memo" to memo,
            "localPhotoPath" to selectedPhotoPath,
            "dogDocumentId" to dogId,
            "dogName" to selectedDogName,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        db.collection("users")
            .document(userId)
            .collection("diary")
            .document("${dogId}_$date")
            .set(diaryData)
            .addOnSuccessListener {

                saveDiaryButton.isEnabled = true

                Toast.makeText(
                    this,
                    "산책 일기가 저장되었습니다. 🐾",
                    Toast.LENGTH_SHORT
                ).show()

                showCalendar()
            }
            .addOnFailureListener { error ->

                saveDiaryButton.isEnabled = true

                Toast.makeText(
                    this,
                    "일기 저장 실패: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // 선택한 날짜의 산책 일기 불러오기
    private fun loadDiary(date: String) {

        val userId = auth.currentUser?.uid

        if (userId == null) {

            Toast.makeText(
                this,
                "로그인이 필요합니다.",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        val dogId = selectedDogId

        if (dogId.isNullOrEmpty()) return

        db.collection("users")
            .document(userId)
            .collection("diary")
            .document("${dogId}_$date")
            .get()
            .addOnSuccessListener { document ->

                // 날짜나 반려견이 바뀌었다면 화면에 표시하지 않기
                if (
                    selectedDate != date ||
                    selectedDogId != dogId
                ) {
                    return@addOnSuccessListener
                }

                if (document.exists()) {

                    diaryMemoInput.setText(
                        document.getString("memo") ?: ""
                    )

                    val photoPath =
                        document.getString("localPhotoPath")

                    selectedPhotoPath = photoPath

                    if (!photoPath.isNullOrEmpty()) {

                        val photoFile = File(photoPath)

                        if (photoFile.exists()) {

                            diaryImage.setImageURI(
                                Uri.fromFile(photoFile)
                            )

                        } else {

                            diaryImage.setImageDrawable(null)
                        }

                    } else {

                        diaryImage.setImageDrawable(null)
                    }

                } else {

                    diaryMemoInput.setText("")
                    selectedPhotoPath = null
                    diaryImage.setImageDrawable(null)
                }
            }
            .addOnFailureListener { error ->

                Toast.makeText(
                    this,
                    "일기를 불러오지 못했습니다: ${error.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    // 선택한 날짜의 산책 시간과 거리 불러오기
    private fun loadWalkSummary(date: String) {

        val userId = auth.currentUser?.uid
        val dogId = selectedDogId

        if (userId == null || dogId.isNullOrEmpty()) {

            diaryWalkTimeText.text = "산책 시간 00:00:00"
            diaryWalkDistanceText.text = "산책 거리 0.00km"

            return
        }

        // 선택한 날짜의 시작 시간 구하기
        val dateParts = date.split("-")

        val startCalendar = Calendar.getInstance().apply {

            clear()

            set(
                dateParts[0].toInt(),
                dateParts[1].toInt() - 1,
                dateParts[2].toInt(),
                0, 0, 0
            )
        }

        val startOfDay = startCalendar.timeInMillis

        // 다음 날 0시 구하기
        val endCalendar = startCalendar.clone() as Calendar
        endCalendar.add(Calendar.DAY_OF_MONTH, 1)

        val endOfDay = endCalendar.timeInMillis

        diaryWalkTimeText.text = "산책 시간 불러오는 중..."
        diaryWalkDistanceText.text = "산책 거리 불러오는 중..."

        // Firestore에서 해당 반려견의 산책 기록 조회
        db.collection("users")
            .document(userId)
            .collection("walks")
            .whereEqualTo("dogDocumentId", dogId)
            .get()
            .addOnSuccessListener { documents ->

                // 다른 날짜나 반려견을 선택했다면 적용하지 않기
                if (
                    selectedDate != date ||
                    selectedDogId != dogId
                ) {
                    return@addOnSuccessListener
                }

                var totalDuration = 0L
                var totalDistance = 0.0

                for (document in documents) {

                    // 산책 시작 시간 가져오기
                    val startTimeValue =
                        document.get("startTime") as? Number
                            ?: continue

                    val walkStartTime = startTimeValue.toLong()

                    // 선택한 날짜에 시작한 산책만 합산
                    if (
                        walkStartTime >= startOfDay &&
                        walkStartTime < endOfDay
                    ) {

                        // 산책 시간은 밀리초 단위
                        val durationValue =
                            document.get("duration") as? Number

                        totalDuration +=
                            durationValue?.toLong() ?: 0L

                        // 산책 거리는 미터 단위
                        val distanceValue =
                            document.get("distanceMeters") as? Number

                        totalDistance +=
                            distanceValue?.toDouble() ?: 0.0
                    }
                }

                // 밀리초를 초로 변환
                val totalSeconds = totalDuration / 1000

                val hours = totalSeconds / 3600
                val minutes = (totalSeconds % 3600) / 60
                val seconds = totalSeconds % 60

                // 산책 시간 표시
                diaryWalkTimeText.text = String.format(
                    Locale.KOREA,
                    "산책 시간  %02d:%02d:%02d",
                    hours,
                    minutes,
                    seconds
                )

                // 미터를 킬로미터로 변환
                val distanceKm = totalDistance / 1000.0

                // 산책 거리 표시
                diaryWalkDistanceText.text = String.format(
                    Locale.KOREA,
                    "산책 거리  %.2fkm",
                    distanceKm
                )
            }
            .addOnFailureListener {

                if (
                    selectedDate == date &&
                    selectedDogId == dogId
                ) {

                    diaryWalkTimeText.text = "산책 시간 조회 실패"
                    diaryWalkDistanceText.text = "산책 거리 조회 실패"
                }
            }
    }

    // 화면 크기에 맞게 간격 바꾸기
    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
