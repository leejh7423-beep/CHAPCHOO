package com.ljh.formydog

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

class RegisterActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        // Firebase 인증 객체 연결
        auth = FirebaseAuth.getInstance()

        // 화면 요소 연결
        val email = findViewById<EditText>(R.id.editRegisterEmail)
        val password = findViewById<EditText>(R.id.editRegisterPassword)
        val passwordCheck = findViewById<EditText>(R.id.editRegisterPasswordCheck)

        val btnRegister = findViewById<Button>(R.id.btnRegisterSubmit)
        val message = findViewById<TextView>(R.id.txtRegisterMessage)

        // 회원가입 버튼 클릭
        btnRegister.setOnClickListener {

            // 입력한 값 가져오기
            val userEmail = email.text.toString().trim()
            val userPassword = password.text.toString()
            val checkPassword = passwordCheck.text.toString()

            // 빈칸 확인
            if (userEmail.isEmpty() ||
                userPassword.isEmpty() ||
                checkPassword.isEmpty()) {

                message.text = "모든 항목을 입력해주세요."

            }
            // 비밀번호 일치 확인
            else if (userPassword != checkPassword) {

                message.text = "비밀번호가 일치하지 않습니다."

            }
            // 비밀번호 길이 확인
            else if (userPassword.length < 6) {

                message.text = "비밀번호는 6자리 이상 입력해주세요."

            }
            else {

                // Firebase 회원가입 요청
                auth.createUserWithEmailAndPassword(
                    userEmail,
                    userPassword
                ).addOnCompleteListener(this) { task ->

                    if (task.isSuccessful) {

                        Toast.makeText(
                            this,
                            "회원가입 성공!",
                            Toast.LENGTH_SHORT
                        ).show()

                        // 회원가입 화면 종료 후 로그인 화면으로 돌아가기
                        finish()

                    } else {

                        message.text = "회원가입 실패: ${
                            task.exception?.message ?: "다시 시도해주세요."
                        }"
                    }
                }
            }
        }
    }
}
