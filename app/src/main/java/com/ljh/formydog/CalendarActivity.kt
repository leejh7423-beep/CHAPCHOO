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

    // 캘린더 화면 요소
    private lateinit var weekdayGrid: GridLayout
    private lateinit var calendarGrid: GridLayout
    private lateinit var txtCurrentMonth: TextView
    private lateinit var txtCalendarDogName: TextView
    private lateinit var btnPrevMonth: Button
    private lateinit var btnNextMonth: Button

    // 일기 화면 요소
    private lateinit var diaryLayout: LinearLayout
    private lateinit var txtDiaryDate: TextView
    private lateinit var editDiaryMemo: EditText
    private lateinit var imgDiary: ImageView
    private lateinit var btnSaveDiary: Button
    private lateinit var btnSelectPhoto: Button

    // Firebase
    private val auth by lazy {
        FirebaseAuth.getInstance()
    }

    private val db by lazy {
        FirebaseFirestore.getInstance()
    }

    // 현재 표시 중인 달
    private var currentMonth = Calendar.getInstance()

    // 선택한 날짜
    private var selectedDate = ""

    // 선택한 반려견 정보
    private var selectedDogDocumentId: String? = null
    private var selectedDogName: String = ""

    // 사진 선택 기준 날짜
    private var photoTargetDate = ""

    // 선택한 사진 경로
    private var selectedPhotoPath: String? = null

    // 날짜별 사진 경로
    private val monthPhotoPaths = mutableMapOf<String, String>()

    // 갤러리 사진 선택
    private val galleryLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == RESULT_OK) {

                val uri: Uri? = result.data?.data

                if (uri != null) {
                    savePhotoLocally(uri)
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendar)

        // 캘린더 요소 연결
        weekdayGrid = findViewById(R.id.weekdayGrid)
        calendarGrid = findViewById(R.id.calendarGrid)
        txtCurrentMonth = findViewById(R.id.txtCurrentMonth)
        txtCalendarDogName = findViewById(R.id.txtCalendarDogName)
        btnPrevMonth = findViewById(R.id.btnPrevMonth)
        btnNextMonth = findViewById(R.id.btnNextMonth)

        // 일기 요소 연결
        diaryLayout = findViewById(R.id.diaryLayout)
        txtDiaryDate = findViewById(R.id.txtDiaryDate)
        editDiaryMemo = findViewById(R.id.editDiaryMemo)
        imgDiary = findViewById(R.id.imgDiary)
        btnSaveDiary = findViewById(R.id.btnSaveDiary)
        btnSelectPhoto = findViewById(R.id.btnSelectPhoto)

        // 선택한 반려견 정보 가져오기
        loadSelectedDog()

        // 하단 메뉴
        val navHome = findViewById<TextView>(R.id.navHome)
        val navWalk = findViewById<TextView>(R.id.navWalk)
        val navCalendar = findViewById<TextView>(R.id.navCalendar)

        navHome.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
            startActivity(intent)
        }

        // 산책 화면 이동
        navWalk.setOnClickListener {

            val dogId = selectedDogDocumentId

            if (dogId.isNullOrEmpty()) {

                Toast.makeText(
                    this,
                    "홈 화면에서 강아지를 먼저 선택해주세요.",
                    Toast.LENGTH_SHORT
                ).show()

            } else {

                val intent = Intent(this, WalkActivity::class.java)

                intent.putExtra("dogDocumentId", dogId)
                intent.putExtra("dogName", selectedDogName)

                startActivity(intent)
            }
        }

        navCalendar.setOnClickListener {
            Toast.makeText(
                this,
                "현재 캘린더 화면입니다.",
                Toast.LENGTH_SHORT
            ).show()
        }

        // 요일 표시
        createWeekdays()

        // 이전 달
        btnPrevMonth.setOnClickListener {
            currentMonth.add(Calendar.MONTH, -1)
            selectedDate = ""
            diaryLayout.visibility = View.GONE
            showCalendar()
        }

        // 다음 달
        btnNextMonth.setOnClickListener {
            currentMonth.add(Calendar.MONTH, 1)
            selectedDate = ""
            diaryLayout.visibility = View.GONE
            showCalendar()
        }

        // 사진 선택
        btnSelectPhoto.setOnClickListener {

            if (selectedDate.isEmpty()) {

                Toast.makeText(
                    this,
                    "날짜를 먼저 선택해주세요.",
                    Toast.LENGTH_SHORT
                ).show()

            } else {

                photoTargetDate = selectedDate

                val intent = Intent(Intent.ACTION_PICK).apply {
                    setDataAndType(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        "image/*"
                    )
                }

                galleryLauncher.launch(intent)
            }
        }

        // 일기 저장
        btnSaveDiary.setOnClickListener {

            if (selectedDate.isEmpty()) {

                Toast.makeText(
                    this,
                    "날짜를 먼저 선택해주세요.",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            val memo = editDiaryMemo.text.toString()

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

    // 화면으로 돌아올 때 선택된 강아지 정보 확인
    override fun onResume() {
        super.onResume()

        val previousDogId = selectedDogDocumentId

        loadSelectedDog()

        if (previousDogId != selectedDogDocumentId) {

            selectedDate = ""
            selectedPhotoPath = null
            monthPhotoPaths.clear()

            diaryLayout.visibility = View.GONE

            showCalendar()
        }
    }

    // 선택된 반려견 정보 불러오기
    private fun loadSelectedDog() {

        val prefs = getSharedPreferences(
            "DogInfo",
            MODE_PRIVATE
        )

        selectedDogDocumentId =
            prefs.getString("dogDocumentId", null)

        selectedDogName =
            prefs.getString("dogName", "") ?: ""

        // 선택한 강아지 이름 표시
        txtCalendarDogName.text =
            if (selectedDogName.isNotBlank()) {
                "${selectedDogName}와 함께한 기록을 확인해 보세요."
            } else {
                "홈 화면에서 반려견을 선택해 주세요."
            }
    }

    // 강아지별 Firestore 일기 문서 ID
    private fun getDiaryDocumentId(date: String): String {
        return "${selectedDogDocumentId}_$date"
    }

    // 요일 표시
    private fun createWeekdays() {

        weekdayGrid.removeAllViews()

        val weekdays = arrayOf(
            "일", "월", "화", "수", "목", "금", "토"
        )

        for (day in weekdays) {

            val textView = TextView(this)

            textView.text = day
            textView.gravity = Gravity.CENTER
            textView.textSize = 14f
            textView.setTextColor(Color.parseColor("#344638"))

            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(40)
                columnSpec = GridLayout.spec(
                    GridLayout.UNDEFINED,
                    1f
                )
            }

            weekdayGrid.addView(textView, params)
        }
    }

    // 캘린더 표시
    private fun showCalendar() {

        val year = currentMonth.get(Calendar.YEAR)
        val month = currentMonth.get(Calendar.MONTH)

        txtCurrentMonth.text = "${year}년 ${month + 1}월"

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

        loadMonthPhotos(year, month)
    }

    // 빈 날짜 칸
    private fun addEmptyCell() {

        val emptyView = TextView(this)

        val params = GridLayout.LayoutParams().apply {
            width = 0
            height = dp(64)
            columnSpec = GridLayout.spec(
                GridLayout.UNDEFINED,
                1f
            )
            setMargins(dp(2), dp(2), dp(2), dp(2))
        }

        calendarGrid.addView(emptyView, params)
    }

    // 날짜 칸 생성
    private fun addDateCell(date: String, day: Int) {

        val cell = FrameLayout(this)

        val params = GridLayout.LayoutParams().apply {
            width = 0
            height = dp(64)
            columnSpec = GridLayout.spec(
                GridLayout.UNDEFINED,
                1f
            )
            setMargins(dp(2), dp(2), dp(2), dp(2))
        }

        cell.setBackgroundColor(
            Color.parseColor("#F7F8F5")
        )

        // 사진 표시
        val photoPath = monthPhotoPaths[date]

        if (!photoPath.isNullOrEmpty()) {

            val photoFile = File(photoPath)

            if (photoFile.exists()) {

                val imageView = ImageView(this)

                imageView.setImageURI(Uri.fromFile(photoFile))
                imageView.scaleType = ImageView.ScaleType.CENTER_CROP
                imageView.alpha = 0.55f

                cell.addView(
                    imageView,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
            }
        }

        // 날짜 숫자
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

        cell.addView(
            dateText,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // 선택한 날짜 강조
        if (date == selectedDate) {

            cell.setBackgroundColor(
                Color.parseColor("#C9E5BC")
            )

            dateText.setBackgroundColor(
                Color.parseColor("#99C9E5BC")
            )

            dateText.setTextColor(
                Color.parseColor("#344638")
            )
        }

        // 날짜 클릭
        cell.setOnClickListener {

            selectedDate = date

            diaryLayout.visibility = View.VISIBLE

            txtDiaryDate.text =
                "${date.substring(0, 4)}년 " +
                        "${date.substring(5, 7).toInt()}월 " +
                        "${date.substring(8, 10).toInt()}일 산책 일기"

            editDiaryMemo.setText("")
            imgDiary.setImageDrawable(null)
            selectedPhotoPath = null

            showCalendar()

            loadDiary(date)
        }

        calendarGrid.addView(cell, params)
    }

    // 해당 월의 사진 경로 불러오기
    private fun loadMonthPhotos(year: Int, month: Int) {

        val uid = auth.currentUser?.uid ?: return
        val dogId = selectedDogDocumentId ?: return

        val monthKey = String.format(
            Locale.KOREA,
            "%04d-%02d",
            year,
            month + 1
        )

        db.collection("users")
            .document(uid)
            .collection("diary")
            .whereEqualTo("dogDocumentId", dogId)
            .get()
            .addOnSuccessListener { documents ->

                val currentKey = String.format(
                    Locale.KOREA,
                    "%04d-%02d",
                    currentMonth.get(Calendar.YEAR),
                    currentMonth.get(Calendar.MONTH) + 1
                )

                if (
                    monthKey != currentKey ||
                    dogId != selectedDogDocumentId
                ) {
                    return@addOnSuccessListener
                }

                monthPhotoPaths.clear()

                for (document in documents) {

                    val date = document.getString("date")
                    val photoPath =
                        document.getString("localPhotoPath")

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

        val startDay =
            firstDay.get(Calendar.DAY_OF_WEEK) - 1

        val lastDay =
            firstDay.getActualMaximum(Calendar.DAY_OF_MONTH)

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

    // 사진을 휴대폰 내부 저장소에 복사
    private fun savePhotoLocally(uri: Uri) {

        val date = photoTargetDate
        val dogId = selectedDogDocumentId ?: return

        if (date.isEmpty()) return

        try {

            val folder = File(
                filesDir,
                "diary_photos"
            )

            if (!folder.exists()) {
                folder.mkdirs()
            }

            // 강아지 ID와 날짜로 사진 파일 구분
            val photoFile = File(
                folder,
                "${dogId}_$date.jpg"
            )

            contentResolver.openInputStream(uri)?.use { input ->

                photoFile.outputStream().use { output ->
                    input.copyTo(output)
                }

            } ?: throw Exception("사진 파일을 읽을 수 없습니다.")

            if (selectedDate == date) {

                selectedPhotoPath = photoFile.absolutePath

                imgDiary.setImageURI(null)

                imgDiary.setImageURI(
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

    // Firestore에 일기 저장
    private fun saveDiary(date: String, memo: String) {

        val uid = auth.currentUser?.uid

        if (uid == null) {

            Toast.makeText(
                this,
                "로그인이 필요합니다.",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        val dogId = selectedDogDocumentId

        if (dogId.isNullOrEmpty()) {

            Toast.makeText(
                this,
                "홈 화면에서 강아지를 먼저 선택해주세요.",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        btnSaveDiary.isEnabled = false

        val diaryData = hashMapOf(
            "date" to date,
            "memo" to memo,
            "localPhotoPath" to selectedPhotoPath,
            "dogDocumentId" to dogId,
            "dogName" to selectedDogName,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        db.collection("users")
            .document(uid)
            .collection("diary")
            .document("${dogId}_$date")
            .set(diaryData)
            .addOnSuccessListener {

                btnSaveDiary.isEnabled = true

                Toast.makeText(
                    this,
                    "산책 일기가 저장되었습니다. 🐾",
                    Toast.LENGTH_SHORT
                ).show()

                showCalendar()
            }
            .addOnFailureListener { e ->

                btnSaveDiary.isEnabled = true

                Toast.makeText(
                    this,
                    "일기 저장 실패: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // Firestore에서 선택한 강아지의 일기 불러오기
    private fun loadDiary(date: String) {

        val uid = auth.currentUser?.uid

        if (uid == null) {

            Toast.makeText(
                this,
                "로그인이 필요합니다.",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        val dogId = selectedDogDocumentId

        if (dogId.isNullOrEmpty()) return

        db.collection("users")
            .document(uid)
            .collection("diary")
            .document("${dogId}_$date")
            .get()
            .addOnSuccessListener { document ->

                if (
                    selectedDate != date ||
                    selectedDogDocumentId != dogId
                ) {
                    return@addOnSuccessListener
                }

                if (document.exists()) {

                    editDiaryMemo.setText(
                        document.getString("memo") ?: ""
                    )

                    val photoPath =
                        document.getString("localPhotoPath")

                    selectedPhotoPath = photoPath

                    if (!photoPath.isNullOrEmpty()) {

                        val photoFile = File(photoPath)

                        if (photoFile.exists()) {

                            imgDiary.setImageURI(
                                Uri.fromFile(photoFile)
                            )

                        } else {
                            imgDiary.setImageDrawable(null)
                        }

                    } else {
                        imgDiary.setImageDrawable(null)
                    }

                } else {

                    editDiaryMemo.setText("")
                    selectedPhotoPath = null
                    imgDiary.setImageDrawable(null)
                }
            }
            .addOnFailureListener { e ->

                Toast.makeText(
                    this,
                    "일기를 불러오지 못했습니다: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    // dp를 px로 변환
    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
