package com.example.myfilmlist

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore // Tambahan Firestore

class RegisterActivity : AppCompatActivity() {

    // 1. Siapkan variabel untuk Firebase
    private lateinit var auth: FirebaseAuth
    private val db = FirebaseFirestore.getInstance() // Tambahan inisialisasi Firestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        // 2. Inisialisasi Firebase Auth
        auth = FirebaseAuth.getInstance()

        // 3. Menghubungkan variabel Kotlin dengan ID di XML
        val etName = findViewById<EditText>(R.id.etRegisterName)
        val etEmail = findViewById<EditText>(R.id.etRegisterEmail)
        val etPassword = findViewById<EditText>(R.id.etRegisterPassword)
        val btnRegister = findViewById<Button>(R.id.btnRegister)
        val tvGoToLogin = findViewById<TextView>(R.id.tvGoToLogin)

        // 4. Aksi jika teks "Sudah punya akun?" diklik
        tvGoToLogin.setOnClickListener {
            // Menutup halaman register dan otomatis kembali ke halaman login
            finish()
        }

        // 5. Aksi jika tombol "Daftar Sekarang" diklik
        btnRegister.setOnClickListener {
            val name = etName.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            // Cek apakah ada kolom yang kosong
            if (name.isEmpty() || email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Semua kolom harus diisi!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Cek apakah password kurang dari 6 karakter
            if (password.length < 6) {
                Toast.makeText(this, "Password minimal 6 karakter!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // 6. Mengirim data ke Firebase Auth untuk didaftarkan
            auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this) { task ->
                    if (task.isSuccessful) {

                        // --- PERUBAHAN BARU: SIMPAN DATA PROFIL KE FIRESTORE ---
                        val uid = auth.currentUser?.uid ?: ""

                        val userMap = hashMapOf(
                            "username" to name,
                            "email" to email, // Menyimpan email untuk dilihat Admin
                            "role" to "user", // Default sebagai user biasa
                            "isBanned" to false,
                            "bio" to "Welcome to my profile!",
                            "profileImageUrl" to "",
                            "location" to "Pilih Lokasi",
                            "instagram" to ""
                        )

                        db.collection("users").document(uid).set(userMap)
                            .addOnSuccessListener {
                                Toast.makeText(this, "Pendaftaran Berhasil!", Toast.LENGTH_SHORT).show()
                                finish() // Kembali ke login
                            }
                            .addOnFailureListener { e ->
                                Toast.makeText(this, "Gagal membuat profil: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        // --------------------------------------------------------

                    } else {
                        Toast.makeText(this, "Gagal: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                    }
                }
        }
    }
}