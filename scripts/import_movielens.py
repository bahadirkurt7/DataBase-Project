# Owner: Bahadır Kurt
"""Load MovieLens small into the project's running MySQL container."""
import csv
import io
import re
import subprocess
import sys
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]


def mysql(sql):
    command = [
        "docker", "compose", "exec", "-T", "mysql", "sh", "-c",
        'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -N -B -u "$MYSQL_USER" "$MYSQL_DATABASE"',
    ]
    return subprocess.run(command, input=sql, cwd=ROOT, text=True,
                          stdout=subprocess.PIPE, check=True).stdout.strip()


def records(archive, name):
    with archive.open("ml-latest-small/" + name) as source:
        reader = csv.DictReader(io.TextIOWrapper(source, encoding="utf-8-sig"))
        result = {}
        for row in reader:
            key = int(row["movieId"])
            if key <= 0 or key in result:
                raise ValueError(f"Invalid or repeated movieId in {name}: {key}")
            result[key] = row
        return result


def values(path):
    with ZipFile(path) as archive:
        movies = records(archive, "movies.csv")
        links = records(archive, "links.csv")
    if not movies or movies.keys() != links.keys():
        raise ValueError("movies.csv and links.csv must have matching movie IDs")

    rows = []
    for key, movie in movies.items():
        title = movie["title"].strip()
        year = "NULL"
        match = re.search(r"\((\d{4})\)$", title)
        if match:
            year = str(int(match[1]))
            title = title[:match.start()].rstrip()
        imdb = links[key]["imdbId"]
        tmdb = links[key]["tmdbId"]
        if not title or len(title) > 255 or not re.fullmatch("[0-9]{1,18}", imdb):
            raise ValueError(f"Invalid movie metadata for {key}")
        # Hex literals preserve UTF-8 titles and leading zeros without SQL quoting.
        rows.append(f"({key},X'{title.encode().hex()}',{year},X'{imdb.encode().hex()}',{int(tmdb) if tmdb else 'NULL'})")
    return rows


def load(path):
    rows = values(path)
    column = mysql("""
        SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'movies' AND column_name = 'movielens_id';
    """)
    if column == "0":
        mysql("ALTER TABLE movies ADD COLUMN movielens_id BIGINT UNSIGNED UNIQUE;")

    commands = ["""
        CREATE TEMPORARY TABLE source_movies (
            movielens_id BIGINT UNSIGNED PRIMARY KEY,
            title VARCHAR(255), release_year SMALLINT UNSIGNED,
            imdb_id VARCHAR(20), tmdb_id BIGINT UNSIGNED
        ) CHARACTER SET utf8mb4;
        START TRANSACTION;
    """]
    for start in range(0, len(rows), 500):
        commands.append("INSERT INTO source_movies VALUES " + ",".join(rows[start:start+500]) + ";")
    commands.append("""
        INSERT INTO movies (movielens_id, title, release_year, imdb_id, tmdb_id)
        SELECT s.movielens_id, s.title, s.release_year, s.imdb_id, s.tmdb_id
        FROM source_movies s LEFT JOIN movies m ON m.movielens_id = s.movielens_id
        WHERE m.movie_id IS NULL ORDER BY s.movielens_id;
        SELECT ROW_COUNT();
        COMMIT;
        SELECT COUNT(*) FROM movies JOIN source_movies USING (movielens_id);
    """)
    inserted, matched = mysql("\n".join(commands)).splitlines()
    if int(matched) != len(rows):
        raise RuntimeError("MovieLens import count mismatch")
    print(f"Inserted: {inserted}, matched: {matched}")


if __name__ == "__main__":
    load(Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "target/ml-latest-small.zip")
