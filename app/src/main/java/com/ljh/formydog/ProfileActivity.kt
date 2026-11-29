package com.ljh.formydog

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class ProfileActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        // 화면 요소 연결
        val txtProfile = findViewById<TextView>(R.id.txtProfile)
        val btnBack = findViewById<Button>(R.id.btnBack)

        // 이전 화면에서 전달한 정보 가져오기
        val name = intent.getStringExtra("name")
        val age = intent.getStringExtra("age")
        val weight = intent.getStringExtra("weight")

        // 전달받은 정보 출력
        txtProfile.text = "강아지 이름: $name\n" +
                "강아지 나이: ${age}살\n" +
                "강아지 몸무게: ${weight}kg"

        // 뒤로 가기 버튼
        btnBack.setOnClickListener {
            finish()
        }
    }
}
