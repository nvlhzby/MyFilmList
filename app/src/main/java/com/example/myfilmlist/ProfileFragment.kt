package com.example.myfilmlist

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.transition.ChangeBounds
import android.transition.TransitionManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WatchedFilm(
    val id: String,
    val title: String,
    val posterUrl: String,
    val rating: Float,
    val isLiked: Boolean
) {
    override fun toString(): String = title
}

data class DiaryFilm(
    val filmId: String, val title: String, val posterUrl: String,
    val rating: Float, val isLiked: Boolean, val dateStr: String, val parsedDate: Date
)

class ProfileFragment : Fragment() {

    private lateinit var viewPager: ViewPager2
    private val db = FirebaseFirestore.getInstance()
    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid ?: ""

    private var profileImageUrl = ""
    private var profileUsername = ""
    private var profileLocation = "Pilih Lokasi"
    private var profileInsta = ""
    private var profileBio = ""

    private var fav1Poster = ""; private var fav1Id = ""
    private var fav2Poster = ""; private var fav2Id = ""
    private var fav3Poster = ""; private var fav3Id = ""
    private var fav4Poster = ""; private var fav4Id = ""

    private var bsAvatarPreview: ImageView? = null
    private var selectedAvatarUri: Uri? = null

    private val watchedFilmsList = mutableListOf<WatchedFilm>()
    private val diaryFilmList = mutableListOf<DiaryFilm>()
    private var ratingCounts = IntArray(10) { 0 }

    private var totalFilmsCount = 0
    private var totalWatchlistCount = 0
    private var isFirstResume = true

    override fun onResume() {
        super.onResume()
        if (isFirstResume) {
            isFirstResume = false
        } else if (currentUserId.isNotEmpty()) {
            fetchProfileData()
            fetchWatchedFilmsAndRatings()
            fetchDiaryData()
        }
    }

