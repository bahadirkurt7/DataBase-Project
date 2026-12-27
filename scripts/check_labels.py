# Owner: Bahadır Kurt
"""Exercise genres and tags with temporary rows on the local movie catalog."""
from uuid import uuid4
from check_watchlists import client


def check_genres(api, movie, key):
    data = {'name': key, 'description': 'Tür kontrolü', 'active': True, 'displayOrder': 15}
    api('genres', 'POST', {'name': '   '}, 400)
    genre = api('genres', 'POST', data, 201)['id']
    path = 'genres/' + str(genre)
    link = movie + '/genres/' + str(genre)
    try:
        api('genres', 'POST', data, 409)
        api(path, 'PUT', dict(data, displayOrder=-1), 400)
        api(link, 'PUT', expected=204)
        api(link, 'PUT', expected=204)
        assert api(movie + '/genres') == [genre]
        api(path, 'DELETE', expected=409)
        assert key in api(movie + '/community')['genres']
        assert api('movies?page=1&genre=' + key)['total'] == 1
        api(path, 'PUT', dict(data, active=False), 204)
        assert key not in api('movies/genres')
        assert api('movies?page=1&genre=' + key)['total'] == 0
        assert api(movie + '/genres') == [genre]
        api(link, 'DELETE', expected=204)
        api(link, 'PUT', expected=404)
        api(path, 'PUT', dict(data, name=key + '_new'), 204)
        assert key + '_new' in api('movies/genres')
    finally:
        if genre in api(movie + '/genres'):
            api(link, 'DELETE', expected=204)
        api(path, 'DELETE', expected=204)


def check_tags(owner, visitor, movie, key):
    path = movie + '/tags'
    mine = 'tags?movieId=' + movie.split('/')[1]
    owner(path, 'POST', {'text': '   '}, 400)
    owner(path, 'POST', {'text': 'x' * 256}, 400)
    data = {'text': key, 'isPublic': False}
    ident = owner(path, 'POST', data, 201)['id']
    tag = 'tags/' + str(ident)
    try:
        assert owner(mine)[0]['text'] == key
        assert visitor(mine) == []
        visitor(tag, 'PUT', data, 404)
        visitor(tag, 'DELETE', expected=404)
        owner(tag, 'PUT', {'text': 'Yeni ' + key, 'isPublic': True}, 204)
        updated = owner(mine)[0]
        assert updated['text'] == 'Yeni ' + key and updated['isPublic']
        assert updated['status'] == 'pending'
        assert visitor(movie + '/community')['tags'] == []
    finally:
        owner(tag, 'DELETE', expected=204)
    assert owner(mine) == []


if __name__ == '__main__':
    owner, visitor = client(), client()
    visitor('demo-user', 'PUT', {'username': 'deniz_demo'})
    unique = 'test_' + uuid4().hex
    movie = 'movies/' + str(owner('movies', 'POST', {'title': unique}, 201)['id'])
    try:
        check_genres(owner, movie, unique)
        check_tags(owner, visitor, movie, unique)
        check_tags(visitor, owner, movie, unique)
    finally:
        owner(movie, 'DELETE', expected=204)
    print('Genre CRUD, movie links, filtering, tag privacy and ownership passed.')
