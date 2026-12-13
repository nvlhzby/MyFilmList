package com.example.myfilmlist

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.bumptech.glide.Glide
import com.google.firebase.firestore.FirebaseFirestore

// Model data internal untuk menampung informasi user
data class UserAccount(val uid: String, val username: String, val bio: String, val avatarUrl: String)

class AdminUserManagementFragment : Fragment() {

    private val db = FirebaseFirestore.getInstance()
    private val userList = mutableListOf<UserAccount>()
    private lateinit var userAdapter: UserManagementAdapter
    private var isFirstResume = true

    override fun onResume() {
        super.onResume()
        if (isFirstResume) {
            isFirstResume = false
        } else {
            fetchAllUsers(null)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.layout_admin_user_management, container, false)

        val rvUsers = view.findViewById<RecyclerView>(R.id.rvAdminUsers)
        val swipeRefresh = view.findViewById<SwipeRefreshLayout>(R.id.swipeRefreshAdminUsers)

        // Atur gaya visual putaran loading refresh
        swipeRefresh.setColorSchemeColors(Color.parseColor("#C9B88A"))
        swipeRefresh.setProgressBackgroundColorSchemeColor(Color.parseColor("#1C2B3C"))

        // Setelan awal RecyclerView
        rvUsers.layoutManager = LinearLayoutManager(requireContext())
        userAdapter = UserManagementAdapter(userList)
        rvUsers.adapter = userAdapter

        swipeRefresh.setOnRefreshListener {
            fetchAllUsers(swipeRefresh)
        }

        // Ambil data pertama kali saat halaman dibuka
        fetchAllUsers(null)

        return view
    }

    private fun fetchAllUsers(swipeRefresh: SwipeRefreshLayout?) {
        swipeRefresh?.isRefreshing = true

        db.collection("users").get().addOnSuccessListener { docs ->
            userList.clear()
            for (doc in docs) {
                val role = doc.getString("role") ?: "user"

                // --- PERBAIKAN: Baca status banned dari database ---
                val isBanned = doc.getBoolean("isBanned") ?: false

                // Kunci Keamanan: Jangan tampilkan sesama Admin DAN jangan tampilkan User yang sudah dihapus/banned!
                if (role != "admin" && !isBanned) {
                    val uid = doc.id
                    val uName = doc.getString("username") ?: "User Tanpa Nama"
                    val uBio = doc.getString("bio") ?: "Belum memperbarui biodata."
                    val uAvatar = doc.getString("profileImageUrl") ?: ""

                    userList.add(UserAccount(uid, uName, uBio, uAvatar))
                }
            }
            userAdapter.notifyDataSetChanged()
            swipeRefresh?.isRefreshing = false
        }.addOnFailureListener {
            swipeRefresh?.isRefreshing = false
            if (!isAdded) return@addOnFailureListener
            Toast.makeText(requireContext(), "Gagal mengambil data pengguna", Toast.LENGTH_SHORT).show()
        }
    }

    // --- ADAPTER RECYCLER VIEW INTERNAL ---
    inner class UserManagementAdapter(private val list: List<UserAccount>) : RecyclerView.Adapter<UserManagementAdapter.ViewHolder>() {

        inner class ViewHolder(v: View) : RecyclerView.ViewHolder(v) {
            val ivAvatar: ImageView = v.findViewById(R.id.ivAdminUserAvatar)
            val tvName: TextView = v.findViewById(R.id.tvAdminUsername)
            val tvBio: TextView = v.findViewById(R.id.tvAdminUserBio)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_user_admin, parent, false)
            return ViewHolder(v)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val user = list[position]
            holder.tvName.text = user.username
            holder.tvBio.text = user.bio

            if (user.avatarUrl.isNotEmpty()) {
                holder.ivAvatar.imageTintList = null
                Glide.with(holder.itemView.context).load(user.avatarUrl).centerCrop().into(holder.ivAvatar)
            } else {
                holder.ivAvatar.setImageResource(android.R.drawable.ic_menu_camera)
                holder.ivAvatar.imageTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#4A6580"))
            }

            // JIKA ROW USER DIKLIK -> Buka profil aktivitas mereka (Mode Pantauan)
            holder.itemView.setOnClickListener {
                val intent = Intent(requireContext(), OtherUserProfileActivity::class.java).apply {
                    putExtra("USER_ID", user.uid)
                    putExtra("USER_NAME", user.username)
                }
                startActivity(intent)
            }
        }

        override fun getItemCount(): Int = list.size
    }
}