// Owner: Bahadır Kurt
package com.movielens.project;

record MovieInput(String title, Integer releaseYear, String imdbId, Long tmdbId) {
    MovieInput validated() {
        String name = title == null ? "" : title.strip();
        if (name.isBlank() || name.codePointCount(0, name.length()) > 255) {
            throw new IllegalArgumentException("Film adı 1–255 karakter olmalı.");
        }
        if (releaseYear != null && (releaseYear < 1000 || releaseYear > 9999)) {
            throw new IllegalArgumentException("Yıl dört basamaklı olmalı.");
        }
        String imdb = imdbId == null || imdbId.isBlank() ? null : imdbId.strip();
        if (imdb != null && !imdb.matches("(tt)?[0-9]{1,18}")) {
            throw new IllegalArgumentException("IMDb numarası rakamlardan oluşmalı ve tt ile başlayabilir.");
        }
        if (tmdbId != null && tmdbId < 1) {
            throw new IllegalArgumentException("TMDB numarası pozitif olmalı.");
        }
        return new MovieInput(name, releaseYear, imdb, tmdbId);
    }
}
