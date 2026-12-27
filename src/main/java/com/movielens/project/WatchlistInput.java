// Owner: Bahadır Kurt
package com.movielens.project;

record WatchlistInput(String title, String description, boolean isPublic) {
    WatchlistInput validated() {
        String name = title == null ? "" : title.strip();
        String note = description == null ? "" : description.strip();
        if (name.isBlank() || name.codePointCount(0, name.length()) > 100) {
            throw new IllegalArgumentException("Liste adı 1–100 karakter olmalı.");
        }
        if (note.codePointCount(0, note.length()) > 500) {
            throw new IllegalArgumentException("Açıklama en fazla 500 karakter olabilir.");
        }
        return new WatchlistInput(name, note.isEmpty() ? null : note, isPublic);
    }
}
