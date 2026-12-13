package com.example.myfilmlist

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OtherUserProfileActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private var targetUserId = ""
    private var targetUserName = ""

    private val diaryFilmList = mutableListOf<DiaryFilm>()
    private var ratingCounts = IntArray(10) { 0 }
    private lateinit var rvDiary: RecyclerView

    private var totalFilmsCount = 0
    private var totalWatchlistCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_other_user_profile)

        targetUserId = intent.getStringExtra("USER_ID") ?: ""
        targetUserName = intent.getStringExtra("USER_NAME") ?: "User"

        findViewById<TextView>(R.id.btnOtherProfileBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.tvOtherUsername).text = targetUserName

        rvDiary = findViewById(R.id.rvOtherProfileDiary)
        rvDiary.layoutManager = GridLayoutManager(this, 4)

        if (targetUserId.isNotEmpty()) {
            fetchTargetProfile()
            fetchTargetInteractions()
        }

        findViewById<RelativeLayout>(R.id.btnOtherMenuFilms).setOnClickListener {
            val intent = Intent(this, UserFilmsActivity::class.java).apply {
                putExtra("USER_ID", targetUserId)
                putExtra("DISPLAY_TYPE", "FILMS")
                putExtra("USER_NAME", targetUserName)
            }
            startActivity(intent)
        }

        findViewById<RelativeLayout>(R.id.btnOtherMenuWatchlist).setOnClickListener {
            val intent = Intent(this, UserFilmsActivity::class.java).apply {
                putExtra("USER_ID", targetUserId)
                putExtra("DISPLAY_TYPE", "WATCHLIST")
                putExtra("USER_NAME", targetUserName)
            }
            startActivity(intent)
        }

        val btnAdminMoreOptions = findViewById<ImageView>(R.id.btnAdminMoreOptions)
        val sharedPref = getSharedPreferences("UserSession", MODE_PRIVATE)
        val isAdmin = sharedPref.getBoolean("isAdmin", false)

        if (isAdmin) {
            btnAdminMoreOptions.visibility = View.VISIBLE
            btnAdminMoreOptions.setOnClickListener { showAdminOptionsBottomSheet() }
        }

        // --- AKTIFKAN SENSOR SENTUH GRAFIK RATING ---
        setupScrubbingLogic()
    }

    // --- ALGORITMA SCRUBBING (GESER JARI) ---
    @SuppressLint("ClickableViewAccessibility")
    private fun setupScrubbingLogic() {
        val chartContainer = findViewById<LinearLayout>(R.id.llOtherRatingsChart)
        val tooltip = findViewById<TextView>(R.id.tvOtherRatingTooltip)

        chartContainer.setOnTouchListener { view, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    // Mencegah halaman ScrollView ikut bergerak naik turun saat kita menggeser grafik
                    view.parent.requestDisallowInterceptTouchEvent(true)
                    updateTooltip(view, event.x, tooltip)
                    true
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    updateTooltip(view, event.x, tooltip)
                    true
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    // Kembalikan izin scroll ke ScrollView, lalu sembunyikan tooltip
                    view.parent.requestDisallowInterceptTouchEvent(false)
                    tooltip.visibility = View.GONE
                    true
                }
                else -> false
            }
        }
    }

    private fun updateTooltip(view: View, x: Float, tooltip: TextView) {
        val width = view.width
        val sectionWidth = width / 10f // Dibagi 10 rating (0.5 hingga 5.0)
        var index = (x / sectionWidth).toInt()

        // Pastikan jari tidak kelewatan batas layar
        if (index < 0) index = 0
        if (index > 9) index = 9

        val count = ratingCounts[index]
        val ratingValue = (index + 1) * 0.5f

        // Format angka (contoh: 4.0 bukan 4)
        val stars = if (ratingValue % 1 == 0f) "${ratingValue.toInt()}.0" else ratingValue.toString()

        tooltip.text = "$count film\n($stars ★)"
        tooltip.visibility = View.VISIBLE

        // Logika agar teks mengikuti jari X (Kiri-Kanan)
        var tooltipX = x - (tooltip.width / 2)
        if (tooltipX < 0f) tooltipX = 0f
        if (tooltipX + tooltip.width > width) tooltipX = (width - tooltip.width).toFloat()

        tooltip.x = tooltipX
    }
    // ------------------------------------------

    private fun showAdminOptionsBottomSheet() {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.layout_admin_user_options, null)
        dialog.setContentView(view)

        view.findViewById<View>(R.id.btnAdminEditUser).setOnClickListener {
            dialog.dismiss()
            showEditPasswordDialog()
        }

        view.findViewById<View>(R.id.btnAdminDeleteUser).setOnClickListener {
            dialog.dismiss()
            AlertDialog.Builder(this)
                .setTitle("Peringatan Keras!")
                .setMessage("Apakah Anda yakin ingin menghapus akun ini? Seluruh data Watchlist dan Diary miliknya akan lenyap permanen.")
                .setPositiveButton("Hapus") { _, _ -> deleteUserPermanently() }
                .setNegativeButton("Batal", null)
                .show()
        }
        dialog.show()
    }

    private fun showEditPasswordDialog() {
        db.collection("users").document(targetUserId).get().addOnSuccessListener { doc ->
            val currentEmail = doc.getString("email")?.trim() ?: ""

            if (currentEmail.isEmpty()) {
                Toast.makeText(this, "Email pengguna tidak ditemukan.", Toast.LENGTH_SHORT).show()
                return@addOnSuccessListener
            }

            AlertDialog.Builder(this)
                .setTitle("Reset Password Akun")
                .setMessage(
                    "Kirim email reset password Firebase Auth ke:\n$currentEmail\n\n" +
                        "Pengguna akan menerima tautan untuk mengatur password baru dengan aman."
                )
                .setPositiveButton("Kirim Link Reset") { _, _ ->
                    FirebaseAuth.getInstance().sendPasswordResetEmail(currentEmail)
                        .addOnSuccessListener {
                            Toast.makeText(
                                this,
                                "Link reset password berhasil dikirim ke $currentEmail",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        .addOnFailureListener { e ->
                            Toast.makeText(
                                this,
                                "Gagal mengirim link reset: ${e.message}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                }
                .setNegativeButton("Batal", null)
                .show()
        }.addOnFailureListener {
            Toast.makeText(this, "Gagal memuat data email pengguna.", Toast.LENGTH_SHORT).show()
        }
    }

    // --- PERBAIKAN: Fungsi hapus diubah menjadi sistem Banned ---
    private fun deleteUserPermanently() {
        if (targetUserId.isEmpty()) return

        // Ubah dari .delete() menjadi .update("isBanned", true)
        db.collection("users").document(targetUserId).update("isBanned", true)
            .addOnSuccessListener {
                db.collection("user_interactions").get().addOnSuccessListener { docs ->
                    for (doc in docs) {
                        if (doc.id.startsWith("${targetUserId}_")) {
                            db.collection("user_interactions").document(doc.id).delete()
                        }
                    }
                    Toast.makeText(this, "Akun $targetUserName berhasil dinonaktifkan permanen!", Toast.LENGTH_LONG).show()
                    finish()
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Gagal menonaktifkan user.", Toast.LENGTH_SHORT).show()
            }
    }
    // ------------------------------------------------------------

    private fun fetchTargetProfile() {
        db.collection("users").document(targetUserId).get().addOnSuccessListener { doc ->
            if (isFinishing || isDestroyed) return@addOnSuccessListener
            if (doc.exists()) {
                val usernameFromDb = doc.getString("username") ?: ""
                val avatarUrl = doc.getString("profileImageUrl") ?: ""
                val location = doc.getString("location") ?: "Pilih Lokasi"
                val insta = doc.getString("instagram") ?: ""
                val bio = doc.getString("bio") ?: ""

                if (usernameFromDb.isNotEmpty()) {
                    targetUserName = usernameFromDb
                    findViewById<TextView>(R.id.tvOtherUsername).text = targetUserName
                }

                findViewById<TextView>(R.id.tvOtherLocation).text = if (location != "Pilih Lokasi") location else "Indonesia"
                findViewById<TextView>(R.id.tvOtherInsta).text = if (insta.isNotEmpty()) insta else "instagram.com"
                findViewById<TextView>(R.id.tvOtherBio).text = bio

                val ivAvatar = findViewById<ImageView>(R.id.ivOtherAvatar)
                if (avatarUrl.isNotEmpty()) {
                    ivAvatar.imageTintList = null
                    Glide.with(this).load(avatarUrl).centerCrop().into(ivAvatar)
                }

                val f1 = doc.getString("fav1Poster") ?: ""; val id1 = doc.getString("fav1Id") ?: ""
                val f2 = doc.getString("fav2Poster") ?: ""; val id2 = doc.getString("fav2Id") ?: ""
                val f3 = doc.getString("fav3Poster") ?: ""; val id3 = doc.getString("fav3Id") ?: ""
                val f4 = doc.getString("fav4Poster") ?: ""; val id4 = doc.getString("fav4Id") ?: ""

                val ivFav1 = findViewById<ImageView>(R.id.ivOtherFav1)
                val ivFav2 = findViewById<ImageView>(R.id.ivOtherFav2)
                val ivFav3 = findViewById<ImageView>(R.id.ivOtherFav3)
                val ivFav4 = findViewById<ImageView>(R.id.ivOtherFav4)

                if (f1.isNotEmpty()) Glide.with(this).load(f1).centerCrop().into(ivFav1)
                if (f2.isNotEmpty()) Glide.with(this).load(f2).centerCrop().into(ivFav2)
                if (f3.isNotEmpty()) Glide.with(this).load(f3).centerCrop().into(ivFav3)
                if (f4.isNotEmpty()) Glide.with(this).load(f4).centerCrop().into(ivFav4)

                ivFav1.setOnClickListener { if (id1.isNotEmpty()) openFilmDetail(id1) }
                ivFav2.setOnClickListener { if (id2.isNotEmpty()) openFilmDetail(id2) }
                ivFav3.setOnClickListener { if (id3.isNotEmpty()) openFilmDetail(id3) }
                ivFav4.setOnClickListener { if (id4.isNotEmpty()) openFilmDetail(id4) }
            }
        }
    }

    private fun fetchTargetInteractions() {
        val sdf = SimpleDateFormat("d/M/yyyy", Locale.ENGLISH)
        db.collection("user_interactions").get().addOnSuccessListener { docs ->
            if (isFinishing || isDestroyed) return@addOnSuccessListener
            diaryFilmList.clear()
            ratingCounts.fill(0)
            totalFilmsCount = 0
            totalWatchlistCount = 0

            for (doc in docs) {
                if (doc.id.startsWith("${targetUserId}_")) {
                    val isWatched = doc.getBoolean("isWatched") ?: false
                    val isInWatchlist = doc.getBoolean("isInWatchlist") ?: false
                    val isInDiary = doc.getBoolean("isInDiary") ?: false
                    val rating = doc.getDouble("rating")?.toFloat() ?: 0f
                    val filmId = doc.getString("filmId") ?: ""
                    val title = doc.getString("title") ?: "Unknown"
                    val posterUrl = doc.getString("posterUrl") ?: ""
                    val isLiked = doc.getBoolean("isLiked") ?: false
                    val dateStr = doc.getString("diaryDate") ?: ""

                    if (isWatched) totalFilmsCount++
                    if (isInWatchlist) totalWatchlistCount++

                    if (isInDiary) {
                        val parsedDate = try { sdf.parse(dateStr) ?: Date(0) } catch (e: Exception) { Date(0) }
                        diaryFilmList.add(DiaryFilm(filmId, title, posterUrl, rating, isLiked, dateStr, parsedDate))
                    }

                    if (rating > 0f) {
                        val index = ((rating / 0.5f) - 1).toInt()
                        if (index in 0..9) ratingCounts[index]++
                    }
                }
            }

            findViewById<TextView>(R.id.tvOtherTotalFilmsCount).text = totalFilmsCount.toString()
            findViewById<TextView>(R.id.tvOtherTotalWatchlistCount).text = totalWatchlistCount.toString()

            diaryFilmList.sortByDescending { it.parsedDate }
            rvDiary.adapter = OtherRecentDiaryAdapter(diaryFilmList.take(4))
            renderRatingsChart()
        }
    }

    private fun renderRatingsChart() {
        val maxCount = ratingCounts.maxOrNull() ?: 0
        val maxBarHeightDp = 60f
        val density = resources.displayMetrics.density
        val bars = listOf(
            findViewById<View>(R.id.barOtherRate1), findViewById<View>(R.id.barOtherRate2),
            findViewById<View>(R.id.barOtherRate3), findViewById<View>(R.id.barOtherRate4),
            findViewById<View>(R.id.barOtherRate5), findViewById<View>(R.id.barOtherRate6),
            findViewById<View>(R.id.barOtherRate7), findViewById<View>(R.id.barOtherRate8),
            findViewById<View>(R.id.barOtherRate9), findViewById<View>(R.id.barOtherRate10)
        )
        for (i in 0..9) {
            val count = ratingCounts[i]
            val heightDp = if (maxCount > 0 && count > 0) (count.toFloat() / maxCount.toFloat()) * maxBarHeightDp else 2f
            val lp = bars[i].layoutParams
            lp.height = (heightDp * density).toInt()
            bars[i].layoutParams = lp
        }
    }

    private fun openFilmDetail(filmId: String) {
        db.collection("films").document(filmId).get().addOnSuccessListener { doc ->
            if (isFinishing || isDestroyed) return@addOnSuccessListener
            if (doc.exists()) {
                val intent = Intent(this, FilmDetailActivity::class.java).apply {
                    putExtra("FILM_ID", filmId)
                    putExtra("TITLE", doc.getString("title") ?: "No Title")
                    putExtra("POSTER_URL", doc.getString("posterUrl") ?: "")
                    putExtra("BACKDROP_URL", doc.getString("backdropUrl") ?: "")
                    putExtra("DESC", doc.getString("description") ?: "")
                    putExtra("YEAR", doc.getString("year") ?: "-")
                    putExtra("DIRECTOR", doc.getString("director") ?: "-")
                    putExtra("GENRE", doc.getString("genre") ?: "-")
                    putExtra("ACTORS", doc.getString("actors") ?: "-")
                }
                startActivity(intent)
            }
        }
    }

    inner class OtherRecentDiaryAdapter(private val list: List<DiaryFilm>) : RecyclerView.Adapter<OtherRecentDiaryAdapter.ViewHolder>() {
        inner class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
            val ivPoster: ImageView = v.findViewById(R.id.ivRecentPoster)
            val tvRating: TextView = v.findViewById(R.id.tvRecentRating)
        }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_recent_diary, parent, false)
            return ViewHolder(v)
        }
        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val diary = list[position]
            Glide.with(holder.itemView.context).load(diary.posterUrl).placeholder(android.R.drawable.ic_menu_gallery).into(holder.ivPoster)

            val wholeStars = diary.rating.toInt()
            val stars = StringBuilder()
            for (i in 0 until wholeStars) stars.append("★")
            if ((diary.rating - wholeStars) >= 0.5f) stars.append("½")
            holder.tvRating.text = stars.toString()

            holder.itemView.setOnClickListener { openFilmDetail(diary.filmId) }
        }
        override fun getItemCount() = list.size
    }
}