package com.ljh.formydog
//
import android.os.Bundle
import android.content.Intent
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : AppCompatActivity() {

    private lateinit var firebaseAuth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        // Firebase 로그인 기능 가져오기
        firebaseAuth = FirebaseAuth.getInstance()

        // 화면에 있는 입력칸과 버튼 가져오기
        val emailInput = findViewById<EditText>(R.id.editEmail)
        val passwordInput = findViewById<EditText>(R.id.editPassword)
        val loginButton = findViewById<Button>(R.id.btnLogin)
        val registerButton = findViewById<Button>(R.id.btnRegister)
        val messageText = findViewById<TextView>(R.id.txtMessage)

        // 로그인 버튼을 누르면 실행
        loginButton.setOnClickListener {

            // 입력한 이메일과 비밀번호 가져오기
            val email = emailInput.text.toString().trim()
            val password = passwordInput.text.toString()

            // 이메일이나 비밀번호가 비어 있는지 확인
            if (email.isEmpty() || password.isEmpty()) {

                messageText.text = "이메일과 비밀번호를 입력해주세요."

            } else {

                // 입력한 정보로 Firebase 로그인하기
                firebaseAuth.signInWithEmailAndPassword(
                    email,
                    password
                ).addOnCompleteListener(this) { result ->

                    if (result.isSuccessful) {

                        // 로그인이 성공하면 홈 화면으로 이동
                        Toast.makeText(
                            this,
                            "로그인 성공!",
                            Toast.LENGTH_SHORT
                        ).show()

                        val nextScreen = Intent(this, HomeActivity::class.java)
                        startActivity(nextScreen)
                        finish()

                    } else {

                        // 로그인이 실패하면 안내 메시지 보여주기
                        messageText.text = "로그인 실패: 이메일 또는 비밀번호를 확인해주세요."
                    }
                }
            }
        }

        // 회원가입 버튼을 누르면 회원가입 화면으로 이동
        registerButton.setOnClickListener {

            val nextScreen = Intent(this, RegisterActivity::class.java)
            startActivity(nextScreen)
        }
    }
}