    private val jawaBaratLocations = arrayOf(
        "Pilih Lokasi", "Bandung", "Bandung Barat", "Bekasi", "Bogor", "Ciamis",
        "Cianjur", "Cirebon", "Garut", "Indramayu", "Karawang", "Kuningan",
        "Majalengka", "Pangandaran", "Purwakarta", "Subang", "Sukabumi",
        "Sumedang", "Tasikmalaya", "Banjar", "Cimahi", "Depok"
    )

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            requireContext().contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            selectedAvatarUri = it
            bsAvatarPreview?.imageTintList = null
            bsAvatarPreview?.setImageURI(it)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {

        if (currentUserId.isEmpty()) {
            Toast.makeText(requireContext(), "Sesi login tidak valid. Silakan login ulang.", Toast.LENGTH_LONG).show()
            FirebaseAuth.getInstance().signOut()
            val sharedPref = requireActivity().getSharedPreferences("UserSession", android.content.Context.MODE_PRIVATE)
            sharedPref.edit().putBoolean("isLoggedIn", false).apply()
            val intent = Intent(requireContext(), LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            return inflater.inflate(R.layout.fragment_profile, container, false)
        }

        val view = inflater.inflate(R.layout.fragment_profile, container, false)

        viewPager = view.findViewById(R.id.viewPagerProfile)
        val tabContainer = view.findViewById<ConstraintLayout>(R.id.tabContainerProfile)
        val tabCapsule = view.findViewById<View>(R.id.tabCapsuleProfile)
        val tvProfileTab = view.findViewById<TextView>(R.id.tvProfileTab)
        val tvDiaryTab = view.findViewById<TextView>(R.id.tvDiaryTab)

        tvProfileTab.setOnClickListener { viewPager.currentItem = 0 }
        tvDiaryTab.setOnClickListener { viewPager.currentItem = 1 }

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                if (position == 0) {
                    tvProfileTab.setTextColor(Color.WHITE)
                    tvDiaryTab.setTextColor(Color.parseColor("#6E8AAA"))
                    geserKapsul(tabContainer, tabCapsule, tvProfileTab)
                } else {
                    tvProfileTab.setTextColor(Color.parseColor("#6E8AAA"))
                    tvDiaryTab.setTextColor(Color.WHITE)
                    geserKapsul(tabContainer, tabCapsule, tvDiaryTab)
                }
            }
        })

        viewPager.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemViewType(position: Int): Int = position

            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val layoutId = if (viewType == 0) R.layout.layout_profile_content else R.layout.layout_film_grid
                val v = LayoutInflater.from(parent.context).inflate(layoutId, parent, false)
                return object : RecyclerView.ViewHolder(v) {}
            }

            @SuppressLint("ClickableViewAccessibility")
            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                val v = holder.itemView
                if (position == 0) {
                    val btnEditProfile = v.findViewById<ImageView>(R.id.btnEditProfile)
                    val ivAvatar = v.findViewById<ImageView>(R.id.ivProfileAvatar)
                    val tvUsername = v.findViewById<TextView>(R.id.tvProfileUsername)
                    val tvLocation = v.findViewById<TextView>(R.id.tvProfileLocation)
                    val tvInsta = v.findViewById<TextView>(R.id.tvProfileInsta)
                    val tvBio = v.findViewById<TextView>(R.id.tvProfileBio)
                    val ivFav1 = v.findViewById<ImageView>(R.id.ivFav1)
                    val ivFav2 = v.findViewById<ImageView>(R.id.ivFav2)
                    val ivFav3 = v.findViewById<ImageView>(R.id.ivFav3)
                    val ivFav4 = v.findViewById<ImageView>(R.id.ivFav4)

                    val tvTotalFilmsCount = v.findViewById<TextView>(R.id.tvTotalFilmsCount)
                    val tvTotalWatchlistCount = v.findViewById<TextView>(R.id.tvTotalWatchlistCount)
                    val btnMenuFilms = v.findViewById<RelativeLayout>(R.id.btnMenuFilms)
                    val btnMenuWatchlist = v.findViewById<RelativeLayout>(R.id.btnMenuWatchlist)

                    val rvProfileDiary = v.findViewById<RecyclerView>(R.id.rvProfileDiary)
                    rvProfileDiary.layoutManager = GridLayoutManager(requireContext(), 4)
                    rvProfileDiary.adapter = RecentDiaryAdapter(diaryFilmList.take(4))

                    if (profileImageUrl.isNotEmpty()) {
                        ivAvatar.imageTintList = null
                        Glide.with(requireContext()).load(profileImageUrl).centerCrop().into(ivAvatar)
                    } else {
                        ivAvatar.setImageResource(android.R.drawable.ic_menu_camera)
                        ivAvatar.imageTintList = ColorStateList.valueOf(Color.parseColor("#4A6580"))
                    }

                    tvUsername.text = if (profileUsername.isNotEmpty()) profileUsername else "Username"
                    tvLocation.text = if (profileLocation != "Pilih Lokasi") profileLocation else "Indonesia"
                    tvInsta.text = if (profileInsta.isNotEmpty()) profileInsta else "instagram.com"
                    tvBio.text = if (profileBio.isNotEmpty()) profileBio else "Welcome to my profile, feel free to share 😊"

                    if (fav1Poster.isNotEmpty()) Glide.with(requireContext()).load(fav1Poster).centerCrop().into(ivFav1) else ivFav1.setImageDrawable(null)
                    if (fav2Poster.isNotEmpty()) Glide.with(requireContext()).load(fav2Poster).centerCrop().into(ivFav2) else ivFav2.setImageDrawable(null)
                    if (fav3Poster.isNotEmpty()) Glide.with(requireContext()).load(fav3Poster).centerCrop().into(ivFav3) else ivFav3.setImageDrawable(null)
                    if (fav4Poster.isNotEmpty()) Glide.with(requireContext()).load(fav4Poster).centerCrop().into(ivFav4) else ivFav4.setImageDrawable(null)

                    ivFav1.setOnClickListener { val id = fav1Id.ifEmpty { watchedFilmsList.find { it.posterUrl == fav1Poster }?.id ?: "" }; if (id.isNotEmpty()) openFilmDetail(id) }
                    ivFav2.setOnClickListener { val id = fav2Id.ifEmpty { watchedFilmsList.find { it.posterUrl == fav2Poster }?.id ?: "" }; if (id.isNotEmpty()) openFilmDetail(id) }
                    ivFav3.setOnClickListener { val id = fav3Id.ifEmpty { watchedFilmsList.find { it.posterUrl == fav3Poster }?.id ?: "" }; if (id.isNotEmpty()) openFilmDetail(id) }
                    ivFav4.setOnClickListener { val id = fav4Id.ifEmpty { watchedFilmsList.find { it.posterUrl == fav4Poster }?.id ?: "" }; if (id.isNotEmpty()) openFilmDetail(id) }

                    tvTotalFilmsCount.text = totalFilmsCount.toString()
                    tvTotalWatchlistCount.text = totalWatchlistCount.toString()

                    val userNameDisplay = if (profileUsername.isNotEmpty()) profileUsername else "User"

                    btnMenuFilms.setOnClickListener {
                        val intent = Intent(requireContext(), UserFilmsActivity::class.java)
                        intent.putExtra("USER_ID", currentUserId)
                        intent.putExtra("DISPLAY_TYPE", "FILMS")
                        intent.putExtra("USER_NAME", userNameDisplay)
                        startActivity(intent)
                    }

                    btnMenuWatchlist.setOnClickListener {
                        val intent = Intent(requireContext(), UserFilmsActivity::class.java)
                        intent.putExtra("USER_ID", currentUserId)
                        intent.putExtra("DISPLAY_TYPE", "WATCHLIST")
                        intent.putExtra("USER_NAME", userNameDisplay)
                        startActivity(intent)
                    }

                    val maxCount = ratingCounts.maxOrNull() ?: 0
                    val maxBarHeightDp = 60f
                    val density = v.resources.displayMetrics.density

                    val bars = listOf(
                        v.findViewById<View>(R.id.barRate1), v.findViewById<View>(R.id.barRate2),
                        v.findViewById<View>(R.id.barRate3), v.findViewById<View>(R.id.barRate4),
                        v.findViewById<View>(R.id.barRate5), v.findViewById<View>(R.id.barRate6),
                        v.findViewById<View>(R.id.barRate7), v.findViewById<View>(R.id.barRate8),
                        v.findViewById<View>(R.id.barRate9), v.findViewById<View>(R.id.barRate10)
                    )

                    for (i in 0..9) {
                        val count = ratingCounts[i]
                        val heightDp = if (maxCount > 0 && count > 0) {
                            (count.toFloat() / maxCount.toFloat()) * maxBarHeightDp
                        } else {
                            2f
                        }

                        val layoutParams = bars[i].layoutParams
                        layoutParams.height = (heightDp * density).toInt()
                        bars[i].layoutParams = layoutParams
                    }

                    val chartContainer = v.findViewById<LinearLayout>(R.id.llRatingsChart)
                    val tooltip = v.findViewById<TextView>(R.id.tvRatingTooltip)

                    chartContainer.setOnTouchListener { view, event ->
                        when (event.action) {
                            android.view.MotionEvent.ACTION_DOWN -> {
                                view.parent.requestDisallowInterceptTouchEvent(true)
                                updateTooltip(view, event.x, tooltip)
                                true
                            }
                            android.view.MotionEvent.ACTION_MOVE -> {
                                updateTooltip(view, event.x, tooltip)
                                true
                            }
                            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                                view.parent.requestDisallowInterceptTouchEvent(false)
                                tooltip.visibility = View.GONE
                                true
                            }
                            else -> false
                        }
                    }

                    btnEditProfile.setOnClickListener { view ->
                        val popupMenu = PopupMenu(requireContext(), view)
                        popupMenu.menu.add(0, 1, 0, "Edit Profile")
                        popupMenu.menu.add(0, 2, 1, "Log Out")

                        popupMenu.setOnMenuItemClickListener { item ->
                            when (item.itemId) {
                                1 -> {
                                    showEditProfileBottomSheet()
                                    true
                                }
                                // --- PERUBAHAN MEMBERSIHKAN SESI LOGOUT ---
                                2 -> {
                                    AlertDialog.Builder(requireContext())
                                        .setTitle("Log Out")
                                        .setMessage("Apakah kamu yakin ingin keluar dari akun ini?")
                                        .setPositiveButton("Log Out") { _, _ ->
                                            FirebaseAuth.getInstance().signOut()

                                            // Hapus status sesi dengan clear()
                                            val sharedPref = requireActivity().getSharedPreferences("UserSession", android.content.Context.MODE_PRIVATE)
                                            with (sharedPref.edit()) {
                                                clear()
                                                apply()
                                            }

                                            val intent = Intent(requireContext(), LoginActivity::class.java)
                                            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                            startActivity(intent)
                                        }
                                        .setNegativeButton("Batal", null)
                                        .show()
                                    true
                                }
                                // ------------------------------------------
                                else -> false
                            }
                        }
                        popupMenu.show()
                    }
                } else {
                    v.findViewById<View>(R.id.cvSearch)?.visibility = View.GONE
                    v.findViewById<View>(R.id.btnOpenFilter)?.visibility = View.GONE

                    val rvFilms = v.findViewById<RecyclerView>(R.id.rvFilms)
                    val swipeRefresh = v.findViewById<SwipeRefreshLayout>(R.id.swipeRefreshLayout)

                    swipeRefresh?.setColorSchemeColors(Color.parseColor("#C9B88A"))
                    swipeRefresh?.setProgressBackgroundColorSchemeColor(Color.parseColor("#1C2B3C"))

                    swipeRefresh?.setOnRefreshListener {
                        fetchDiaryData()
                        swipeRefresh.isRefreshing = false
                    }

                    rvFilms.layoutManager = LinearLayoutManager(requireContext())
                    rvFilms.adapter = FullDiaryListAdapter(diaryFilmList)
                }
            }
            override fun getItemCount(): Int = 2
        }

        fetchProfileData()
        fetchWatchedFilmsAndRatings()
        fetchDiaryData()

        return view
    }

    private fun updateTooltip(view: View, x: Float, tooltip: TextView) {
        val width = view.width
        val sectionWidth = width / 10f
        var index = (x / sectionWidth).toInt()

        if (index < 0) index = 0
        if (index > 9) index = 9

        val count = ratingCounts[index]
        val ratingValue = (index + 1) * 0.5f

        val stars = if (ratingValue % 1 == 0f) "${ratingValue.toInt()}.0" else ratingValue.toString()

        tooltip.text = "$count film\n($stars ★)"
        tooltip.visibility = View.VISIBLE

        var tooltipX = x - (tooltip.width / 2)
        if (tooltipX < 0f) tooltipX = 0f
        if (tooltipX + tooltip.width > width) tooltipX = (width - tooltip.width).toFloat()

        tooltip.x = tooltipX
    }

    private fun fetchWatchedFilmsAndRatings() {
        if (currentUserId.isEmpty()) return

        db.collection("user_interactions").get().addOnSuccessListener { docs ->
            watchedFilmsList.clear()
            watchedFilmsList.add(WatchedFilm("", "--- Kosongkan ---", "", 0f, false))
            ratingCounts.fill(0)
            totalFilmsCount = 0
            totalWatchlistCount = 0

            for (doc in docs) {
                if (doc.id.startsWith("${currentUserId}_")) {
                    val isWatched = doc.getBoolean("isWatched") ?: false
                    val isInWatchlist = doc.getBoolean("isInWatchlist") ?: false
                    val rating = doc.getDouble("rating")?.toFloat() ?: 0f
                    val isLiked = doc.getBoolean("isLiked") ?: false

                    if (isWatched) {
                        totalFilmsCount++
                        val filmId = doc.getString("filmId") ?: ""
                        val title = doc.getString("title") ?: "Unknown"
                        val posterUrl = doc.getString("posterUrl") ?: ""

                        watchedFilmsList.add(WatchedFilm(filmId, title, posterUrl, rating, isLiked))
                    }

                    if (isInWatchlist) {
                        totalWatchlistCount++
                    }

                    if (rating > 0f) {
                        val index = ((rating / 0.5f) - 1).toInt()
                        if (index in 0..9) {
                            ratingCounts[index]++
                        }
                    }
                }
            }
            if (!isAdded) return@addOnSuccessListener
            viewPager.adapter?.notifyItemChanged(0)
        }
    }

    private fun fetchDiaryData() {
        if (currentUserId.isEmpty()) return

        val sdf = SimpleDateFormat("d/M/yyyy", Locale.ENGLISH)
        db.collection("user_interactions").get().addOnSuccessListener { docs ->
            diaryFilmList.clear()
            for (doc in docs) {
                if (doc.id.startsWith("${currentUserId}_")) {
                    val isInDiary = doc.getBoolean("isInDiary") ?: false
                    if (isInDiary) {
                        val filmId = doc.getString("filmId") ?: ""
                        val title = doc.getString("title") ?: "Unknown"
                        val posterUrl = doc.getString("posterUrl") ?: ""
                        val rating = doc.getDouble("rating")?.toFloat() ?: 0f
                        val isLiked = doc.getBoolean("isLiked") ?: false
                        val dateStr = doc.getString("diaryDate") ?: ""

                        val parsedDate = try {
                            sdf.parse(dateStr) ?: Date(0)
                        } catch (e: Exception) {
                            Date(0)
                        }
                        diaryFilmList.add(DiaryFilm(filmId, title, posterUrl, rating, isLiked, dateStr, parsedDate))
                    }
                }
            }
            diaryFilmList.sortByDescending { it.parsedDate }
            if (!isAdded) return@addOnSuccessListener
            viewPager.adapter?.notifyDataSetChanged()
        }
    }

    private fun fetchProfileData() {
        if (currentUserId.isEmpty()) return

        db.collection("users").document(currentUserId).get().addOnSuccessListener { doc ->
            if (!isAdded) return@addOnSuccessListener
            if (doc.exists()) {
                profileImageUrl = doc.getString("profileImageUrl") ?: ""
                profileUsername = doc.getString("username") ?: ""
                profileLocation = doc.getString("location") ?: "Pilih Lokasi"
                profileInsta = doc.getString("instagram") ?: ""
                profileBio = doc.getString("bio") ?: ""

                fav1Poster = doc.getString("fav1Poster") ?: ""; fav1Id = doc.getString("fav1Id") ?: ""
                fav2Poster = doc.getString("fav2Poster") ?: ""; fav2Id = doc.getString("fav2Id") ?: ""
                fav3Poster = doc.getString("fav3Poster") ?: ""; fav3Id = doc.getString("fav3Id") ?: ""
                fav4Poster = doc.getString("fav4Poster") ?: ""; fav4Id = doc.getString("fav4Id") ?: ""

                viewPager.adapter?.notifyItemChanged(0)
            }
        }
    }

    private fun showEditProfileBottomSheet() {
        val dialog = BottomSheetDialog(requireContext())
        val view = layoutInflater.inflate(R.layout.layout_edit_profile, null)
        dialog.setContentView(view)

        bsAvatarPreview = view.findViewById(R.id.ivBsEditAvatar)
        val etAvatarUrl = view.findViewById<EditText>(R.id.etEditAvatarUrl)
        val etUsername = view.findViewById<EditText>(R.id.etEditUsername)
        val spinnerLocation = view.findViewById<Spinner>(R.id.spinnerLocation)
        val etInsta = view.findViewById<EditText>(R.id.etEditInsta)
        val etBio = view.findViewById<EditText>(R.id.etEditBio)

        val acFav1 = view.findViewById<AutoCompleteTextView>(R.id.acFav1)
        val acFav2 = view.findViewById<AutoCompleteTextView>(R.id.acFav2)
        val acFav3 = view.findViewById<AutoCompleteTextView>(R.id.acFav3)
        val acFav4 = view.findViewById<AutoCompleteTextView>(R.id.acFav4)

        val btnSave = view.findViewById<Button>(R.id.btnSaveProfile)

        val spinnerAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, jawaBaratLocations)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerLocation.adapter = spinnerAdapter

        val adapterFav = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, watchedFilmsList.map { it.title })
        acFav1.setAdapter(adapterFav)
        acFav2.setAdapter(adapterFav)
        acFav3.setAdapter(adapterFav)
        acFav4.setAdapter(adapterFav)

        if (profileImageUrl.isNotEmpty()) {
            bsAvatarPreview?.imageTintList = null
            Glide.with(requireContext()).load(profileImageUrl).centerCrop().into(bsAvatarPreview!!)
            etAvatarUrl.setText(profileImageUrl)
        } else {
            bsAvatarPreview?.setImageResource(android.R.drawable.ic_menu_camera)
            bsAvatarPreview?.imageTintList = ColorStateList.valueOf(Color.parseColor("#4A6580"))
        }

        etUsername.setText(profileUsername)
        etInsta.setText(profileInsta)
        etBio.setText(profileBio)
        val spinnerPosition = spinnerAdapter.getPosition(profileLocation)
        if (spinnerPosition >= 0) spinnerLocation.setSelection(spinnerPosition)

        val currentTitleFav1 = watchedFilmsList.find { it.id == fav1Id }?.title ?: ""
        val currentTitleFav2 = watchedFilmsList.find { it.id == fav2Id }?.title ?: ""
        val currentTitleFav3 = watchedFilmsList.find { it.id == fav3Id }?.title ?: ""
        val currentTitleFav4 = watchedFilmsList.find { it.id == fav4Id }?.title ?: ""

        acFav1.setText(currentTitleFav1, false)
        acFav2.setText(currentTitleFav2, false)
        acFav3.setText(currentTitleFav3, false)
        acFav4.setText(currentTitleFav4, false)

        bsAvatarPreview?.setOnClickListener {
            Toast.makeText(requireContext(), "Silakan paste link foto di kotak bawahnya", Toast.LENGTH_SHORT).show()
        }

        btnSave.setOnClickListener {
            val fav1TitleInput = acFav1.text.toString().trim()
            val fav2TitleInput = acFav2.text.toString().trim()
            val fav3TitleInput = acFav3.text.toString().trim()
            val fav4TitleInput = acFav4.text.toString().trim()

            val f1 = watchedFilmsList.find { it.title.equals(fav1TitleInput, ignoreCase = true) }
            val f2 = watchedFilmsList.find { it.title.equals(fav2TitleInput, ignoreCase = true) }
            val f3 = watchedFilmsList.find { it.title.equals(fav3TitleInput, ignoreCase = true) }
            val f4 = watchedFilmsList.find { it.title.equals(fav4TitleInput, ignoreCase = true) }

            val finalAvatarUrl = etAvatarUrl.text.toString().trim()

            val userData = hashMapOf(
                "username" to etUsername.text.toString().trim(),
                "location" to spinnerLocation.selectedItem.toString(),
                "instagram" to etInsta.text.toString().trim(),
                "bio" to etBio.text.toString().trim(),
                "profileImageUrl" to finalAvatarUrl,
                "fav1Poster" to (f1?.posterUrl ?: ""), "fav1Id" to (f1?.id ?: ""),
                "fav2Poster" to (f2?.posterUrl ?: ""), "fav2Id" to (f2?.id ?: ""),
                "fav3Poster" to (f3?.posterUrl ?: ""), "fav3Id" to (f3?.id ?: ""),
                "fav4Poster" to (f4?.posterUrl ?: ""), "fav4Id" to (f4?.id ?: "")
            )

            db.collection("users").document(currentUserId)
                .set(userData, SetOptions.merge())
                .addOnSuccessListener {
                    if (!isAdded) return@addOnSuccessListener
                    Toast.makeText(requireContext(), "Profil berhasil diupdate!", Toast.LENGTH_SHORT).show()
                    fetchProfileData()
                    dialog.dismiss()
                }
                .addOnFailureListener {
                    if (!isAdded) return@addOnFailureListener
                    Toast.makeText(requireContext(), "Gagal mengupdate profil", Toast.LENGTH_SHORT).show()
                }
        }
        dialog.show()
    }

    private fun getStarRatingString(rating: Float): String {
        if (rating == 0f) return ""
        val wholeStars = rating.toInt()
        val hasHalfStar = (rating - wholeStars) >= 0.5f
        val stars = StringBuilder()
        for (i in 0 until wholeStars) stars.append("★")
        if (hasHalfStar) stars.append("½")
        return stars.toString()
    }

    private fun parseDateToDayMonth(date: Date): String {
        return SimpleDateFormat("d\nMMM", Locale.ENGLISH).format(date)
    }

    private fun openFilmDetail(filmId: String) {
        db.collection("films").document(filmId).get().addOnSuccessListener { doc ->
            if (!isAdded) return@addOnSuccessListener
            if (doc.exists()) {
                val intent = Intent(requireContext(), FilmDetailActivity::class.java).apply {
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
                Toast.makeText(requireContext(), "Data film tidak ditemukan", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun removeFilmFromDiary(diary: DiaryFilm) {
        AlertDialog.Builder(requireContext())
            .setTitle("Hapus dari Diary")
            .setMessage("Apakah kamu yakin ingin menghapus '${diary.title}' dari catatan Diary?")
            .setPositiveButton("Hapus") { _, _ ->
                db.collection("user_interactions").document("${currentUserId}_${diary.filmId}")
                    .update("isInDiary", false, "diaryDate", "")
                    .addOnSuccessListener {
                        if (!isAdded) return@addOnSuccessListener
                        Toast.makeText(requireContext(), "Film dihapus dari Diary", Toast.LENGTH_SHORT).show()
                        fetchDiaryData()
                    }
                    .addOnFailureListener {
                        if (!isAdded) return@addOnFailureListener
                        Toast.makeText(requireContext(), "Gagal menghapus dari Diary", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    inner class RecentDiaryAdapter(private val list: List<DiaryFilm>) : RecyclerView.Adapter<RecentDiaryAdapter.ViewHolder>() {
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
            holder.tvRating.text = getStarRatingString(diary.rating)

            holder.itemView.setOnClickListener { openFilmDetail(diary.filmId) }
            holder.itemView.setOnLongClickListener { removeFilmFromDiary(diary); true }
        }
        override fun getItemCount() = list.size
    }

    inner class FullDiaryListAdapter(private val list: List<DiaryFilm>) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        override fun getItemViewType(position: Int): Int {
            return if (list.isEmpty()) 1 else 0
        }

        inner class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
            val tvMonthYearHeader: TextView = v.findViewById(R.id.tvMonthYearHeader)
            val tvDateBox: TextView = v.findViewById(R.id.tvDiaryDateBox)
            val ivPoster: ImageView = v.findViewById(R.id.ivDiaryListPoster)
            val tvTitle: TextView = v.findViewById(R.id.tvDiaryListTitle)
            val tvRating: TextView = v.findViewById(R.id.tvDiaryListRating)
            val ivLike: ImageView = v.findViewById(R.id.ivDiaryListLike)
        }

        inner class EmptyViewHolder(v: View) : RecyclerView.ViewHolder(v)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            if (viewType == 1) {
                val tv = TextView(parent.context).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 800)
                    gravity = android.view.Gravity.CENTER
                    text = "Belum ada catatan film di Diary-mu.\nSilakan klik 'Log to diary' pada film yang kamu tonton!"
                    setTextColor(Color.parseColor("#8AA3C0"))
                    textSize = 14f
                    textAlignment = View.TEXT_ALIGNMENT_CENTER
                }
                return EmptyViewHolder(tv)
            }
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_diary_list, parent, false)
            return ViewHolder(v)
        }

        private fun getMonthYearString(date: Date): String {
            return SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(date).uppercase(Locale.ENGLISH)
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            if (getItemViewType(position) == 1) return

            val diaryHolder = holder as ViewHolder
            val diary = list[position]

            val currentMonthYear = getMonthYearString(diary.parsedDate)
            val previousMonthYear = if (position > 0) getMonthYearString(list[position - 1].parsedDate) else ""

            if (currentMonthYear != previousMonthYear) {
                diaryHolder.tvMonthYearHeader.visibility = View.VISIBLE
                diaryHolder.tvMonthYearHeader.text = currentMonthYear
            } else {
                diaryHolder.tvMonthYearHeader.visibility = View.GONE
            }

            diaryHolder.tvDateBox.text = parseDateToDayMonth(diary.parsedDate)
            diaryHolder.tvTitle.text = diary.title
            Glide.with(diaryHolder.itemView.context).load(diary.posterUrl).placeholder(android.R.drawable.ic_menu_gallery).into(diaryHolder.ivPoster)

            diaryHolder.tvRating.text = getStarRatingString(diary.rating)
            diaryHolder.ivLike.visibility = if (diary.isLiked) View.VISIBLE else View.GONE

            diaryHolder.itemView.setOnClickListener { openFilmDetail(diary.filmId) }
            diaryHolder.itemView.setOnLongClickListener { removeFilmFromDiary(diary); true }
        }

        override fun getItemCount() = if (list.isEmpty()) 1 else list.size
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
}