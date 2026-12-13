package com.example.myfilmlist

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.transition.ChangeBounds
import android.transition.TransitionManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.google.firebase.firestore.FirebaseFirestore

// Tambahkan model data khusus untuk menyimpan interaksi personal
data class PersonalFilmInteraction(
    val film: Film,
    val rating: Float,
    val isLiked: Boolean
)

class WatchlistFragment : Fragment() {

    private lateinit var viewPager: ViewPager2
    private val db = FirebaseFirestore.getInstance()
    private val currentUserId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""

    // Ubah mutable list agar menyimpan PersonalFilmInteraction, bukan sekadar Film
    private val myFilmList = mutableListOf<PersonalFilmInteraction>()
    private val watchlistList = mutableListOf<PersonalFilmInteraction>()

    private var myFilmAdapter: SimpleFilmAdapter? = null
    private var watchlistAdapter: SimpleFilmAdapter? = null

    private var swipeRefreshMyFilm: SwipeRefreshLayout? = null
    private var swipeRefreshWatchlist: SwipeRefreshLayout? = null
    private var isFirstResume = true

    override fun onResume() {
        super.onResume()
        if (isFirstResume) {
            isFirstResume = false
        } else {
            fetchWatchlistData()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_watchlist, container, false)

        viewPager = view.findViewById(R.id.viewPagerWatchlist)
        val tabContainer = view.findViewById<ConstraintLayout>(R.id.tabContainerWatchlist)
        val tabCapsule = view.findViewById<View>(R.id.tabCapsuleWatchlist)
        val tvMyFilm = view.findViewById<TextView>(R.id.tvMyFilm)
        val tvWatchlistTab = view.findViewById<TextView>(R.id.tvWatchlistTab)

        myFilmAdapter = SimpleFilmAdapter(myFilmList, "Kamu belum menandai film apa pun\nsebagai 'Watched' atau 'Like'.")
        watchlistAdapter = SimpleFilmAdapter(watchlistList, "Watchlist-mu kosong.\nKetuk ikon + di halaman detail film untuk menambahkan.")

        tvMyFilm.setOnClickListener { viewPager.currentItem = 0 }
        tvWatchlistTab.setOnClickListener { viewPager.currentItem = 1 }

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                if (position == 0) {
                    tvMyFilm.setTextColor(Color.WHITE)
                    tvWatchlistTab.setTextColor(Color.parseColor("#6E8AAA"))
                    geserKapsul(tabContainer, tabCapsule, tvMyFilm)
                } else {
                    tvMyFilm.setTextColor(Color.parseColor("#6E8AAA"))
                    tvWatchlistTab.setTextColor(Color.WHITE)
                    geserKapsul(tabContainer, tabCapsule, tvWatchlistTab)
                }
            }
        })

        viewPager.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemViewType(position: Int): Int = position

            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val v = LayoutInflater.from(parent.context).inflate(R.layout.layout_film_grid, parent, false)
                return object : RecyclerView.ViewHolder(v) {}
            }

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                val v = holder.itemView
                val rvFilms = v.findViewById<RecyclerView>(R.id.rvFilms)
                val swipeRefresh = v.findViewById<SwipeRefreshLayout>(R.id.swipeRefreshLayout)

                v.findViewById<View>(R.id.cvSearch)?.visibility = View.GONE
                v.findViewById<View>(R.id.btnOpenFilter)?.visibility = View.GONE

                val gridLayoutManager = GridLayoutManager(requireContext(), 3)
                gridLayoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                    override fun getSpanSize(pos: Int): Int {
                        return if (rvFilms.adapter?.getItemViewType(pos) == 1) 3 else 1
                    }
                }
                rvFilms.layoutManager = gridLayoutManager

                swipeRefresh.setColorSchemeColors(Color.parseColor("#C9B88A"))
                swipeRefresh.setProgressBackgroundColorSchemeColor(Color.parseColor("#1C2B3C"))
                swipeRefresh.setOnRefreshListener { fetchWatchlistData() }

                if (position == 0) {
                    swipeRefreshMyFilm = swipeRefresh
                    rvFilms.adapter = myFilmAdapter
                } else {
                    swipeRefreshWatchlist = swipeRefresh
                    rvFilms.adapter = watchlistAdapter
                }
            }

            override fun getItemCount(): Int = 2
        }

        fetchWatchlistData()
        return view
    }

    private fun fetchWatchlistData() {
        swipeRefreshMyFilm?.isRefreshing = true
        swipeRefreshWatchlist?.isRefreshing = true

        db.collection("user_interactions").get().addOnSuccessListener { interactions ->
            // Simpan interaksi lengkap, bukan cuma ID-nya
            val myFilmInteractions = mutableMapOf<String, PersonalFilmInteraction>()
            val watchlistIds = mutableSetOf<String>()

            for (doc in interactions) {
                if (doc.id.startsWith("${currentUserId}_")) {
                    val isWatched = doc.getBoolean("isWatched") ?: false
                    val isLiked = doc.getBoolean("isLiked") ?: false
                    val rating = doc.getDouble("rating")?.toFloat() ?: 0f
                    val isInWatchlist = doc.getBoolean("isInWatchlist") ?: false
                    val filmId = doc.getString("filmId") ?: continue

                    // Jika masuk kriteria "My Film", simpan data rating dan like-nya
                    if (isWatched || isLiked || rating > 0f) {
                        // Film object akan diisi nanti saat fetch koleksi films
                        myFilmInteractions[filmId] = PersonalFilmInteraction(Film(filmId, "", "", "", "", "", "", "", ""), rating, isLiked)
                    }
                    if (isInWatchlist) {
                        watchlistIds.add(filmId)
                    }
                }
            }

            db.collection("films").get().addOnSuccessListener { films ->
                myFilmList.clear()
                watchlistList.clear()

                for (doc in films) {
                    val id = doc.id
                    if (myFilmInteractions.containsKey(id) || watchlistIds.contains(id)) {
                        val title = doc.getString("title") ?: "No Title"
                        val posterUrl = doc.getString("posterUrl") ?: ""
                        val backdropUrl = doc.getString("backdropUrl") ?: ""
                        val desc = doc.getString("description") ?: ""
                        val year = doc.getString("year") ?: ""
                        val director = doc.getString("director") ?: ""
                        val genre = doc.getString("genre") ?: ""
                        val actors = doc.getString("actors") ?: ""

                        val filmObj = Film(id, title, posterUrl, backdropUrl, desc, year, director, genre, actors)

                        // Tambahkan ke My Films beserta rating & like-nya
                        if (myFilmInteractions.containsKey(id)) {
                            val prevInteraction = myFilmInteractions[id]
                            if (prevInteraction != null) {
                                myFilmList.add(PersonalFilmInteraction(filmObj, prevInteraction.rating, prevInteraction.isLiked))
                            }
                        }

                        // Tambahkan ke Watchlist (tanpa rating)
                        if (watchlistIds.contains(id)) {
                            watchlistList.add(PersonalFilmInteraction(filmObj, 0f, false))
                        }
                    }
                }

                myFilmAdapter?.notifyDataSetChanged()
                watchlistAdapter?.notifyDataSetChanged()

                swipeRefreshMyFilm?.isRefreshing = false
                swipeRefreshWatchlist?.isRefreshing = false
            }.addOnFailureListener {
                swipeRefreshMyFilm?.isRefreshing = false
                swipeRefreshWatchlist?.isRefreshing = false
            }

        }.addOnFailureListener {
            swipeRefreshMyFilm?.isRefreshing = false
            swipeRefreshWatchlist?.isRefreshing = false
            if (!isAdded) return@addOnFailureListener
            Toast.makeText(requireContext(), "Gagal mengambil data", Toast.LENGTH_SHORT).show()
        }
    }

    private fun geserKapsul(container: ConstraintLayout, capsule: View, targetTarget: TextView) {
        val transition = ChangeBounds()
        transition.duration = 200
        TransitionManager.beginDelayedTransition(container, transition)
        val set = ConstraintSet()
        set.clone(container)
        set.clear(capsule.id, ConstraintSet.START)
        set.clear(capsule.id, ConstraintSet.END)
        set.clear(capsule.id, ConstraintSet.TOP)
        set.clear(capsule.id, ConstraintSet.BOTTOM)
        set.connect(capsule.id, ConstraintSet.START, targetTarget.id, ConstraintSet.START)
        set.connect(capsule.id, ConstraintSet.END, targetTarget.id, ConstraintSet.END)
        set.connect(capsule.id, ConstraintSet.TOP, targetTarget.id, ConstraintSet.TOP)
        set.connect(capsule.id, ConstraintSet.BOTTOM, targetTarget.id, ConstraintSet.BOTTOM)
        set.applyTo(container)
    }

    private fun getStarRatingString(rating: Float): String {
        val wholeStars = rating.toInt()
        val hasHalfStar = (rating - wholeStars) >= 0.5f
        val stars = StringBuilder()
        for (i in 0 until wholeStars) { stars.append("★") }
        if (hasHalfStar) { stars.append("½") }
        return stars.toString()
    }

    inner class SimpleFilmAdapter(private val list: List<PersonalFilmInteraction>, private val emptyMsg: String) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        override fun getItemViewType(position: Int): Int {
            return if (list.isEmpty()) 1 else 0
        }

        inner class FilmViewHolder(v: View) : RecyclerView.ViewHolder(v) {
            val ivPoster: ImageView = v.findViewById(R.id.ivFilmPoster)
            // Tambahkan komponen Rating dan Like
            val tvRating: TextView = v.findViewById(R.id.tvFilmGridRating)
            val ivLike: ImageView = v.findViewById(R.id.ivFilmGridLike)
        }

        inner class EmptyViewHolder(v: View) : RecyclerView.ViewHolder(v)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            if (viewType == 1) {
                val heightPx = (300 * parent.context.resources.displayMetrics.density).toInt()
                val tv = TextView(parent.context).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
                    gravity = android.view.Gravity.CENTER
                    text = emptyMsg
                    setTextColor(Color.parseColor("#8AA3C0"))
                    textSize = 14f
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                }
                return EmptyViewHolder(tv)
            }
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_film, parent, false)
            return FilmViewHolder(v)
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            if (getItemViewType(position) == 1) return

            val filmHolder = holder as FilmViewHolder
            val interaction = list[position]
            val film = interaction.film

            Glide.with(filmHolder.itemView.context).load(film.posterUrl).placeholder(android.R.drawable.ic_menu_gallery).into(filmHolder.ivPoster)

            // Reset visibilitas tiap di-scroll
            filmHolder.tvRating.visibility = View.GONE
            filmHolder.ivLike.visibility = View.GONE

            // Menampilkan Rating
            if (interaction.rating > 0f) {
                filmHolder.tvRating.visibility = View.VISIBLE
                filmHolder.tvRating.text = getStarRatingString(interaction.rating)
            }

            // Menampilkan Like
            if (interaction.isLiked) {
                filmHolder.ivLike.visibility = View.VISIBLE
            }

            filmHolder.itemView.setOnClickListener {
                val context = filmHolder.itemView.context
                val intent = Intent(context, FilmDetailActivity::class.java).apply {
                    putExtra("FILM_ID", film.id)
                    putExtra("TITLE", film.title)
                    putExtra("POSTER_URL", film.posterUrl)
                    putExtra("BACKDROP_URL", film.backdropUrl)
                    putExtra("DESC", film.description)
                    putExtra("YEAR", film.year)
                    putExtra("DIRECTOR", film.director)
                    putExtra("GENRE", film.genre)
                    putExtra("ACTORS", film.actors)
                }
                context.startActivity(intent)
            }
        }

        override fun getItemCount(): Int = if (list.isEmpty()) 1 else list.size
    }
}