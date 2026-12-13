package com.example.myfilmlist

data class Film(
    val id: String,
    val title: String,
    val posterUrl: String,
    val backdropUrl: String,
    val description: String,
    val year: String,
    val director: String,
    val genre: String,
    val actors: String
)
