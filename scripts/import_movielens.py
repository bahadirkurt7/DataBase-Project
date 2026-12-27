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


def read_csv(archive, name):
    with archive.open("ml-latest-small/" + name) as source:
        yield from csv.DictReader(io.TextIOWrapper(source, encoding="utf-8-sig"))


def records(archive, name):
    result = {}
    for row in read_csv(archive, name):
        key = int(row["movieId"])
        if key <= 0 or key in result:
            raise ValueError(f"Invalid or repeated movieId in {name}: {key}")
        result[key] = row
    return result


def literal(value):
    return f"X'{value.encode().hex()}'"


def values(archive):
    movies = records(archive, "movies.csv")
    links = records(archive, "links.csv")
    if not movies or movies.keys() != links.keys():
        raise ValueError("movies.csv and links.csv must have matching movie IDs")

    rows = []
    genres = []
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
        for name in movie["genres"].split("|"):
            if name and name != "(no genres listed)":
                genres.append(f"({key},{literal(name)})")
        # Hex literals preserve UTF-8 titles and leading zeros without SQL quoting.
        rows.append(f"({key},{literal(title)},{year},{literal(imdb)},{int(tmdb) if tmdb else 'NULL'})")
    return rows, genres, movies.keys()


def activity(archive, name, movie_ids, users):
    rows = []
    for row in read_csv(archive, name):
        user = int(row["userId"])
        movie = int(row["movieId"])
        timestamp = int(row["timestamp"])
        if user <= 0 or movie not in movie_ids or timestamp <= 0:
            raise ValueError(f"Invalid reference or timestamp in {name}")
        users.add(user)
        if name == "ratings.csv":
            value = row["rating"]
            if not re.fullmatch(r"[0-5][.][05]", value) or not 0.5 <= float(value) <= 5:
                raise ValueError(f"Invalid score: {value}")
        else:
            tag = row["tag"].strip()
            if not tag or len(tag) > 255:
                raise ValueError("Invalid tag")
            value = literal(tag)
        rows.append(f"({user},{movie},{value},{timestamp})")
    return rows


def load(path):
    users = set()
    with ZipFile(path) as archive:
        movies, genres, movie_ids = values(archive)
        ratings = activity(archive, "ratings.csv", movie_ids, users)
        tags = activity(archive, "tags.csv", movie_ids, users)

    for table in ("movies", "users"):
        column = mysql(f"""
            SELECT COUNT(*) FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = '{table}' AND column_name = 'movielens_id';
        """)
        if column == "0":
            mysql(f"ALTER TABLE {table} ADD COLUMN movielens_id BIGINT UNSIGNED UNIQUE;")

    commands = ["""
        SET time_zone = '+00:00';
        CREATE TEMPORARY TABLE source_movies (
            movielens_id BIGINT UNSIGNED PRIMARY KEY,
            title VARCHAR(255), release_year SMALLINT UNSIGNED,
            imdb_id VARCHAR(20), tmdb_id BIGINT UNSIGNED
        ) CHARACTER SET utf8mb4;
        CREATE TEMPORARY TABLE source_users (uid BIGINT UNSIGNED PRIMARY KEY);
        CREATE TEMPORARY TABLE source_genres (mid BIGINT UNSIGNED, name VARCHAR(80)) CHARACTER SET utf8mb4;
        CREATE TEMPORARY TABLE source_ratings (
            uid BIGINT UNSIGNED, mid BIGINT UNSIGNED, score DECIMAL(2,1), rated BIGINT,
            PRIMARY KEY (uid,mid)
        );
        CREATE TEMPORARY TABLE source_tags (
            uid BIGINT UNSIGNED, mid BIGINT UNSIGNED, tag VARCHAR(255), added BIGINT
        ) CHARACTER SET utf8mb4;
        START TRANSACTION;
    """]
    sources = {
        "source_movies": movies,
        "source_users": [f"({uid})" for uid in sorted(users)],
        "source_genres": genres,
        "source_ratings": ratings,
        "source_tags": tags,
    }
    for table, rows in sources.items():
        for start in range(0, len(rows), 500):
            commands.append(f"INSERT INTO {table} VALUES " + ",".join(rows[start:start+500]) + ";")
    commands.append((ROOT / "scripts/import_relations.sql").read_text(encoding="utf-8"))
    print(mysql("\n".join(commands)))


if __name__ == "__main__":
    load(Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "target/ml-latest-small.zip")
