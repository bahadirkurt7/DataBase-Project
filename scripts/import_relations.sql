-- Owner: Bahadır Kurt
-- Staging tables and transaction are created by import_movielens.py.
INSERT INTO movies (movielens_id, title, release_year, imdb_id, tmdb_id)
SELECT s.movielens_id, s.title, s.release_year, s.imdb_id, s.tmdb_id
FROM source_movies s LEFT JOIN movies m ON m.movielens_id = s.movielens_id
WHERE m.movie_id IS NULL ORDER BY s.movielens_id;
SELECT 'movies', ROW_COUNT();

INSERT INTO users (movielens_id, username, display_name)
SELECT s.uid, CONCAT('ml_small_', s.uid), CONCAT('MovieLens ', s.uid)
FROM source_users s LEFT JOIN users u ON u.movielens_id = s.uid
WHERE u.user_id IS NULL ORDER BY s.uid;
SELECT 'users', ROW_COUNT();

INSERT INTO genres (name)
SELECT DISTINCT s.name FROM source_genres s LEFT JOIN genres g ON g.name = s.name
WHERE g.genre_id IS NULL ORDER BY s.name;
SELECT 'genres', ROW_COUNT();

INSERT INTO movie_genres (movie_id, genre_id)
SELECT m.movie_id, g.genre_id FROM source_genres s
JOIN movies m ON m.movielens_id = s.mid
JOIN genres g ON g.name = s.name
LEFT JOIN movie_genres mg ON mg.movie_id = m.movie_id AND mg.genre_id = g.genre_id
WHERE mg.movie_id IS NULL;
SELECT 'movie_genres', ROW_COUNT();

INSERT INTO ratings (user_id, movie_id, score, rated_at)
SELECT u.user_id, m.movie_id, s.score, FROM_UNIXTIME(s.rated)
FROM source_ratings s
JOIN users u ON u.movielens_id = s.uid
JOIN movies m ON m.movielens_id = s.mid
LEFT JOIN ratings r ON r.user_id = u.user_id AND r.movie_id = m.movie_id
WHERE r.movie_id IS NULL;
SELECT 'ratings', ROW_COUNT();

INSERT INTO tags (user_id, movie_id, tag_text, created_at, moderation_status)
SELECT u.user_id, m.movie_id, s.tag, FROM_UNIXTIME(s.added), 'approved'
FROM source_tags s
JOIN users u ON u.movielens_id = s.uid
JOIN movies m ON m.movielens_id = s.mid
WHERE NOT EXISTS (
    SELECT 1 FROM tags t WHERE t.movie_id = m.movie_id AND t.user_id = u.user_id
    AND t.created_at = FROM_UNIXTIME(s.added) AND BINARY t.tag_text = BINARY s.tag
);
SELECT 'tags', ROW_COUNT();
COMMIT;
