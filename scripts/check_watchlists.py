# Owner: Bahadır Kurt
"""Check two local sessions without changing existing watchlists."""
import json
from http.cookiejar import CookieJar
from urllib.error import HTTPError
from urllib.request import HTTPCookieProcessor, Request, build_opener

API = "http://127.0.0.1:8080/api/"


def client():
    opener = build_opener(HTTPCookieProcessor(CookieJar()))

    def call(path, method="GET", data=None, expected=200):
        body = json.dumps(data).encode() if data is not None else None
        request = Request(API + path, data=body, method=method, headers={"Content-Type": "application/json"})
        try:
            response = opener.open(request, timeout=10)
        except HTTPError as error:
            response = error
        with response:
            if response.status != expected:
                raise AssertionError(f"{method} {path}: expected {expected}, got {response.status}")
            if response.status != 204 and expected < 400:
                return json.load(response)

    return call


def check(owner, visitor, movie, other):
    owner("watchlists", "POST", {"title": "   "}, 400)
    created = owner("watchlists", "POST", {"title": "Geçici test"}, 201)
    path = "watchlists/" + str(created["id"])
    entries = path + "/movies"
    first = entries + "/" + str(movie["id"])
    second = entries + "/" + str(other["id"])
    try:
        assert owner(entries) == []
        owner(first, "POST", expected=204)
        owner(first, "POST", expected=409)
        owner("movies/" + str(movie["id"]), "DELETE", expected=409)
        for public in (False, True, False):
            owner(path, "PUT", {"title": "Görünürlük testi", "isPublic": public}, 204)
            assert all(row["id"] != created["id"] for row in visitor("watchlists"))
            shared = [row for row in visitor("watchlists?shared=true") if row["id"] == created["id"]]
            assert len(shared) == int(public)
            if public:
                assert shared[0]["owner"] == owner("demo-user")["username"]
                assert visitor(entries) == owner(entries)
            else:
                visitor(entries, expected=404)
            print(owner("demo-user")["username"], "public" if public else "private",
                  "visitor read:", 200 if public else 404)
            visitor(path, "PUT", {"title": "İzinsiz"}, 404)
            visitor(path, "DELETE", expected=404)
            visitor(first, "DELETE", expected=404)
            visitor(second, "POST", expected=404)
            assert [item["id"] for item in owner(entries)] == [movie["id"]]
        owner(first, "DELETE", expected=204)
        assert owner(entries) == []
    finally:
        owner(path, "DELETE", expected=204)


if __name__ == "__main__":
    first, second = client(), client()
    second("demo-user", "PUT", {"username": "deniz_demo"})
    second("demo-user", "PUT", {"username": "ml_small_1"}, 400)
    assert first("demo-user")["username"] == "bahadir_demo"
    assert second("demo-user")["username"] == "deniz_demo"
    other = first("movies")[0]
    first("movies", "POST", {"title": "Film testi", "releaseYear": 99}, 400)
    movie = first("movies", "POST", {"title": "Geçici demo filmi", "releaseYear": 2023}, 201)
    film_path = "movies/" + str(movie["id"])
    try:
        edited = first(film_path, "PUT", {"title": "Güncellenmiş demo filmi", "releaseYear": 2024})
        assert first(film_path) == edited
        assert edited["releaseYear"] == 2024 and edited["title"] == "Güncellenmiş demo filmi"
        check(first, second, edited, other)
        check(second, first, edited, other)
    finally:
        first(film_path, "DELETE", expected=204)
    first(film_path, expected=404)
    print("Both sessions passed visibility, ownership and membership checks.")
