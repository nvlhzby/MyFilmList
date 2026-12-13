package com.example.myfilmlist

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth

class AdminMainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_main)

        val bottomNav = findViewById<BottomNavigationView>(R.id.adminBottomNav)
        val btnLogout = findViewById<ImageView>(R.id.btnAdminLogout)

        // Tampilkan fragment film KHUSUS ADMIN saat pertama kali dibuka
        if (savedInstanceState == null) {
            bottomNav.selectedItemId = R.id.nav_admin_films
            loadFragment(AdminFilmsFragment())
        }

        bottomNav.setOnItemSelectedListener { item ->
            var selectedFragment: Fragment? = null

            when (item.itemId) {
                R.id.nav_admin_users -> {
                    // PERUBAHAN DI SINI:
                    // Menghapus Toast dan langsung menghubungkannya dengan Fragment Manajemen User
                    selectedFragment = AdminUserManagementFragment()
                }
                R.id.nav_admin_films -> {
                    // Menggunakan fragment khusus Admin (tanpa header ganda)
                    selectedFragment = AdminFilmsFragment()
                }
                R.id.nav_admin_add -> {
                    // Menggunakan fragment form tambah film
                    selectedFragment = AdminAddFilmFragment()
                }
            }

            if (selectedFragment != null) {
                loadFragment(selectedFragment)
            }
            true
        }

        // Logika Tombol Logout Admin
        btnLogout.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Log Out Admin")
                .setMessage("Apakah Anda yakin ingin keluar dari mode Admin?")
                .setPositiveButton("Log Out") { _, _ ->
                    FirebaseAuth.getInstance().signOut()
                    val sharedPref = getSharedPreferences("UserSession", MODE_PRIVATE)
                    with(sharedPref.edit()) {
                        putBoolean("isLoggedIn", false)
                        putBoolean("isAdmin", false)
                        apply()
                    }
                    val intent = Intent(this, LoginActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                }
                .setNegativeButton("Batal", null)
                .show()
        }
    }

    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.adminFragmentContainer, fragment)
            .commit()
    }
}