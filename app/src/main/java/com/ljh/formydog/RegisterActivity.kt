package com.ljh.formydog

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

class RegisterActivity : AppCompatActivity() {

    private lateinit var firebaseAuth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        // Firebase 회원가입 기능 가져오기
        firebaseAuth = FirebaseAuth.getInstance()

        // 화면에 있는 입력칸과 버튼 가져오기
        val emailInput = findViewById<EditText>(R.id.editRegisterEmail)
        val passwordInput = findViewById<EditText>(R.id.editRegisterPassword)
        val passwordCheckInput = findViewById<EditText>(R.id.editRegisterPasswordCheck)

        val registerButton = findViewById<Button>(R.id.btnRegisterSubmit)
        val messageText = findViewById<TextView>(R.id.txtRegisterMessage)

        // 회원가입 버튼을 누르면 실행
        registerButton.setOnClickListener {

            // 입력한 이메일과 비밀번호 가져오기
            val email = emailInput.text.toString().trim()
            val password = passwordInput.text.toString()
            val checkPassword = passwordCheckInput.text.toString()

            // 입력하지 않은 항목이 있는지 확인
            if (email.isEmpty() ||
                password.isEmpty() ||
                checkPassword.isEmpty()) {

                messageText.text = "모든 항목을 입력해주세요."
            }
            // 이메일 형식이 올바른지 확인
            else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

                messageText.text = "올바른 이메일 주소를 입력해주세요."
            }

            // 두 비밀번호가 같은지 확인
            else if (password != checkPassword) {

                messageText.text = "비밀번호가 일치하지 않습니다."
            }

            // 비밀번호가 6자리 이상인지 확인
            else if (password.length < 6) {

                messageText.text = "비밀번호는 6자리 이상 입력해주세요."
            }

            else {

                // 입력한 정보로 Firebase 회원가입하기
                firebaseAuth.createUserWithEmailAndPassword(
                    email,
                    password
                ).addOnCompleteListener(this) { result ->

                    if (result.isSuccessful) {

                        // 회원가입이 성공하면 안내 메시지 보여주기
                        Toast.makeText(
                            this,
                            "회원가입 성공!",
                            Toast.LENGTH_SHORT
                        ).show()

                        // 로그인 화면으로 돌아가기
                        finish()

                    } else {

                        val errorMessage = when (result.exception) {

                            is com.google.firebase.auth.FirebaseAuthUserCollisionException ->
                                "이미 가입된 이메일입니다."

                            is com.google.firebase.auth.FirebaseAuthInvalidCredentialsException ->
                                "이메일 형식이 올바르지 않습니다."

                            else ->
                                "회원가입에 실패했습니다. 다시 시도해주세요."
                        }

                        messageText.text = errorMessage
                    }
                }
            }
        }
    }
}
