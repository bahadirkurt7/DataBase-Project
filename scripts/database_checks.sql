-- Owner: Bahadır Kurt
-- Run against the selected MovieLens database. All checks are read-only.
-- 1. Exact counts, including empty tables. InnoDB metadata counts can be estimates.
SELECT 'movies' AS table_name, COUNT(*) AS row_count FROM movies
UNION ALL SELECT 'users', COUNT(*) FROM users
UNION ALL SELECT 'ratings', COUNT(*) FROM ratings
UNION ALL SELECT 'genres', COUNT(*) FROM genres
UNION ALL SELECT 'tags', COUNT(*) FROM tags
UNION ALL SELECT 'watchlists', COUNT(*) FROM watchlists
UNION ALL SELECT 'movie_genres', COUNT(*) FROM movie_genres
UNION ALL SELECT 'watchlist_movies', COUNT(*) FROM watchlist_movies;

-- 2. Conservative count: exclude indexed columns, show timestamps separately.
SELECT table_name, COUNT(*) AS non_indexed,
       SUM(data_type NOT IN ('timestamp', 'datetime')) AS without_timestamps,
       GROUP_CONCAT(CONCAT(column_name, ' ', column_type) ORDER BY ordinal_position SEPARATOR ', ') AS columns_used
FROM information_schema.columns
WHERE table_schema = DATABASE() AND column_key = ''
  AND table_name IN ('movies', 'users', 'ratings', 'genres', 'tags', 'watchlists')
GROUP BY table_name ORDER BY table_name;

-- 3. Primary and foreign keys for the ER diagram.
SELECT table_name, column_name, IF(constraint_name = 'PRIMARY', 'PK', 'FK') AS key_type,
       referenced_table_name, referenced_column_name
FROM information_schema.key_column_usage
WHERE table_schema = DATABASE() AND (constraint_name = 'PRIMARY' OR referenced_table_name IS NOT NULL)
ORDER BY table_name, constraint_name, ordinal_position;
