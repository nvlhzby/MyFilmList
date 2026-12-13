package com.example.myfilmlist

import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class FilmDetailActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid ?: ""

    private val colorLikeRed = "#FF5252"

    private lateinit var tvMyRatingText: TextView
    private lateinit var ivDetailLikeHeart: ImageView
    private var filmId: String = ""

    private var isWatched = false
    private var isLiked = false
    private var isInWatchlist = false
    private var myRating = 0f
    private var isInDiary = false
    private var diaryDate = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_film_detail)

        val ivBackdrop = findViewById<ImageView>(R.id.ivBackdrop)
        val ivDetailPoster = findViewById<ImageView>(R.id.ivDetailPoster)
        val btnBack = findViewById<TextView>(R.id.btnBack)
        val btnMoreOptions = findViewById<ImageView>(R.id.btnMoreOptions)

        val tvTitle = findViewById<TextView>(R.id.tvDetailTitle)
        val tvYearDirector = findViewById<TextView>(R.id.tvDetailYearDirector)
        val tvDesc = findViewById<TextView>(R.id.tvDetailDesc)
        val tvActors = findViewById<TextView>(R.id.tvDetailActors)
        val tvGenre = findViewById<TextView>(R.id.tvDetailGenre)

        tvMyRatingText = findViewById<TextView>(R.id.tvMyRatingText)
        ivDetailLikeHeart = findViewById<ImageView>(R.id.ivDetailLikeHeart)

        btnBack.setOnClickListener { finish() }

        filmId = intent.getStringExtra("FILM_ID") ?: ""
        val title = intent.getStringExtra("TITLE") ?: "No Title"
        val year = intent.getStringExtra("YEAR") ?: "-"
        val director = intent.getStringExtra("DIRECTOR") ?: "-"
        val desc = intent.getStringExtra("DESC") ?: "Belum ada sinopsis."
        val actors = intent.getStringExtra("ACTORS") ?: "-"
        val genre = intent.getStringExtra("GENRE") ?: "-"
        val posterUrl = intent.getStringExtra("POSTER_URL") ?: ""
        val backdropUrl = intent.getStringExtra("BACKDROP_URL") ?: ""

        tvTitle.text = title
        tvYearDirector.text = "$year  •  Directed by $director"
        tvDesc.text = desc
        tvActors.text = actors
        tvGenre.text = genre

        if (backdropUrl.isNotEmpty()) Glide.with(this).load(backdropUrl).centerCrop().into(ivBackdrop)
        if (posterUrl.isNotEmpty()) Glide.with(this).load(posterUrl).centerCrop().into(ivDetailPoster)

        loadUserInteractions()
        loadSocialProof()

        // --- Cek Admin Saat Membuka Halaman Utama ---
        val sharedPref = getSharedPreferences("UserSession", MODE_PRIVATE)
        val isAdmin = sharedPref.getBoolean("isAdmin", false)

        if (isAdmin) {
            // Jika Admin, sembunyikan rating hijau & icon love di halaman depan secara permanen
            tvMyRatingText.visibility = View.GONE
            ivDetailLikeHeart.visibility = View.GONE
        }
        // ---------------------------------------------

        btnMoreOptions.setOnClickListener {
            showBottomSheet(title, year, posterUrl)
        }
    }

    private fun loadUserInteractions() {
        if (filmId.isEmpty()) return

        // Skip mengambil data interaksi personal jika yang membuka adalah Admin
        val sharedPref = getSharedPreferences("UserSession", MODE_PRIVATE)
        if (sharedPref.getBoolean("isAdmin", false)) return

        db.collection("user_interactions").document("${currentUserId}_${filmId}")
            .get().addOnSuccessListener { doc ->
                if (doc.exists()) {
                    isWatched = doc.getBoolean("isWatched") ?: false
                    isLiked = doc.getBoolean("isLiked") ?: false
                    isInWatchlist = doc.getBoolean("isInWatchlist") ?: false
                    myRating = doc.getDouble("rating")?.toFloat() ?: 0f
                    isInDiary = doc.getBoolean("isInDiary") ?: false
                    diaryDate = doc.getString("diaryDate") ?: ""

                    updateMainDetailUI()
                }
            }
    }

    private fun updateMainDetailUI() {
        val sharedPref = getSharedPreferences("UserSession", MODE_PRIVATE)
        if (sharedPref.getBoolean("isAdmin", false)) {
            ivDetailLikeHeart.visibility = View.GONE
            tvMyRatingText.visibility = View.GONE
            return
        }

        if (isLiked) {
            ivDetailLikeHeart.visibility = View.VISIBLE
            ivDetailLikeHeart.setColorFilter(Color.parseColor(colorLikeRed))
        } else {
            ivDetailLikeHeart.visibility = View.GONE
        }

        if (myRating > 0f) {
            tvMyRatingText.visibility = View.VISIBLE
            tvMyRatingText.text = getStarRatingString(myRating)
        } else {
            tvMyRatingText.visibility = View.GONE
        }
    }

    private fun loadSocialProof() {
        if (filmId.isEmpty()) return
        db.collection("user_interactions")
            .whereEqualTo("filmId", filmId)
            .get()
            .addOnSuccessListener { docs ->
                val watchedUserIds = mutableListOf<String>()
                val likedUserIds = mutableListOf<String>()
                val watchlistUserIds = mutableListOf<String>()

                for (doc in docs) {
                    val idParts = doc.id.split("_")
                    if (idParts.size >= 2) {
                        val uId = idParts[0]
                        val isW = doc.getBoolean("isWatched") ?: false
                        val isL = doc.getBoolean("isLiked") ?: false
                        val isWl = doc.getBoolean("isInWatchlist") ?: false
                        val r = doc.getDouble("rating")?.toFloat() ?: 0f

                        if (isW || r > 0f) watchedUserIds.add(uId)
                        if (isL) likedUserIds.add(uId)
                        if (isWl) watchlistUserIds.add(uId)
                    }
                }
                if (watchedUserIds.isNotEmpty()) processSocialRow(watchedUserIds, "Watched") else hideSocialRowUI("Watched")
                if (likedUserIds.isNotEmpty()) processSocialRow(likedUserIds, "Liked") else hideSocialRowUI("Liked")
                if (watchlistUserIds.isNotEmpty()) processSocialRow(watchlistUserIds, "Watchlist") else hideSocialRowUI("Watchlist")
            }
    }

    private fun hideSocialRowUI(type: String) {
        if (isFinishing || isDestroyed) return
        val containerId = when(type) {
            "Watched" -> R.id.llSocialWatched
            "Liked" -> R.id.llSocialLiked
            else -> R.id.llSocialWatchlist
        }
        val cv1Id = when(type) { "Watched" -> R.id.cvWatched1; "Liked" -> R.id.cvLiked1; else -> R.id.cvWatchlist1 }
        val cv2Id = when(type) { "Watched" -> R.id.cvWatched2; "Liked" -> R.id.cvLiked2; else -> R.id.cvWatchlist2 }
        val cv3Id = when(type) { "Watched" -> R.id.cvWatched3; "Liked" -> R.id.cvLiked3; else -> R.id.cvWatchlist3 }
        val cvMoreId = when(type) { "Watched" -> R.id.cvWatchedMore; "Liked" -> R.id.cvLikedMore; else -> R.id.cvWatchlistMore }

        findViewById<LinearLayout>(containerId).visibility = View.GONE
        findViewById<CardView>(cv1Id).visibility = View.GONE
        findViewById<CardView>(cv2Id).visibility = View.GONE
        findViewById<CardView>(cv3Id).visibility = View.GONE
        findViewById<CardView>(cvMoreId).visibility = View.GONE
    }

    private fun processSocialRow(userIds: List<String>, type: String) {
        val maxAvatars = 3
        val idsToFetch = userIds.take(maxAvatars)
        val remainingCount = userIds.size - maxAvatars
        val avatars = mutableListOf<String>()
        var fetchCount = 0

        for (uId in idsToFetch) {
            db.collection("users").document(uId).get().addOnCompleteListener { task ->
                val picUrl = if (task.isSuccessful) task.result?.getString("profileImageUrl") ?: "" else ""
                avatars.add(picUrl)
                fetchCount++
                if (fetchCount == idsToFetch.size) {
                    renderSocialRowUI(type, avatars, remainingCount)
                }
            }
        }
    }

    private fun renderSocialRowUI(type: String, avatars: List<String>, remainingCount: Int) {
        if (isFinishing || isDestroyed) return
        val containerId = when(type) {
            "Watched" -> R.id.llSocialWatched
            "Liked" -> R.id.llSocialLiked
            else -> R.id.llSocialWatchlist
        }
        val cv1Id = when(type) { "Watched" -> R.id.cvWatched1; "Liked" -> R.id.cvLiked1; else -> R.id.cvWatchlist1 }
        val cv2Id = when(type) { "Watched" -> R.id.cvWatched2; "Liked" -> R.id.cvLiked2; else -> R.id.cvWatchlist2 }
        val cv3Id = when(type) { "Watched" -> R.id.cvWatched3; "Liked" -> R.id.cvLiked3; else -> R.id.cvWatchlist3 }
        val cvMoreId = when(type) { "Watched" -> R.id.cvWatchedMore; "Liked" -> R.id.cvLikedMore; else -> R.id.cvWatchlistMore }
        val iv1Id = when(type) { "Watched" -> R.id.ivWatched1; "Liked" -> R.id.ivLiked1; else -> R.id.ivWatchlist1 }
        val iv2Id = when(type) { "Watched" -> R.id.ivWatched2; "Liked" -> R.id.ivLiked2; else -> R.id.ivWatchlist2 }
        val iv3Id = when(type) { "Watched" -> R.id.ivWatched3; "Liked" -> R.id.ivLiked3; else -> R.id.ivWatchlist3 }
        val tvMoreId = when(type) { "Watched" -> R.id.tvWatchedMoreCount; "Liked" -> R.id.tvLikedMoreCount; else -> R.id.tvWatchlistMoreCount }

        val rowContainer = findViewById<LinearLayout>(containerId)
        rowContainer.visibility = View.VISIBLE
        findViewById<CardView>(cv1Id).visibility = View.GONE
        findViewById<CardView>(cv2Id).visibility = View.GONE
        findViewById<CardView>(cv3Id).visibility = View.GONE
        findViewById<CardView>(cvMoreId).visibility = View.GONE

        if (avatars.isNotEmpty()) {
            findViewById<CardView>(cv1Id).visibility = View.VISIBLE
            val iv1 = findViewById<ImageView>(iv1Id)
            if (avatars[0].isNotEmpty()) Glide.with(this).load(avatars[0]).centerCrop().into(iv1)
            else iv1.setImageResource(android.R.drawable.ic_menu_camera)
        }
        if (avatars.size > 1) {
            findViewById<CardView>(cv2Id).visibility = View.VISIBLE
            val iv2 = findViewById<ImageView>(iv2Id)
            if (avatars[1].isNotEmpty()) Glide.with(this).load(avatars[1]).centerCrop().into(iv2)
            else iv2.setImageResource(android.R.drawable.ic_menu_camera)
        }
        if (avatars.size > 2) {
            findViewById<CardView>(cv3Id).visibility = View.VISIBLE
            val iv3 = findViewById<ImageView>(iv3Id)
            if (avatars[2].isNotEmpty()) Glide.with(this).load(avatars[2]).centerCrop().into(iv3)
            else iv3.setImageResource(android.R.drawable.ic_menu_camera)
        }
        if (remainingCount > 0) {
            findViewById<CardView>(cvMoreId).visibility = View.VISIBLE
            val countText = if (remainingCount > 99) "+99" else "+$remainingCount"
            findViewById<TextView>(tvMoreId).text = countText
        }

        rowContainer.setOnClickListener {
            showSocialUsersBottomSheet(type)
        }
    }

    private fun showSocialUsersBottomSheet(type: String) {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.layout_social_users_bottom_sheet, null)
        dialog.setContentView(view)

        val tvTitle = view.findViewById<TextView>(R.id.tvBottomSheetSocialTitle)
        val rvUsers = view.findViewById<RecyclerView>(R.id.rvSocialUsers)
        rvUsers.layoutManager = LinearLayoutManager(this)

        tvTitle.text = when(type) {
            "Watched" -> "PASSED WATCHED BY:"
            "Liked" -> "LIKED BY:"
            else -> "ON WATCHLIST OF:"
        }

        db.collection("user_interactions").whereEqualTo("filmId", filmId).get().addOnSuccessListener { docs ->
            val targetUserIds = mutableListOf<String>()
            for (doc in docs) {
                val parts = doc.id.split("_")
                if (parts.size >= 2) {
                    val uId = parts[0]
                    val isW = doc.getBoolean("isWatched") ?: false
                    val isL = doc.getBoolean("isLiked") ?: false
                    val isWl = doc.getBoolean("isInWatchlist") ?: false
                    val r = doc.getDouble("rating")?.toFloat() ?: 0f

                    if (type == "Watched" && (isW || r > 0f)) targetUserIds.add(uId)
                    if (type == "Liked" && isL) targetUserIds.add(uId)
                    if (type == "Watchlist" && isWl) targetUserIds.add(uId)
                }
            }

            val adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                inner class UserViewHolder(itemV: View) : RecyclerView.ViewHolder(itemV) {
                    val ivAv: ImageView = itemV.findViewById(R.id.ivUserSocialAvatar)
                    val tvName: TextView = itemV.findViewById(R.id.tvUserSocialUsername)
                }
                override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                    val v = LayoutInflater.from(parent.context).inflate(R.layout.item_user_social, parent, false)
                    return UserViewHolder(v)
                }
                override fun onBindViewHolder(holder: RecyclerView.ViewHolder, pos: Int) {
                    val h = holder as UserViewHolder
                    val uId = targetUserIds[pos]

                    db.collection("users").document(uId).get().addOnSuccessListener { userDoc ->
                        if (isFinishing || isDestroyed) return@addOnSuccessListener
                        val uName = userDoc.getString("username") ?: "User"
                        val avatar = userDoc.getString("profileImageUrl") ?: ""

                        h.tvName.text = uName
                        if (avatar.isNotEmpty()) {
                            h.ivAv.imageTintList = null
                            Glide.with(this@FilmDetailActivity).load(avatar).centerCrop().into(h.ivAv)
                        } else {
                            h.ivAv.setImageResource(android.R.drawable.ic_menu_camera)
                            h.ivAv.imageTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#4A6580"))
                        }
                        h.itemView.setOnClickListener {
                            dialog.dismiss()
                            val intent = Intent(this@FilmDetailActivity, OtherUserProfileActivity::class.java).apply {
                                putExtra("USER_ID", uId)
                                putExtra("USER_NAME", uName)
                            }
                            startActivity(intent)
                        }
                    }
                }
                override fun getItemCount() = targetUserIds.size
            }
            rvUsers.adapter = adapter
        }
        dialog.show()
    }

    private fun getStarRatingString(rating: Float): String {
        val wholeStars = rating.toInt()
        val hasHalfStar = (rating - wholeStars) >= 0.5f
        val stars = StringBuilder()
        for (i in 0 until wholeStars) { stars.append("★") }
        if (hasHalfStar) { stars.append("½") }
        return stars.toString()
    }

    private fun showBottomSheet(title: String, year: String, posterUrl: String) {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.layout_bottom_sheet, null)
        dialog.setContentView(view)

        val bsTitle = view.findViewById<TextView>(R.id.bsTitle)
        val bsYear = view.findViewById<TextView>(R.id.bsYear)

        bsTitle.text = title
        bsYear.text = year

        val ivBsWatch = view.findViewById<ImageView>(R.id.ivBsWatch)
        val tvBsWatch = view.findViewById<TextView>(R.id.tvBsWatch)
        val ivBsLike = view.findViewById<ImageView>(R.id.ivBsLike)
        val ivBsWatchlist = view.findViewById<ImageView>(R.id.ivBsWatchlist)
        val tvBsWatchlist = view.findViewById<TextView>(R.id.tvBsWatchlist)
        val bsRatingBar = view.findViewById<RatingBar>(R.id.bsRatingBar)

        val btnBsDelete = view.findViewById<LinearLayout>(R.id.btnBsDelete)
        val btnMenuEditFilm = view.findViewById<LinearLayout>(R.id.btnMenuEditFilm)

        // Panggil grup layout dari XML
        val llUserMenu = view.findViewById<LinearLayout>(R.id.llUserMenu)
        val llAdminMenu = view.findViewById<LinearLayout>(R.id.llAdminMenu)

        // --- CEK STATUS USER / ADMIN ---
        val sharedPref = getSharedPreferences("UserSession", MODE_PRIVATE)
        val isAdmin = sharedPref.getBoolean("isAdmin", false)

        if (isAdmin) {
            // Jika ADMIN: Sembunyikan fitur Watch, Like, Rating, Diary
            llUserMenu?.visibility = View.GONE
        } else {
            // Jika USER BIASA: Sembunyikan fitur Edit dan Delete
            llAdminMenu?.visibility = View.GONE
        }
        // --------------------------------

        fun updateBottomSheetUI() {
            if (isAdmin) return // Admin tidak butuh update warna tombol interaksi

            ivBsWatch.setColorFilter(if (isWatched) Color.parseColor("#00E676") else Color.parseColor("#8AA3C0"))
            tvBsWatch.text = if (isWatched) "Watched" else "Watch"
            tvBsWatch.setTextColor(if (isWatched) Color.parseColor("#00E676") else Color.parseColor("#8AA3C0"))

            ivBsLike.setImageResource(R.drawable.ic_love)
            ivBsLike.setColorFilter(if (isLiked) Color.parseColor(colorLikeRed) else Color.parseColor("#8AA3C0"))

            if (isWatched) {
                view.findViewById<View>(R.id.btnBsWatchlist).isEnabled = false
                ivBsWatchlist.alpha = 0.3f
                tvBsWatchlist.alpha = 0.3f
            } else {
                view.findViewById<View>(R.id.btnBsWatchlist).isEnabled = true
                ivBsWatchlist.alpha = 1.0f
                tvBsWatchlist.alpha = 1.0f
                ivBsWatchlist.setColorFilter(if (isInWatchlist) Color.parseColor("#448AFF") else Color.parseColor("#8AA3C0"))
            }
            bsRatingBar.rating = myRating
        }

        updateBottomSheetUI()

        view.findViewById<View>(R.id.btnBsWatch).setOnClickListener {
            isWatched = !isWatched
            if (isWatched) isInWatchlist = false
            updateBottomSheetUI()
            updateMainDetailUI()
            saveInteractions(title, posterUrl)
        }

        view.findViewById<View>(R.id.btnBsLike).setOnClickListener {
            isLiked = !isLiked
            updateBottomSheetUI()
            updateMainDetailUI()
            saveInteractions(title, posterUrl)
        }

        view.findViewById<View>(R.id.btnBsWatchlist).setOnClickListener {
            if (!isWatched) {
                isInWatchlist = !isInWatchlist
                updateBottomSheetUI()
                updateMainDetailUI()
                saveInteractions(title, posterUrl)
            }
        }

        bsRatingBar.setOnRatingBarChangeListener { _, rating, fromUser ->
            if (fromUser) {
                myRating = rating
                isWatched = true
                isInWatchlist = false
                updateBottomSheetUI()
                updateMainDetailUI()
                saveInteractions(title, posterUrl)
            }
        }

        view.findViewById<View>(R.id.btnBsLogDiary).setOnClickListener {
            val calendar = Calendar.getInstance()
            val currentYear = calendar.get(Calendar.YEAR)
            val currentMonth = calendar.get(Calendar.MONTH)
            val currentDay = calendar.get(Calendar.DAY_OF_MONTH)

            val datePickerDialog = DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
                diaryDate = "$selectedDay/${selectedMonth + 1}/$selectedYear"
                isInDiary = true

                saveInteractions(title, posterUrl)
                Toast.makeText(this, "Logged to Diary pada $diaryDate", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }, currentYear, currentMonth, currentDay)

            datePickerDialog.datePicker.maxDate = System.currentTimeMillis()
            datePickerDialog.show()
        }

        btnMenuEditFilm?.setOnClickListener {
            dialog.dismiss()
            showEditFilmDialog()
        }

        btnBsDelete?.setOnClickListener {
            android.app.AlertDialog.Builder(this)
                .setTitle("Hapus Film")
                .setMessage("Apakah kamu yakin ingin menghapus '$title'? Tindakan ini tidak bisa dibatalkan.")
                .setPositiveButton("Ya, Hapus") { _, _ ->
                    db.collection("films").document(filmId).delete().addOnSuccessListener {
                        db.collection("user_interactions")
                            .whereEqualTo("filmId", filmId)
                            .get()
                            .addOnSuccessListener { interactionDocs ->
                                val batches = interactionDocs.documents.chunked(450)
                                if (batches.isEmpty()) {
                                    Toast.makeText(this, "Film berhasil dihapus", Toast.LENGTH_SHORT).show()
                                    dialog.dismiss()
                                    finish()
                                    return@addOnSuccessListener
                                }
                                var completed = 0
                                for (chunk in batches) {
                                    val batch = db.batch()
                                    for (doc in chunk) {
                                        batch.delete(doc.reference)
                                    }
                                    batch.commit().addOnCompleteListener {
                                        completed++
                                        if (completed == batches.size) {
                                            Toast.makeText(this, "Film berhasil dihapus", Toast.LENGTH_SHORT).show()
                                            dialog.dismiss()
                                            finish()
                                        }
                                    }
                                }
                            }
                            .addOnFailureListener {
                                Toast.makeText(this, "Film dihapus, namun gagal membersihkan interaksi user", Toast.LENGTH_SHORT).show()
                                dialog.dismiss()
                                finish()
                            }
                    }.addOnFailureListener {
                        Toast.makeText(this, "Gagal menghapus film", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Batal", null)
                .show()
        }

        dialog.show()
    }

    private fun saveInteractions(filmTitle: String, posterUrl: String) {
        val interaction = hashMapOf(
            "isWatched" to isWatched,
            "isLiked" to isLiked,
            "isInWatchlist" to isInWatchlist,
            "rating" to myRating,
            "isInDiary" to isInDiary,
            "diaryDate" to diaryDate,
            "filmId" to filmId,
            "title" to filmTitle,
            "posterUrl" to posterUrl
        )

        db.collection("user_interactions").document("${currentUserId}_${filmId}")
            .set(interaction)
            .addOnSuccessListener {
                loadSocialProof()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Gagal menyimpan interaksi", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showEditFilmDialog() {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.layout_edit_film_dialog, null)
        dialog.setContentView(view)

        val etTitle = view.findViewById<EditText>(R.id.etEditFilmTitle)
        val etYear = view.findViewById<EditText>(R.id.etEditFilmYear)
        val etDirector = view.findViewById<EditText>(R.id.etEditFilmDirector)
        val cgGenre = view.findViewById<com.google.android.material.chip.ChipGroup>(R.id.cgEditFilmGenre)
        val etActors = view.findViewById<EditText>(R.id.etEditFilmActors)
        val etDesc = view.findViewById<EditText>(R.id.etEditFilmDesc)

        val etPosterUrl = view.findViewById<EditText>(R.id.etEditPosterUrl)
        val etBackdropUrl = view.findViewById<EditText>(R.id.etEditBackdropUrl)

        val btnSave = view.findViewById<Button>(R.id.btnSaveEditFilm)

        etTitle.setText(intent.getStringExtra("TITLE"))
        etYear.setText(intent.getStringExtra("YEAR"))
        etDirector.setText(intent.getStringExtra("DIRECTOR"))
        etActors.setText(intent.getStringExtra("ACTORS"))
        etDesc.setText(intent.getStringExtra("DESC"))
        etPosterUrl.setText(intent.getStringExtra("POSTER_URL"))
        etBackdropUrl.setText(intent.getStringExtra("BACKDROP_URL"))

        val currentGenres = intent.getStringExtra("GENRE") ?: ""
        val genreList = currentGenres.split(",").map { it.trim() }

        for (i in 0 until cgGenre.childCount) {
            val chip = cgGenre.getChildAt(i) as? com.google.android.material.chip.Chip
            if (chip != null && genreList.contains(chip.text.toString())) {
                chip.isChecked = true
            }
        }

        btnSave.setOnClickListener {
            if (filmId.isEmpty()) return@setOnClickListener

            val selectedGenres = mutableListOf<String>()
            for (i in 0 until cgGenre.childCount) {
                val chip = cgGenre.getChildAt(i) as? com.google.android.material.chip.Chip
                if (chip?.isChecked == true) {
                    selectedGenres.add(chip.text.toString())
                }
            }

            val updatedTitle = etTitle.text.toString().trim()
            val updatedYear = etYear.text.toString().trim()
            val updatedDirector = etDirector.text.toString().trim()
            val updatedGenre = selectedGenres.joinToString(", ")
            val updatedActors = etActors.text.toString().trim()
            val updatedDesc = etDesc.text.toString().trim()
            val finalPoster = etPosterUrl.text.toString().trim()
            val finalBackdrop = etBackdropUrl.text.toString().trim()

            val updatedData = mapOf(
                "title" to updatedTitle,
                "year" to updatedYear,
                "director" to updatedDirector,
                "genre" to updatedGenre,
                "actors" to updatedActors,
                "description" to updatedDesc,
                "posterUrl" to finalPoster,
                "backdropUrl" to finalBackdrop
            )

            db.collection("films").document(filmId)
                .update(updatedData)
                .addOnSuccessListener {
                    Toast.makeText(this, "Film berhasil diperbarui!", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()

                    intent.putExtra("TITLE", updatedTitle)
                    intent.putExtra("YEAR", updatedYear)
                    intent.putExtra("DIRECTOR", updatedDirector)
                    intent.putExtra("GENRE", updatedGenre)
                    intent.putExtra("ACTORS", updatedActors)
                    intent.putExtra("DESC", updatedDesc)
                    intent.putExtra("POSTER_URL", finalPoster)
                    intent.putExtra("BACKDROP_URL", finalBackdrop)

                    finish()
                    startActivity(intent)
                    overridePendingTransition(0, 0)
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Gagal memperbarui film", Toast.LENGTH_SHORT).show()
                }
        }
        dialog.show()
    }
}