//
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

        // 반려견 이름, 나이, 몸무게 입력칸
        val dogName = findViewById<EditText>(R.id.editDogName)
        val dogAge = findViewById<EditText>(R.id.editDogAge)
        val dogWeight = findViewById<EditText>(R.id.editDogWeight)

        val saveButton = findViewById<Button>(R.id.btnSave)
        val resultText = findViewById<TextView>(R.id.txtResult)

        // 저장 버튼을 누르면 입력한 내용 확인
        saveButton.setOnClickListener {

            val name = dogName.text.toString()
            val age = dogAge.text.toString()
            val weight = dogWeight.text.toString()

            // 하나라도 입력하지 않았다면 안내 메시지 표시
            if (name == "" || age == "" || weight == "") {

                Toast.makeText(
                    this,
                    "모든 정보를 입력해주세요.",
                    Toast.LENGTH_SHORT
                ).show()

            } else {

                // 입력한 반려견 정보를 다음 화면으로 보내기
                val nextScreen = Intent(this, ProfileActivity::class.java)

                nextScreen.putExtra("name", name)
                nextScreen.putExtra("age", age)
                nextScreen.putExtra("weight", weight)

                startActivity(nextScreen)
            }
        }
    }
}
