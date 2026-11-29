
package com.ljh.formydog

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // XML에 만든 화면 요소 가져오기
        val name = findViewById<EditText>(R.id.editDogName)
        val age = findViewById<EditText>(R.id.editDogAge)
        val weight = findViewById<EditText>(R.id.editDogWeight)

        val btnSave = findViewById<Button>(R.id.btnSave)
        val result = findViewById<TextView>(R.id.txtResult)

        // 저장 버튼 클릭 이벤트
        btnSave.setOnClickListener {

            val dogName = name.text.toString()
            val dogAge = age.text.toString()
            val dogWeight = weight.text.toString()

            if (dogName == "" || dogAge == "" || dogWeight == "") {

                Toast.makeText(this, "모든 정보를 입력해주세요.", Toast.LENGTH_SHORT).show()

            } else {

                // 새로운 화면으로 이동하기 위한 Intent 생성
                val intent = Intent(this, ProfileActivity::class.java)

                // 강아지 정보 전달
                intent.putExtra("name", dogName)
                intent.putExtra("age", dogAge)
                intent.putExtra("weight", dogWeight)

                // 화면 이동
                startActivity(intent)
            }
        }
    }
}
