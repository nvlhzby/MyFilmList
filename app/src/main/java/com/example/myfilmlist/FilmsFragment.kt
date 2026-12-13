package com.example.myfilmlist

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.transition.ChangeBounds
import android.transition.TransitionManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class FilmsFragment : Fragment() {

    private lateinit var viewPager: ViewPager2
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
        val view = inflater.inflate(R.layout.fragment_films, container, false)

        viewPager = view.findViewById(R.id.viewPager)
        val tabContainer = view.findViewById<ConstraintLayout>(R.id.tabContainer)
        val tabCapsule = view.findViewById<View>(R.id.tabCapsule)
        val tvFilms = view.findViewById<TextView>(R.id.tvFilms)
        val tvAddByMyself = view.findViewById<TextView>(R.id.tvAddByMyself)

        filmsAdapter = FilmsAdapter(filteredFilmsList)

        tvFilms.setOnClickListener { viewPager.currentItem = 0 }
        tvAddByMyself.setOnClickListener { viewPager.currentItem = 1 }

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                if (position == 0) {
                    tvFilms.setTextColor(Color.WHITE)
                    tvAddByMyself.setTextColor(Color.parseColor("#6E8AAA"))
                    geserKapsul(tabContainer, tabCapsule, tvFilms)
                } else {
                    tvFilms.setTextColor(Color.parseColor("#6E8AAA"))
                    tvAddByMyself.setTextColor(Color.WHITE)
                    geserKapsul(tabContainer, tabCapsule, tvAddByMyself)
                }
            }
        })

        viewPager.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemViewType(position: Int): Int = position

            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val layoutId = if (viewType == 0) R.layout.layout_film_grid else R.layout.layout_film_form
                val v = LayoutInflater.from(parent.context).inflate(layoutId, parent, false)
                return object : RecyclerView.ViewHolder(v) {}
            }

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                if (position == 0) {
                    val v = holder.itemView
                    val rvFilms = v.findViewById<RecyclerView>(R.id.rvFilms)
                    val swipeRefresh = v.findViewById<SwipeRefreshLayout>(R.id.swipeRefreshLayout)

                    swipeRefresh.setColorSchemeColors(Color.parseColor("#C9B88A"))
                    swipeRefresh.setProgressBackgroundColorSchemeColor(Color.parseColor("#1C2B3C"))

                    val etSearch = v.findViewById<EditText>(R.id.etSearchQuery)
                    val btnSearchIcon = v.findViewById<ImageView>(R.id.btnSearchIcon)
                    val btnOpenFilter = v.findViewById<ImageView>(R.id.btnOpenFilter)

                    // Matikan paksa teks error lama yang menutupi tombol search dari XML
                    v.findViewById<View>(R.id.tvFilmsEmptyState)?.visibility = View.GONE

                    // --- LOGIKA ANIMASI EXPAND SEARCH BAR (DIKEMBALIKAN) ---
                    btnSearchIcon?.setOnClickListener {
                        TransitionManager.beginDelayedTransition(v as ViewGroup)
                        if (etSearch.visibility == View.GONE) {
                            etSearch.visibility = View.VISIBLE
                            etSearch.requestFocus()
                        } else {
                            etSearch.visibility = View.GONE
                            etSearch.text.clear()
                        }
                    }

                    // --- LOGIKA GRID AGAR EMPTY STATE BISA MENGAMBIL 3 KOLOM PENUH ---
                    val gridLayoutManager = GridLayoutManager(requireContext(), 3)
                    gridLayoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                        override fun getSpanSize(pos: Int): Int {
                            return if (rvFilms.adapter?.getItemViewType(pos) == 1) 3 else 1
                        }
                    }
                    rvFilms.layoutManager = gridLayoutManager
                    rvFilms.adapter = filmsAdapter

                    swipeRefresh.setOnRefreshListener {
                        fetchAllFilms(swipeRefresh)
                        fetchWatchedStatus()
                    }

                    etSearch.addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                            currentSearchQuery = s.toString().trim()
                            filterFilms()
                        }
                        override fun afterTextChanged(s: Editable?) {}
                    })

                    btnOpenFilter.setOnClickListener {
                        showFilterBottomSheet()
                    }

                } else {
                    setupForm(holder.itemView)
                }
            }
            override fun getItemCount(): Int = 2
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
                        if (filmId.isNotEmpty()) {
                            watchedFilmIds.add(filmId)
                        }
                    }
                }
            }
            filterFilms()
        }
    }

    private fun filterFilms() {
        var resultList = allFilmsList.toList()

        if (currentSearchQuery.isNotEmpty()) {
            resultList = resultList.filter {
                it.title.contains(currentSearchQuery, ignoreCase = true)
            }
        }

        if (selectedFilterYear.isNotEmpty()) {
            resultList = resultList.filter { it.year == selectedFilterYear }
        }

        if (selectedFilterGenre.isNotEmpty()) {
            resultList = resultList.filter {
                it.genre.contains(selectedFilterGenre, ignoreCase = true)
            }
        }

        if (isFadeWatchedActive) {
            resultList = resultList.filter { !watchedFilmIds.contains(it.id) }
        }

        filteredFilmsList.clear()
        filteredFilmsList.addAll(resultList)
        filmsAdapter?.notifyDataSetChanged() // Akan otomatis merender Empty State jika kosong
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

    private fun setupForm(view: View) {
        val etTitle = view.findViewById<EditText>(R.id.etFilmTitle)
        val etYear = view.findViewById<EditText>(R.id.etFilmYear)
        val etDirector = view.findViewById<EditText>(R.id.etFilmDirector)
        val etDesc = view.findViewById<EditText>(R.id.etFilmDesc)
        val etActors = view.findViewById<EditText>(R.id.etFilmActors)
        val cgGenre = view.findViewById<ChipGroup>(R.id.cgFilmGenre)

        val etPosterUrl = view.findViewById<EditText>(R.id.etFilmPosterUrl)
        val etBackdropUrl = view.findViewById<EditText>(R.id.etFilmBackdropUrl)

        val btnSave = view.findViewById<Button>(R.id.btnSaveFilm)

        btnSave.setOnClickListener {
            val title = etTitle.text.toString().trim()
            val year = etYear.text.toString().trim()
            val director = etDirector.text.toString().trim()
            val desc = etDesc.text.toString().trim()
            val actors = etActors.text.toString().trim()
            val posterUrl = etPosterUrl.text.toString().trim()
            val backdropUrl = etBackdropUrl.text.toString().trim()

            val selectedGenres = mutableListOf<String>()
            for (i in 0 until cgGenre.childCount) {
                val chip = cgGenre.getChildAt(i) as Chip
                if (chip.isChecked) selectedGenres.add(chip.text.toString())
            }

            if (title.isEmpty()) {
                Toast.makeText(requireContext(), "Judul tidak boleh kosong", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val newFilm = hashMapOf(
                "title" to title,
                "year" to year,
                "director" to director,
                "description" to desc,
                "actors" to actors,
                "genre" to selectedGenres.joinToString(", "),
                "posterUrl" to posterUrl,
                "backdropUrl" to backdropUrl
            )

            db.collection("films").add(newFilm)
                .addOnSuccessListener {
                    if (!isAdded) return@addOnSuccessListener
                    Toast.makeText(requireContext(), "Film berhasil disimpan!", Toast.LENGTH_SHORT).show()
                    etTitle.text.clear()
                    etYear.text.clear()
                    etDirector.text.clear()
                    etDesc.text.clear()
                    etActors.text.clear()
                    etPosterUrl.text.clear()
                    etBackdropUrl.text.clear()
                    cgGenre.clearCheck()

                    fetchAllFilms(null)
                }
                .addOnFailureListener {
                    if (!isAdded) return@addOnFailureListener
                    Toast.makeText(requireContext(), "Gagal menyimpan film", Toast.LENGTH_SHORT).show()
                }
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

    // --- ADAPTER FILM DENGAN LOGIKA EMPTY STATE AMAN ---
    inner class FilmsAdapter(private val list: List<Film>) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        override fun getItemViewType(position: Int): Int {
            return if (list.isEmpty()) 1 else 0
        }

        inner class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
            val ivPoster: ImageView = v.findViewById(R.id.ivFilmPoster)
        }

        inner class EmptyViewHolder(v: View) : RecyclerView.ViewHolder(v)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            if (viewType == 1) {
                // Teks dicetak di memori sehingga tidak bertabrakan dengan elemen XML lain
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
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_film, parent, false)
            return ViewHolder(v)
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            if (getItemViewType(position) == 1) return

            val filmHolder = holder as ViewHolder
            val film = list[position]
            Glide.with(filmHolder.itemView.context).load(film.posterUrl).placeholder(android.R.drawable.ic_menu_gallery).into(filmHolder.ivPoster)

            filmHolder.ivPoster.alpha = 1.0f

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