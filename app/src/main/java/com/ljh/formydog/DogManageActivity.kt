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

    // 반려견 크기 선택 목록
    private val dogSizes = arrayOf("소형견", "중형견", "대형견")

    private lateinit var dogRepository: DogFirestoreRepository

    // 반려견 정보를 입력하는 칸
    private lateinit var dogIdInput: EditText
    private lateinit var dogNameInput: EditText
    private lateinit var dogAgeInput: EditText
    private lateinit var dogWeightInput: EditText
    private lateinit var dogSizeSelect: Spinner

    // 반려견 사진
    private lateinit var dogProfileImage: ImageView

    // 새로 선택한 사진
    private var selectedDogImage: Bitmap? = null

    // 갤러리에서 반려견 사진 선택하기
    private val imagePicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { imageUri ->

            if (imageUri != null) {
                try {
                    val inputStream = contentResolver.openInputStream(imageUri)
                    selectedDogImage = BitmapFactory.decodeStream(inputStream)
                    inputStream?.close()

                    if (selectedDogImage != null) {

                        dogProfileImage.setImageBitmap(selectedDogImage)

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

        dogRepository = DogFirestoreRepository()

        // 화면에 있는 입력칸 가져오기
        dogIdInput = findViewById(R.id.editDogId)
        dogNameInput = findViewById(R.id.editDogName)
        dogAgeInput = findViewById(R.id.editDogAge)
        dogWeightInput = findViewById(R.id.editDogWeight)
        dogSizeSelect = findViewById(R.id.spinnerDogSize)
        dogProfileImage = findViewById(R.id.imgDogProfile)

        // 반려견 크기 선택 메뉴 만들기
        val sizeAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            dogSizes
        )

        sizeAdapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        dogSizeSelect.adapter = sizeAdapter

        // 뒤로 가기 버튼
        findViewById<TextView>(R.id.btnBack).setOnClickListener {
            finish()
        }

        // 사진 선택 버튼
        findViewById<Button>(R.id.btnSelectDogImage).setOnClickListener {
            imagePicker.launch("image/*")
        }

        // 등록, 수정, 삭제 버튼 가져오기
        val saveButton = findViewById<Button>(R.id.btnSaveDog)
        val updateButton = findViewById<Button>(R.id.btnUpdateDog)
        val deleteButton = findViewById<Button>(R.id.btnDeleteDog)

        // 이전에 선택한 반려견 정보 불러오기
        loadSelectedDog()

        // 반려견 등록 버튼
        saveButton.setOnClickListener {

            // 입력한 반려견 정보 가져오기
            val name = dogNameInput.text.toString().trim()
            val age = dogAgeInput.text.toString()
            val size = dogSizeSelect.selectedItem.toString()
            val weight = dogWeightInput.text.toString()

            // 비어 있는 항목이 있는지 확인
            if (name.isEmpty() || age.isEmpty() || weight.isEmpty()) {

                Toast.makeText(
                    this,
                    "모든 정보를 입력해주세요.",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            // 나이와 몸무게가 숫자인지 확인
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

            // 입력한 반려견 정보 Firestore에 저장하기
            dogRepository.saveDog(
                name = name,
                age = ageValue,
                size = size,
                weight = weightValue,

                onSuccess = { documentId ->

                    // 사진을 선택했다면 함께 저장하기
                    if (selectedDogImage != null) {
                        saveProfileImage(documentId, selectedDogImage!!)
                    }

                    Toast.makeText(
                        this,
                        "강아지 등록 완료!",
                        Toast.LENGTH_SHORT
                    ).show()

                    // 입력한 내용 비우기
                    clearInputs()
                },

                onFailure = { error ->

                    Toast.makeText(
                        this,
                        "등록 실패: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }

        // 반려견 정보 수정 버튼
        updateButton.setOnClickListener {

            // 수정할 반려견 정보 가져오기
            val id = dogIdInput.text.toString()
            val name = dogNameInput.text.toString().trim()
            val age = dogAgeInput.text.toString()
            val size = dogSizeSelect.selectedItem.toString()
            val weight = dogWeightInput.text.toString()

            // 반려견을 선택했는지, 모든 정보를 입력했는지 확인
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

            // 나이와 몸무게가 숫자인지 확인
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

            // 수정한 정보 Firestore에 저장하기
            dogRepository.updateDog(
                documentId = id,
                name = name,
                age = ageValue,
                size = size,
                weight = weightValue,

                onSuccess = {

                    // 현재 선택한 반려견의 이름도 바꾸기
                    val savedInfo = getSharedPreferences(
                        "DogInfo",
                        MODE_PRIVATE
                    )

                    if (savedInfo.getString("dogDocumentId", null) == id) {
                        savedInfo.edit()
                            .putString("dogName", name)
                            .apply()
                    }

                    // 새 사진을 선택했다면 사진도 바꾸기
                    if (selectedDogImage != null) {
                        saveProfileImage(id, selectedDogImage!!)
                    }

                    Toast.makeText(
                        this,
                        "수정 완료!",
                        Toast.LENGTH_SHORT
                    ).show()

                    selectedDogImage = null
                },

                onFailure = { error ->

                    Toast.makeText(
                        this,
                        "수정 실패: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }

        // 반려견 삭제 버튼
        deleteButton.setOnClickListener {

            val id = dogIdInput.text.toString()

            // 삭제할 반려견을 선택했는지 확인
            if (id.isEmpty()) {

                Toast.makeText(
                    this,
                    "삭제할 반려견을 먼저 선택해주세요.",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            // Firestore에서 반려견 정보 삭제하기
            dogRepository.deleteDog(
                documentId = id,

                onSuccess = {

                    // 반려견의 사진도 함께 삭제하기
                    val imageFile = File(
                        filesDir,
                        "dog_profiles/$id.jpg"
                    )

                    if (imageFile.exists()) {
                        imageFile.delete()
                    }

                    // 삭제한 반려견이 현재 선택한 반려견인지 확인
                    val savedInfo = getSharedPreferences(
                        "DogInfo",
                        MODE_PRIVATE
                    )

                    if (savedInfo.getString("dogDocumentId", null) == id) {
                        savedInfo.edit()
                            .clear()
                            .apply()
                    }

                    Toast.makeText(
                        this,
                        "삭제 완료!",
                        Toast.LENGTH_SHORT
                    ).show()

                    // 입력한 내용 비우기
                    clearInputs()
                },

                onFailure = { error ->

                    Toast.makeText(
                        this,
                        "삭제 실패: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }
    }

    // 반려견 사진 저장하기
    private fun saveProfileImage(
        documentId: String,
        bitmap: Bitmap
    ) {
        try {
            // 사진을 저장할 폴더 만들기
            val imageFolder = File(filesDir, "dog_profiles")

            if (!imageFolder.exists()) {
                imageFolder.mkdirs()
            }

            // 반려견 번호를 이름으로 사진 저장하기
            val imageFile = File(imageFolder, "$documentId.jpg")

            FileOutputStream(imageFile).use { output ->

                bitmap.compress(
                    Bitmap.CompressFormat.JPEG,
                    90,
                    output
                )
            }

            selectedDogImage = null

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "프로필 사진 저장에 실패했습니다.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // 저장된 반려견 사진 불러오기
    private fun loadProfileImage(documentId: String) {

        val imageFile = File(
            filesDir,
            "dog_profiles/$documentId.jpg"
        )

        if (imageFile.exists()) {

            val picture = BitmapFactory.decodeFile(imageFile.absolutePath)
            dogProfileImage.setImageBitmap(picture)

        } else {

            dogProfileImage.setImageResource(
                android.R.drawable.ic_menu_camera
            )
        }
    }

    // 이전에 선택한 반려견 정보 불러오기
    private fun loadSelectedDog() {

        val savedInfo = getSharedPreferences("DogInfo", MODE_PRIVATE)
        val selectedDogId = savedInfo.getString("dogDocumentId", "") ?: ""

        if (selectedDogId.isEmpty()) return

        dogRepository.getDogs(

            onSuccess = { dogDocuments ->

                // 저장된 번호와 같은 반려견 찾기
                val selectedDog = dogDocuments.find {
                    it.id == selectedDogId
                }

                if (selectedDog != null) {

                    // 반려견 정보 입력칸에 보여주기
                    dogIdInput.setText(selectedDog.id)
                    dogNameInput.setText(
                        selectedDog.getString("name") ?: ""
                    )

                    val age = selectedDog.getLong("age")?.toInt() ?: 0
                    dogAgeInput.setText(age.toString())

                    val weight =
                        (selectedDog.get("weight") as? Number)?.toFloat() ?: 0f

                    dogWeightInput.setText(weight.toString())

                    // 반려견 크기 선택하기
                    val size = selectedDog.getString("size") ?: ""
                    val sizeIndex = dogSizes.indexOf(size)

                    if (sizeIndex >= 0) {
                        dogSizeSelect.setSelection(sizeIndex)
                    }

                    // 반려견 사진 불러오기
                    loadProfileImage(selectedDog.id)
                }
            },

            onFailure = { error ->

                Toast.makeText(
                    this,
                    "반려견 정보를 불러오지 못했습니다: ${error.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    // 입력한 내용 비우기
    private fun clearInputs() {

        dogIdInput.text.clear()
        dogNameInput.text.clear()
        dogAgeInput.text.clear()
        dogWeightInput.text.clear()

        dogSizeSelect.setSelection(0)

        selectedDogImage = null

        dogProfileImage.setImageResource(
            android.R.drawable.ic_menu_camera
        )
    }
}
