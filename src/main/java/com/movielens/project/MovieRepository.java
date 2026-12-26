// Owner: Bahadır Kurt
package com.movielens.project;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class MovieRepository {
    private final Database database;

    MovieRepository(Database database) {
        this.database = database;
    }

    record Movie(long id, String title, Integer releaseYear, String imdbId, Long tmdbId) {}

    private Movie readMovie(ResultSet row) throws SQLException {
        return new Movie(row.getLong("movie_id"), row.getString("title"),
                row.getObject("release_year", Integer.class), row.getString("imdb_id"),
                row.getObject("tmdb_id", Long.class));
    }

    private static final int PAGE_SIZE = 20;
    private static final String FILTER = " FROM movies WHERE LOCATE(?, title) > 0 AND (? IS NULL OR release_year = ?)";

    record MoviePage(List<Movie> items, long page, long totalPages, long total, int pageSize) {}

    private void bindFilters(PreparedStatement statement, String query, Integer year) throws SQLException {
        statement.setString(1, query);
        statement.setObject(2, year);
        statement.setObject(3, year);
    }

    MoviePage listMovies(String query, Integer year, long requestedPage) throws SQLException {
        String sql = "SELECT movie_id, title, release_year, imdb_id, tmdb_id" + FILTER
                + " ORDER BY title, movie_id LIMIT ? OFFSET ?";
        List<Movie> movies = new ArrayList<>();
        try (var connection = database.openConnection();
             var count = connection.prepareStatement("SELECT COUNT(*)" + FILTER);
             var statement = connection.prepareStatement(sql)) {
            // Read the count and rows from the same MySQL snapshot.
            connection.setAutoCommit(false);
            bindFilters(count, query, year);
            long total;
            try (var rows = count.executeQuery()) {
                rows.next();
                total = rows.getLong(1);
            }
            long totalPages = (total + PAGE_SIZE - 1) / PAGE_SIZE;
            long page = Math.max(1, Math.min(requestedPage, totalPages));
            bindFilters(statement, query, year);
            statement.setInt(4, PAGE_SIZE);
            statement.setLong(5, (page - 1) * PAGE_SIZE);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    movies.add(readMovie(rows));
                }
            }
            connection.commit();
            return new MoviePage(movies, page, totalPages, total, PAGE_SIZE);
        }
    }

    Optional<Movie> find(long id) throws SQLException {
        String sql = "SELECT movie_id, title, release_year, imdb_id, tmdb_id FROM movies WHERE movie_id = ?";
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(readMovie(rows)) : Optional.empty();
            }
        }
    }

    private void bind(PreparedStatement statement, MovieInput input) throws SQLException {
        statement.setString(1, input.title());
        statement.setObject(2, input.releaseYear());
        statement.setString(3, input.imdbId());
        statement.setObject(4, input.tmdbId());
    }

    long create(MovieInput input) throws SQLException {
        String sql = "INSERT INTO movies (title, release_year, imdb_id, tmdb_id) VALUES (?, ?, ?, ?)";
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, input);
            statement.executeUpdate();
            try (var keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Missing movie ID after insert");
                }
                return keys.getLong(1);
            }
        }
    }

    boolean update(long id, MovieInput input) throws SQLException {
        String sql = "UPDATE movies SET title = ?, release_year = ?, imdb_id = ?, tmdb_id = ? WHERE movie_id = ?";
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            bind(statement, input);
            statement.setLong(5, id);
            return statement.executeUpdate() == 1;
        }
    }

    boolean delete(long id) throws SQLException {
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement("DELETE FROM movies WHERE movie_id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() == 1;
        }
    }
}
