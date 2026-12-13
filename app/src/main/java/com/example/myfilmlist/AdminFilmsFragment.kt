package com.example.myfilmlist

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.transition.TransitionManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AdminFilmsFragment : Fragment() {

    private val db = FirebaseFirestore.getInstance()
    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid ?: ""

    private val allFilmsList = mutableListOf<Film>()
    private val filteredFilmsList = mutableListOf<Film>()
    private var filmsAdapter: FilmsAdapter? = null

    private var currentSearchQuery = ""
    private var selectedFilterYear = ""
    private var selectedFilterGenre = ""
    private var isFadeWatchedActive = false
    private val watchedFilmIds = mutableSetOf<String>()
    private var isFirstResume = true

    override fun onResume() {
        super.onResume()
        if (isFirstResume) {
            isFirstResume = false
        } else {
            fetchAllFilms(null)
            fetchWatchedStatus()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        // Kita langsung memanggil layout grid-nya, BUKAN fragment_films yang ada logonya!
        val view = inflater.inflate(R.layout.layout_film_grid, container, false)

        filmsAdapter = FilmsAdapter(filteredFilmsList)

        val rvFilms = view.findViewById<RecyclerView>(R.id.rvFilms)
        val swipeRefresh = view.findViewById<SwipeRefreshLayout>(R.id.swipeRefreshLayout)

        swipeRefresh?.setColorSchemeColors(Color.parseColor("#C9B88A"))
        swipeRefresh?.setProgressBackgroundColorSchemeColor(Color.parseColor("#1C2B3C"))

        val etSearch = view.findViewById<EditText>(R.id.etSearchQuery)
        val btnSearchIcon = view.findViewById<ImageView>(R.id.btnSearchIcon)
        val btnOpenFilter = view.findViewById<ImageView>(R.id.btnOpenFilter)

        view.findViewById<View>(R.id.tvFilmsEmptyState)?.visibility = View.GONE

        btnSearchIcon?.setOnClickListener {
            TransitionManager.beginDelayedTransition(view as ViewGroup)
            if (etSearch.visibility == View.GONE) {
                etSearch.visibility = View.VISIBLE
                etSearch.requestFocus()
            } else {
                etSearch.visibility = View.GONE
                etSearch.text.clear()
            }
        }

        val gridLayoutManager = GridLayoutManager(requireContext(), 3)
        gridLayoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(pos: Int): Int {
                return if (rvFilms.adapter?.getItemViewType(pos) == 1) 3 else 1
            }
        }
        rvFilms.layoutManager = gridLayoutManager
        rvFilms.adapter = filmsAdapter

        swipeRefresh?.setOnRefreshListener {
            fetchAllFilms(swipeRefresh)
            fetchWatchedStatus()
        }

        etSearch?.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentSearchQuery = s.toString().trim()
                filterFilms()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnOpenFilter?.setOnClickListener {
            showFilterBottomSheet()
        }

        fetchAllFilms(null)
        fetchWatchedStatus()

        return view
    }

    private fun fetchAllFilms(swipeRefresh: SwipeRefreshLayout?) {
        swipeRefresh?.isRefreshing = true
        db.collection("films").get().addOnSuccessListener { docs ->
            allFilmsList.clear()
            for (doc in docs) {
                val film = Film(
                    id = doc.id,
                    title = doc.getString("title") ?: "",
                    posterUrl = doc.getString("posterUrl") ?: "",
                    backdropUrl = doc.getString("backdropUrl") ?: "",
                    description = doc.getString("description") ?: "",
                    year = doc.getString("year") ?: "",
                    director = doc.getString("director") ?: "",
                    genre = doc.getString("genre") ?: "",
                    actors = doc.getString("actors") ?: ""
                )
                allFilmsList.add(film)
            }
            filterFilms()
            swipeRefresh?.isRefreshing = false
        }.addOnFailureListener {
            swipeRefresh?.isRefreshing = false
            if (!isAdded) return@addOnFailureListener
            Toast.makeText(requireContext(), "Gagal memuat film", Toast.LENGTH_SHORT).show()
        }
    }

    private fun fetchWatchedStatus() {
        db.collection("user_interactions").get().addOnSuccessListener { docs ->
            watchedFilmIds.clear()
            for (doc in docs) {
                if (doc.id.startsWith("${currentUserId}_")) {
                    val isWatched = doc.getBoolean("isWatched") ?: false
                    if (isWatched) {
                        val filmId = doc.getString("filmId") ?: ""
                        if (filmId.isNotEmpty()) watchedFilmIds.add(filmId)
                    }
                }
            }
            filterFilms()
        }
    }

    private fun filterFilms() {
        var resultList = allFilmsList.toList()
        if (currentSearchQuery.isNotEmpty()) resultList = resultList.filter { it.title.contains(currentSearchQuery, ignoreCase = true) }
        if (selectedFilterYear.isNotEmpty()) resultList = resultList.filter { it.year == selectedFilterYear }
        if (selectedFilterGenre.isNotEmpty()) resultList = resultList.filter { it.genre.contains(selectedFilterGenre, ignoreCase = true) }
        if (isFadeWatchedActive) resultList = resultList.filter { !watchedFilmIds.contains(it.id) }

        filteredFilmsList.clear()
        filteredFilmsList.addAll(resultList)
        filmsAdapter?.notifyDataSetChanged()
    }

    private fun showFilterBottomSheet() {
        val dialog = BottomSheetDialog(requireContext())
        val view = layoutInflater.inflate(R.layout.layout_filter_bottom_sheet, null)
        dialog.setContentView(view)

        val etYear = view.findViewById<EditText>(R.id.etFilterYear)
        val cgGenre = view.findViewById<ChipGroup>(R.id.cgFilterGenre)
        val switchFade = view.findViewById<Switch>(R.id.switchFadeWatched)
        val btnApply = view.findViewById<Button>(R.id.btnApplyFilter)

        etYear.setText(selectedFilterYear)
        switchFade?.isChecked = isFadeWatchedActive

        if (selectedFilterGenre.isNotEmpty() && cgGenre != null) {
            for (i in 0 until cgGenre.childCount) {
                val chip = cgGenre.getChildAt(i) as? Chip
                if (chip?.text.toString().equals(selectedFilterGenre, ignoreCase = true)) {
                    chip?.isChecked = true
                    break
                }
            }
        }

        btnApply?.setOnClickListener {
            selectedFilterYear = etYear?.text.toString().trim()
            selectedFilterGenre = ""
            if (cgGenre != null) {
                for (i in 0 until cgGenre.childCount) {
                    val chip = cgGenre.getChildAt(i) as? Chip
                    if (chip?.isChecked == true) {
                        selectedFilterGenre = chip.text.toString()
                        break
                    }
                }
            }
            isFadeWatchedActive = switchFade?.isChecked ?: false
            filterFilms()
            dialog.dismiss()
        }
        dialog.show()
    }

    inner class FilmsAdapter(private val list: List<Film>) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemViewType(position: Int): Int = if (list.isEmpty()) 1 else 0

        inner class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
            val ivPoster: ImageView = v.findViewById(R.id.ivFilmPoster)
        }
        inner class EmptyViewHolder(v: View) : RecyclerView.ViewHolder(v)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            if (viewType == 1) {
                val heightPx = (300 * parent.context.resources.displayMetrics.density).toInt()
                val tv = TextView(parent.context).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
                    gravity = android.view.Gravity.CENTER
                    text = "Film tidak ditemukan.\nCoba cari dengan kata kunci lain."
                    setTextColor(Color.parseColor("#8AA3C0"))
                    textSize = 14f
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                }
                return EmptyViewHolder(tv)
            }
            return ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_film, parent, false))
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            if (getItemViewType(position) == 1) return
            val filmHolder = holder as ViewHolder
            val film = list[position]
            Glide.with(filmHolder.itemView.context).load(film.posterUrl).placeholder(android.R.drawable.ic_menu_gallery).into(filmHolder.ivPoster)

            filmHolder.itemView.setOnClickListener {
                val intent = Intent(requireContext(), FilmDetailActivity::class.java).apply {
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
                startActivity(intent)
            }
        }
        override fun getItemCount() = if (list.isEmpty()) 1 else list.size
    }
}