package com.example.myfilmlist

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.firebase.firestore.FirebaseFirestore
import android.widget.LinearLayout

// 1. Perbarui Data Class untuk menampung Rating dan Like
data class WatchedFilmWithDetails(
    val id: String,
    val title: String,
    val posterUrl: String,
    val rating: Float,
    val isLiked: Boolean
)

class UserFilmsActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val filmList = mutableListOf<WatchedFilmWithDetails>()
    private lateinit var adapter: FilmGridAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_user_films)

        val userId = intent.getStringExtra("USER_ID") ?: return
        val displayType = intent.getStringExtra("DISPLAY_TYPE") ?: "FILMS"
        val username = intent.getStringExtra("USER_NAME") ?: "User"

        val tvTitle = findViewById<TextView>(R.id.tvTitle)
        val btnBack = findViewById<ImageView>(R.id.btnBack)
        val rvFilms = findViewById<RecyclerView>(R.id.rvUserFilms)

        tvTitle.text = if (displayType == "FILMS") "$username's films" else "$username's watchlist"

        btnBack.setOnClickListener { finish() }

        adapter = FilmGridAdapter(filmList)
        rvFilms.layoutManager = GridLayoutManager(this, 3)
        rvFilms.adapter = adapter

        fetchData(userId, displayType)
    }

    private fun fetchData(userId: String, type: String) {
        val llEmptyState = findViewById<LinearLayout>(R.id.llEmptyState)
        val tvEmptyMessage = findViewById<TextView>(R.id.tvEmptyMessage)

        db.collection("user_interactions").get().addOnSuccessListener { docs ->
            if (isFinishing || isDestroyed) return@addOnSuccessListener
            filmList.clear()
            for (doc in docs) {
                // Tarik data milik Target User
                if (doc.id.startsWith("${userId}_")) {
                    val isWatched = doc.getBoolean("isWatched") ?: false
                    val isInWatchlist = doc.getBoolean("isInWatchlist") ?: false

                    val shouldAdd = if (type == "FILMS") isWatched else isInWatchlist

                    if (shouldAdd) {
                        val filmId = doc.getString("filmId") ?: ""
                        val title = doc.getString("title") ?: "Unknown"
                        val posterUrl = doc.getString("posterUrl") ?: ""

                        // Tarik juga data rating dan like-nya
                        val rating = doc.getDouble("rating")?.toFloat() ?: 0f
                        val isLiked = doc.getBoolean("isLiked") ?: false

                        filmList.add(WatchedFilmWithDetails(filmId, title, posterUrl, rating, isLiked))
                    }
                }
            }
            adapter.notifyDataSetChanged()

            if (filmList.isEmpty()) {
                llEmptyState.visibility = View.VISIBLE
                if (type == "FILMS") {
                    tvEmptyMessage.text = "Belum menandai film apa pun sebagai selesai ditonton."
                } else {
                    tvEmptyMessage.text = "Watchlist kosong."
                }
            } else {
                llEmptyState.visibility = View.GONE
            }
        }
    }

    // Fungsi Pengubah Angka Rating Menjadi Ikon Bintang
    private fun getStarRatingString(rating: Float): String {
        val wholeStars = rating.toInt()
        val hasHalfStar = (rating - wholeStars) >= 0.5f
        val stars = StringBuilder()
        for (i in 0 until wholeStars) { stars.append("★") }
        if (hasHalfStar) { stars.append("½") }
        return stars.toString()
    }

    inner class FilmGridAdapter(private val list: List<WatchedFilmWithDetails>) : RecyclerView.Adapter<FilmGridAdapter.ViewHolder>() {
        inner class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
            val ivPoster: ImageView = v.findViewById(R.id.ivFilmPoster)

            // Tambahkan komponen Rating dan Like baru kita
            val tvRating: TextView = v.findViewById(R.id.tvFilmGridRating)
            val ivLike: ImageView = v.findViewById(R.id.ivFilmGridLike)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_film, parent, false)
            return ViewHolder(v)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val film = list[position]
            Glide.with(holder.itemView.context).load(film.posterUrl).placeholder(android.R.drawable.ic_menu_gallery).into(holder.ivPoster)

            // Reset visibilitas tiap di-scroll
            holder.tvRating.visibility = View.GONE
            holder.ivLike.visibility = View.GONE

            // Jika user memberikan rating, munculkan teks bintang hijau
            if (film.rating > 0f) {
                holder.tvRating.visibility = View.VISIBLE
                holder.tvRating.text = getStarRatingString(film.rating)
            }

            // Jika user me-like, munculkan ikon hati merah
            if (film.isLiked) {
                holder.ivLike.visibility = View.VISIBLE
            }

            holder.itemView.setOnClickListener {
                openFilmDetail(film.id)
            }
        }

        override fun getItemCount() = list.size

        private fun openFilmDetail(filmId: String) {
            db.collection("films").document(filmId).get().addOnSuccessListener { doc ->
                if (isFinishing || isDestroyed) return@addOnSuccessListener
                if (doc.exists()) {
                    val intent = Intent(this@UserFilmsActivity, FilmDetailActivity::class.java).apply {
                        putExtra("FILM_ID", filmId)
                        putExtra("TITLE", doc.getString("title") ?: "No Title")
                        putExtra("POSTER_URL", doc.getString("posterUrl") ?: "")
                        putExtra("BACKDROP_URL", doc.getString("backdropUrl") ?: "")
                        putExtra("DESC", doc.getString("description") ?: "Belum ada sinopsis.")
                        putExtra("YEAR", doc.getString("year") ?: "-")
                        putExtra("DIRECTOR", doc.getString("director") ?: "-")
                        putExtra("GENRE", doc.getString("genre") ?: "-")
                        putExtra("ACTORS", doc.getString("actors") ?: "-")
                    }
                    startActivity(intent)
                } else {
                    Toast.makeText(this@UserFilmsActivity, "Data film tidak ditemukan", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}