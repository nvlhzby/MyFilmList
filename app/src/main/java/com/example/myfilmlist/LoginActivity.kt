package com.example.myfilmlist

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private val db = FirebaseFirestore.getInstance()

    override fun onStart() {
        super.onStart()
        val sharedPref = getSharedPreferences("UserSession", MODE_PRIVATE)
        val isLoggedIn = sharedPref.getBoolean("isLoggedIn", false)
        val isAdmin = sharedPref.getBoolean("isAdmin", false)
        val currentUser = FirebaseAuth.getInstance().currentUser

        if (isLoggedIn) {
            if (currentUser == null) {
                sharedPref.edit().clear().apply()
                return
            }

            db.collection("users").document(currentUser.uid).get()
                .addOnSuccessListener { document ->
                    if (isFinishing || isDestroyed) return@addOnSuccessListener
                    val isBanned = document.getBoolean("isBanned") ?: false
                    val role = document.getString("role") ?: "user"
                    val isUserAdmin = role.equals("admin", ignoreCase = true)

                    if (isBanned) {
                        FirebaseAuth.getInstance().signOut()
                        sharedPref.edit().clear().apply()
                        Toast.makeText(this, "Akun Anda telah dinonaktifkan oleh Admin!", Toast.LENGTH_LONG).show()
                        return@addOnSuccessListener
                    }

                    val targetIsAdmin = isAdmin && isUserAdmin
                    if (targetIsAdmin) {
                        startActivity(Intent(this, AdminMainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        })
                    } else {
                        if (isAdmin && !isUserAdmin) {
                            sharedPref.edit().putBoolean("isAdmin", false).apply()
                        }
                        startActivity(Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        })
                    }
                    finish()
                }
                .addOnFailureListener {
                    if (isFinishing || isDestroyed) return@addOnFailureListener
                    if (isAdmin) {
                        startActivity(Intent(this, AdminMainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        })
                    } else {
                        startActivity(Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        })
                    }
                    finish()
                }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()

        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val tvGoToRegister = findViewById<TextView>(R.id.tvGoToRegister)

        // PASTIKAN ID INI SESUAI DENGAN XML KAMU (Tombol/Teks Login Admin)
        val btnAdminLogin = findViewById<View>(R.id.btnAdminLogin)

        tvGoToRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        // --- TOMBOL 1: LOGIN SEBAGAI USER BIASA ---
        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Email dan Password harus diisi!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Panggil fungsi login dengan status admin = false
            prosesLogin(email, password, isLoginAdmin = false)
        }

        // --- TOMBOL 2: LOGIN SEBAGAI ADMIN ---
        btnAdminLogin?.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Email dan Password harus diisi!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Panggil fungsi login dengan status admin = true
            prosesLogin(email, password, isLoginAdmin = true)
        }
    }

    // --- FUNGSI PINTAR UNTUK MENGELOLA LOGIKA BERDASARKAN TOMBOL ---
    private fun prosesLogin(email: String, pass: String, isLoginAdmin: Boolean) {
        auth.signInWithEmailAndPassword(email, pass)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    val uid = auth.currentUser?.uid ?: ""

                    db.collection("users").document(uid).get().addOnSuccessListener { document ->
                        if (document.exists()) {
                            val isBanned = document.getBoolean("isBanned") ?: false
                            val role = document.getString("role") ?: "user"
                            val isUserAdmin = role.equals("admin", ignoreCase = true)

                            if (isBanned) {
                                auth.signOut()
                                Toast.makeText(this, "Akun Anda telah dinonaktifkan oleh Admin!", Toast.LENGTH_LONG).show()
                                return@addOnSuccessListener
                            }

                            // CEK TOMBOL MANA YANG DITEKAN
                            if (isLoginAdmin) {
                                // Jika klik "Login Sebagai Admin"
                                if (isUserAdmin) {
                                    simpanSesiDanPindah(isAdmin = true) // Lolos ke dasbor admin
                                } else {
                                    // User biasa mencoba masuk jadi admin -> TOLAK!
                                    auth.signOut()
                                    Toast.makeText(this, "Hanya admin yang bisa login!", Toast.LENGTH_LONG).show()
                                }
                            } else {
                                // Jika klik "Login" biasa
                                // Admin atau User, keduanya akan diarahkan ke dasbor User Biasa
                                simpanSesiDanPindah(isAdmin = false)
                            }
                        } else {
                            // Untuk akun lama yang belum terdaftar di database
                            if (isLoginAdmin) {
                                // Jika nekat klik login admin padahal data belum ada -> Tolak!
                                auth.signOut()
                                Toast.makeText(this, "Hanya admin yang bisa login!", Toast.LENGTH_LONG).show()
                            } else {
                                buatProfilOtomatis(uid, email)
                            }
                        }
                    }.addOnFailureListener { e ->
                        Toast.makeText(this, "Gagal memuat data akun: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(this, "Login Gagal: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun simpanSesiDanPindah(isAdmin: Boolean) {
        getSharedPreferences("UserSession", MODE_PRIVATE).edit()
            .putBoolean("isLoggedIn", true)
            .putBoolean("isAdmin", isAdmin)
            .apply()

        if (isAdmin) {
            startActivity(Intent(this, AdminMainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
        } else {
            startActivity(Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
        }
        finish()
    }

    private fun buatProfilOtomatis(uid: String, email: String) {
        val userMap = hashMapOf(
            "username" to email.substringBefore("@"),
            "email" to email,
            "role" to "user",
            "isBanned" to false
        )
        db.collection("users").document(uid).set(userMap)
            .addOnSuccessListener {
                simpanSesiDanPindah(isAdmin = false)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Gagal membuat profil: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }
}