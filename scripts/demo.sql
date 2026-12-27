-- Owner: Bahadır Kurt
-- VS Code terminalinde veya MySQL istemcisinde çalıştır. Yalnızca okuma yapar.
SET @viewer = 'bahadir_demo';
SET @query = 'Toy Story';

-- 1. Katalog: film adıyla arama, ilk sayfa.
SELECT movie_id, title, release_year
FROM movies
WHERE LOCATE(@query, title) > 0
ORDER BY title, movie_id
LIMIT 20 OFFSET 0;

-- 2. Kullanıcının listeleri ve içindeki filmler. Boş listeler de görünür.
SELECT u.username, w.watchlist_id, w.title AS list_title,
       w.is_public, m.title AS film, m.release_year
FROM users u
JOIN watchlists w ON w.user_id = u.user_id
LEFT JOIN watchlist_movies wm ON wm.watchlist_id = w.watchlist_id
LEFT JOIN movies m ON m.movie_id = wm.movie_id
WHERE u.username = @viewer AND u.is_active
ORDER BY w.created_at DESC, w.watchlist_id DESC, wm.added_at DESC, wm.movie_id DESC;

-- 3. Film sayısı: boş listede COUNT(wm.movie_id) sıfır döner.
SELECT w.watchlist_id, w.title, COUNT(wm.movie_id) AS film_count
FROM users u
JOIN watchlists w ON w.user_id = u.user_id
LEFT JOIN watchlist_movies wm ON wm.watchlist_id = w.watchlist_id
WHERE u.username = @viewer AND u.is_active
GROUP BY w.watchlist_id, w.title
ORDER BY film_count DESC, w.watchlist_id;
