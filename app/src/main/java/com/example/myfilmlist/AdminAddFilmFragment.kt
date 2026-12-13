package com.example.myfilmlist

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.firebase.firestore.FirebaseFirestore

class AdminAddFilmFragment : Fragment() {

    private val db = FirebaseFirestore.getInstance()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        // Langsung panggil layout formulir, bebas dari header!
        val view = inflater.inflate(R.layout.layout_film_form, container, false)
        setupForm(view)
        return view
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
                }
                .addOnFailureListener {
                    if (!isAdded) return@addOnFailureListener
                    Toast.makeText(requireContext(), "Gagal menyimpan film", Toast.LENGTH_SHORT).show()
                }
        }
    }
}