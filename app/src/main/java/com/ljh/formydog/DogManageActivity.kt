package com.ljh.formydog

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.ljh.formydog.data.DogFirestoreRepository
import java.io.File
import java.io.FileOutputStream

class DogManageActivity : AppCompatActivity() {

    private val sizeList = arrayOf("소형견", "중형견", "대형견")

    private lateinit var repository: DogFirestoreRepository

    private lateinit var dogId: EditText
    private lateinit var dogName: EditText
    private lateinit var dogAge: EditText
    private lateinit var dogWeight: EditText
    private lateinit var dogSize: Spinner
    private lateinit var imgDogProfile: ImageView

    private var selectedImageBitmap: Bitmap? = null

    // 갤러리에서 사진 선택
    private val imagePicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->

            if (uri != null) {
                try {
                    val inputStream = contentResolver.openInputStream(uri)
                    selectedImageBitmap = BitmapFactory.decodeStream(inputStream)
                    inputStream?.close()

                    if (selectedImageBitmap != null) {
                        imgDogProfile.setImageBitmap(selectedImageBitmap)
                    } else {
                        Toast.makeText(
                            this,
                            "사진을 불러오지 못했습니다.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                } catch (e: Exception) {
                    Toast.makeText(
                        this,
                        "사진 선택에 실패했습니다.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dog_manage)

        repository = DogFirestoreRepository()

        // 입력창 연결
        dogId = findViewById(R.id.editDogId)
        dogName = findViewById(R.id.editDogName)
        dogAge = findViewById(R.id.editDogAge)
        dogWeight = findViewById(R.id.editDogWeight)
        dogSize = findViewById(R.id.spinnerDogSize)
        imgDogProfile = findViewById(R.id.imgDogProfile)

        // 크기 선택 메뉴 설정
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            sizeList
        )

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        dogSize.adapter = adapter

        // 뒤로 가기
        findViewById<TextView>(R.id.btnBack).setOnClickListener {
            finish()
        }

        // 사진 선택 버튼
        findViewById<Button>(R.id.btnSelectDogImage).setOnClickListener {
            imagePicker.launch("image/*")
        }

        // 버튼 연결
        val btnSave = findViewById<Button>(R.id.btnSaveDog)
        val btnUpdate = findViewById<Button>(R.id.btnUpdateDog)
        val btnDelete = findViewById<Button>(R.id.btnDeleteDog)

        // 선택된 반려견 정보 불러오기
        loadSelectedDog()

        // 반려견 등록
        btnSave.setOnClickListener {

            val name = dogName.text.toString().trim()
            val age = dogAge.text.toString()
            val size = dogSize.selectedItem.toString()
            val weight = dogWeight.text.toString()

            if (name.isEmpty() || age.isEmpty() || weight.isEmpty()) {
                Toast.makeText(
                    this,
                    "모든 정보를 입력해주세요.",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            val ageValue = age.toIntOrNull()
            val weightValue = weight.toFloatOrNull()

            if (ageValue == null || weightValue == null) {
                Toast.makeText(
                    this,
                    "나이와 몸무게를 올바르게 입력해주세요.",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            repository.saveDog(
                name = name,
                age = ageValue,
                size = size,
                weight = weightValue,

                onSuccess = { documentId ->

                    if (selectedImageBitmap != null) {
                        saveProfileImage(documentId, selectedImageBitmap!!)
                    }

                    getSharedPreferences("DogInfo", MODE_PRIVATE).edit()
                        .putString("dogDocumentId", documentId)
                        .putString("dogName", name)
                        .apply()

                    Toast.makeText(
                        this,
                        "강아지 등록 완료!",
                        Toast.LENGTH_SHORT
                    ).show()

                    clearInputs()
                },

                onFailure = { exception ->
                    Toast.makeText(
                        this,
                        "등록 실패: ${exception.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }

        // 반려견 정보 수정
        btnUpdate.setOnClickListener {

            val id = dogId.text.toString()
            val name = dogName.text.toString().trim()
            val age = dogAge.text.toString()
            val size = dogSize.selectedItem.toString()
            val weight = dogWeight.text.toString()

            if (id.isEmpty() || name.isEmpty() ||
                age.isEmpty() || weight.isEmpty()
            ) {
                Toast.makeText(
                    this,
                    "수정할 반려견을 선택하고 모든 정보를 입력해주세요.",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            val ageValue = age.toIntOrNull()
            val weightValue = weight.toFloatOrNull()

            if (ageValue == null || weightValue == null) {
                Toast.makeText(
                    this,
                    "나이와 몸무게를 올바르게 입력해주세요.",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            repository.updateDog(
                documentId = id,
                name = name,
                age = ageValue,
                size = size,
                weight = weightValue,

                onSuccess = {

                    val prefs = getSharedPreferences(
                        "DogInfo",
                        MODE_PRIVATE
                    )

                    if (prefs.getString("dogDocumentId", null) == id) {
                        prefs.edit()
                            .putString("dogName", name)
                            .apply()
                    }

                    if (selectedImageBitmap != null) {
                        saveProfileImage(id, selectedImageBitmap!!)
                    }

                    Toast.makeText(
                        this,
                        "수정 완료!",
                        Toast.LENGTH_SHORT
                    ).show()

                    selectedImageBitmap = null
                },

                onFailure = { exception ->
                    Toast.makeText(
                        this,
                        "수정 실패: ${exception.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }

        // 반려견 정보 삭제
        btnDelete.setOnClickListener {

            val id = dogId.text.toString()

            if (id.isEmpty()) {
                Toast.makeText(
                    this,
                    "삭제할 반려견을 먼저 선택해주세요.",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            repository.deleteDog(
                documentId = id,

                onSuccess = {

                    // 해당 반려견 프로필 사진도 삭제
                    val imageFile = File(
                        filesDir,
                        "dog_profiles/$id.jpg"
                    )

                    if (imageFile.exists()) {
                        imageFile.delete()
                    }

                    val prefs = getSharedPreferences(
                        "DogInfo",
                        MODE_PRIVATE
                    )

                    if (prefs.getString("dogDocumentId", null) == id) {
                        prefs.edit()
                            .clear()
                            .apply()
                    }

                    Toast.makeText(
                        this,
                        "삭제 완료!",
                        Toast.LENGTH_SHORT
                    ).show()

                    clearInputs()
                },

                onFailure = { exception ->
                    Toast.makeText(
                        this,
                        "삭제 실패: ${exception.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }
    }

    // 프로필 사진 저장
    private fun saveProfileImage(
        documentId: String,
        bitmap: Bitmap
    ) {
        try {
            val directory = File(filesDir, "dog_profiles")

            if (!directory.exists()) {
                directory.mkdirs()
            }

            val imageFile = File(directory, "$documentId.jpg")

            FileOutputStream(imageFile).use { output ->
                bitmap.compress(
                    Bitmap.CompressFormat.JPEG,
                    90,
                    output
                )
            }

            selectedImageBitmap = null

        } catch (e: Exception) {
            Toast.makeText(
                this,
                "프로필 사진 저장에 실패했습니다.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // 저장된 프로필 사진 불러오기
    private fun loadProfileImage(documentId: String) {

        val imageFile = File(
            filesDir,
            "dog_profiles/$documentId.jpg"
        )

        if (imageFile.exists()) {
            val bitmap = BitmapFactory.decodeFile(imageFile.absolutePath)
            imgDogProfile.setImageBitmap(bitmap)
        } else {
            imgDogProfile.setImageResource(
                android.R.drawable.ic_menu_camera
            )
        }
    }

    // 선택된 반려견 정보 불러오기
    private fun loadSelectedDog() {

        val prefs = getSharedPreferences("DogInfo", MODE_PRIVATE)
        val selectedDogId = prefs.getString("dogDocumentId", "") ?: ""

        if (selectedDogId.isEmpty()) return

        repository.getDogs(
            onSuccess = { dogs ->

                val selectedDog = dogs.find {
                    it.id == selectedDogId
                }

                if (selectedDog != null) {

                    dogId.setText(selectedDog.id)
                    dogName.setText(selectedDog.getString("name") ?: "")

                    val age = selectedDog.getLong("age")?.toInt() ?: 0
                    dogAge.setText(age.toString())

                    val weight =
                        (selectedDog.get("weight") as? Number)?.toFloat() ?: 0f
                    dogWeight.setText(weight.toString())

                    val size = selectedDog.getString("size") ?: ""
                    val sizeIndex = sizeList.indexOf(size)

                    if (sizeIndex >= 0) {
                        dogSize.setSelection(sizeIndex)
                    }

                    loadProfileImage(selectedDog.id)
                }
            },

            onFailure = { exception ->
                Toast.makeText(
                    this,
                    "반려견 정보를 불러오지 못했습니다: ${exception.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    // 입력창 초기화
    private fun clearInputs() {
        dogId.text.clear()
        dogName.text.clear()
        dogAge.text.clear()
        dogWeight.text.clear()
        dogSize.setSelection(0)

        selectedImageBitmap = null

        imgDogProfile.setImageResource(
            android.R.drawable.ic_menu_camera
        )
    }
}
