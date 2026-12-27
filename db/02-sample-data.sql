-- Owner: TODO (team member responsible for this file)
-- Synthetic development records. Replace these with the MovieLens import.
INSERT INTO movies (title, release_year) VALUES
    ('A Morning in the City', 2023),
    ('The Last Train Home', 2024);

-- Demo accounts for local watchlists.
INSERT INTO users (username, display_name)
VALUES ('bahadir_demo', 'Bahadır'), ('deniz_demo', 'Deniz')
ON DUPLICATE KEY UPDATE username = username;
