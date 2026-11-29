
package com.ljh.formydog

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        // Firebase 인증 객체 연결
        auth = FirebaseAuth.getInstance()

        // 화면 요소 연결
        val email = findViewById<EditText>(R.id.editEmail)
        val password = findViewById<EditText>(R.id.editPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val btnRegister = findViewById<Button>(R.id.btnRegister)
        val message = findViewById<TextView>(R.id.txtMessage)

        // 로그인 버튼 클릭
        btnLogin.setOnClickListener {

            // 입력한 값 가져오기
            val userEmail = email.text.toString().trim()
            val userPassword = password.text.toString()

            // 빈칸 확인
            if (userEmail.isEmpty() || userPassword.isEmpty()) {

                message.text = "이메일과 비밀번호를 입력해주세요."

            } else {

                // Firebase 로그인 요청
                auth.signInWithEmailAndPassword(
                    userEmail,
                    userPassword
                ).addOnCompleteListener(this) { task ->

                    if (task.isSuccessful) {

                        Toast.makeText(
                            this,
                            "로그인 성공!",
                            Toast.LENGTH_SHORT
                        ).show()

                        val intent = Intent(this, HomeActivity::class.java)
                        startActivity(intent)
                        finish()

                    } else {

                        message.text = "로그인 실패: 이메일 또는 비밀번호를 확인해주세요."
                    }
                }
            }
        }
        // 회원가입 버튼 클릭
        btnRegister.setOnClickListener {

            val intent = Intent(this, RegisterActivity::class.java)
            startActivity(intent)

        }
    }
}
