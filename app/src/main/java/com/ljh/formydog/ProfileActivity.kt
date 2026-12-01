package com.ljh.formydog
//
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class ProfileActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        // 화면에 있는 글자와 버튼 가져오기
        val profileText = findViewById<TextView>(R.id.txtProfile)
        val backButton = findViewById<Button>(R.id.btnBack)

        // 앞 화면에서 받은 반려견 정보
        val dogName = intent.getStringExtra("name")
        val dogAge = intent.getStringExtra("age")
        val dogWeight = intent.getStringExtra("weight")

        // 반려견 정보 화면에 보여주기
        profileText.text = "강아지 이름: $dogName\n" +
                "강아지 나이: ${dogAge}살\n" +
                "강아지 몸무게: ${dogWeight}kg"

        // 버튼을 누르면 이전 화면으로 돌아가기
        backButton.setOnClickListener {
            finish()
        }
    }
}
