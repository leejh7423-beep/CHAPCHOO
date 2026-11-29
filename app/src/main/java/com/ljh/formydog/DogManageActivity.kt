package com.ljh.formydog

import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.ljh.formydog.data.DogFirestoreRepository

class DogManageActivity : AppCompatActivity() {

    private val sizeList = arrayOf("소형견", "중형견", "대형견")

    private lateinit var repository: DogFirestoreRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dog_manage)

        repository = DogFirestoreRepository()

        // 입력창 연결
        val dogId = findViewById<EditText>(R.id.editDogId)
        val dogName = findViewById<EditText>(R.id.editDogName)
        val dogAge = findViewById<EditText>(R.id.editDogAge)
        val dogWeight = findViewById<EditText>(R.id.editDogWeight)
        val dogSize = findViewById<Spinner>(R.id.spinnerDogSize)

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
        //뒤로 가기 버튼
        val btnBack = findViewById<TextView>(R.id.btnBack)

        btnBack.setOnClickListener {
            finish()
        }

        // 버튼 연결
        val btnSave = findViewById<Button>(R.id.btnSaveDog)
        val btnUpdate = findViewById<Button>(R.id.btnUpdateDog)
        val btnDelete = findViewById<Button>(R.id.btnDeleteDog)

        // 강아지 목록 영역
        val dogListContainer =
            findViewById<LinearLayout>(R.id.dogListContainer)

        val txtDogCount =
            findViewById<TextView>(R.id.txtDogCount)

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

            } else {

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

                    onSuccess = {
                        Toast.makeText(
                            this,
                            "강아지 등록 완료!",
                            Toast.LENGTH_SHORT
                        ).show()

                        clearInputs(
                            dogId,
                            dogName,
                            dogAge,
                            dogWeight,
                            dogSize
                        )

                        loadDogs(
                            dogListContainer,
                            txtDogCount,
                            dogId,
                            dogName,
                            dogAge,
                            dogWeight,
                            dogSize
                        )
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
        }

        // 강아지 정보 수정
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
                    "수정할 강아지 카드를 선택하고 모든 정보를 입력해주세요.",
                    Toast.LENGTH_SHORT
                ).show()

            } else {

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
                        val prefs =
                            getSharedPreferences("DogInfo", MODE_PRIVATE)

                        if (prefs.getString("dogDocumentId", null) == id) {
                            prefs.edit()
                                .putString("dogName", name)
                                .apply()
                        }

                        Toast.makeText(
                            this,
                            "수정 완료!",
                            Toast.LENGTH_SHORT
                        ).show()

                        loadDogs(
                            dogListContainer,
                            txtDogCount,
                            dogId,
                            dogName,
                            dogAge,
                            dogWeight,
                            dogSize
                        )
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
        }

        // 강아지 정보 삭제
        btnDelete.setOnClickListener {

            val id = dogId.text.toString()

            if (id.isEmpty()) {

                Toast.makeText(
                    this,
                    "삭제할 강아지 카드를 먼저 선택해주세요.",
                    Toast.LENGTH_SHORT
                ).show()

            } else {

                repository.deleteDog(
                    documentId = id,

                    onSuccess = {
                        val prefs =
                            getSharedPreferences("DogInfo", MODE_PRIVATE)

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

                        clearInputs(
                            dogId,
                            dogName,
                            dogAge,
                            dogWeight,
                            dogSize
                        )

                        loadDogs(
                            dogListContainer,
                            txtDogCount,
                            dogId,
                            dogName,
                            dogAge,
                            dogWeight,
                            dogSize
                        )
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

        // 처음 화면을 열었을 때 목록 조회
        loadDogs(
            dogListContainer,
            txtDogCount,
            dogId,
            dogName,
            dogAge,
            dogWeight,
            dogSize
        )
    }

    // 입력창 초기화
    private fun clearInputs(
        dogId: EditText,
        dogName: EditText,
        dogAge: EditText,
        dogWeight: EditText,
        dogSize: Spinner
    ) {
        dogId.text.clear()
        dogName.text.clear()
        dogAge.text.clear()
        dogWeight.text.clear()
        dogSize.setSelection(0)
    }

    // 강아지 목록 조회
    private fun loadDogs(
        container: LinearLayout,
        txtDogCount: TextView,
        dogId: EditText,
        dogName: EditText,
        dogAge: EditText,
        dogWeight: EditText,
        dogSize: Spinner
    ) {

        repository.getDogs(

            onSuccess = { dogs ->

                container.removeAllViews()

                txtDogCount.text = "등록된 반려견 ${dogs.size}마리"

                if (dogs.isEmpty()) {

                    val emptyText = TextView(this)
                    emptyText.text = "등록된 강아지가 없습니다."
                    emptyText.textSize = 14f
                    emptyText.setTextColor(Color.GRAY)
                    emptyText.gravity = Gravity.CENTER
                    emptyText.setPadding(16, 32, 16, 32)

                    container.addView(emptyText)

                } else {

                    for (dog in dogs) {

                        val documentId = dog.id
                        val name = dog.getString("name") ?: ""
                        val age = dog.getLong("age")?.toInt() ?: 0
                        val size = dog.getString("size") ?: ""
                        val weight =
                            (dog.get("weight") as? Number)?.toFloat() ?: 0f

                        // 카드 바깥 영역
                        val card = LinearLayout(this)
                        card.orientation = LinearLayout.HORIZONTAL
                        card.gravity = Gravity.CENTER_VERTICAL
                        card.setPadding(16, 14, 16, 14)

                        val background = GradientDrawable()
                        background.setColor(Color.rgb(247, 248, 245))
                        background.cornerRadius = 16f

                        card.background = background

                        val params = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        )

                        params.bottomMargin = 12

                        container.addView(card, params)

                        // 강아지 이모지
                        val emoji = TextView(this)
                        emoji.text = "🐶"
                        emoji.textSize = 32f
                        emoji.gravity = Gravity.CENTER

                        card.addView(
                            emoji,
                            LinearLayout.LayoutParams(60, 60)
                        )

                        // 강아지 정보 영역
                        val infoLayout = LinearLayout(this)
                        infoLayout.orientation = LinearLayout.VERTICAL
                        infoLayout.setPadding(12, 0, 0, 0)

                        card.addView(
                            infoLayout,
                            LinearLayout.LayoutParams(
                                0,
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                1f
                            )
                        )

                        // 이름
                        val nameText = TextView(this)
                        nameText.text = name
                        nameText.textSize = 17f
                        nameText.setTextColor(Color.rgb(52, 70, 56))
                        nameText.setTypeface(null, Typeface.BOLD)

                        infoLayout.addView(nameText)

                        // 크기, 나이, 몸무게
                        val detailText = TextView(this)
                        detailText.text =
                            "$size · ${age}살 · ${weight}kg"

                        detailText.textSize = 12f
                        detailText.setTextColor(Color.GRAY)

                        val detailParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        )

                        detailParams.topMargin = 6

                        infoLayout.addView(detailText, detailParams)

                        // 선택 안내
                        val arrow = TextView(this)
                        arrow.text = "›"
                        arrow.textSize = 26f
                        arrow.setTextColor(Color.rgb(82, 107, 79))

                        card.addView(arrow)

                        // 카드 클릭 시 입력창에 정보 표시
                        card.setOnClickListener {

                            dogId.setText(documentId)
                            dogName.setText(name)
                            dogAge.setText(age.toString())
                            dogWeight.setText(weight.toString())

                            val sizeIndex = sizeList.indexOf(size)

                            if (sizeIndex >= 0) {
                                dogSize.setSelection(sizeIndex)
                            }

                            Toast.makeText(
                                this,
                                "${name} 선택 완료!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            },

            onFailure = { exception ->
                Toast.makeText(
                    this,
                    "목록 조회 실패: ${exception.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        )
    }
}