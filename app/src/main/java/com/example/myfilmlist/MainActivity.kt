package com.example.myfilmlist

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val bottomNavigation = findViewById<BottomNavigationView>(R.id.bottom_navigation)

        // Dengarkan jika tombol navigasi di bawah diklik
        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_profile -> {
                    loadFragment(ProfileFragment())
                    true
                }
                R.id.nav_films -> {
                    loadFragment(FilmsFragment())
                    true
                }
                R.id.nav_watchlist -> {
                    loadFragment(WatchlistFragment())
                    true
                }
                else -> false
            }
        }

        // TAMBAHKAN KODE INI DI SINI (Di bawah setOnItemSelectedListener)
        // Ini akan otomatis menyorot ikon Films dan memuat halamannya
        if (savedInstanceState == null) {
            bottomNavigation.selectedItemId = R.id.nav_films
        }
    }

    // Fungsi khusus untuk mengganti "foto" di dalam "pigura" (FrameLayout)
    private fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
    }
}