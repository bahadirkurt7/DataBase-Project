# Owner: Bahadır Kurt
"""Exercise personal ratings on one temporary movie in the local demo."""
from check_watchlists import client


def verify():
    first, second = client(), client()
    second('demo-user', 'PUT', {'username': 'deniz_demo'})
    movie = first('movies', 'POST', {'title': 'Geçici puan testi'}, 201)
    path = 'movies/' + str(movie['id'])
    rating = path + '/rating'
    community = path + '/community'
    try:
        assert first(rating)['score'] is None
        for score in [None, 0, 0.1, 3.7, 5.5]:
            first(rating, 'PUT', {'score': score}, 400)
        first(rating, 'PUT', {'score': 1, 'review': 'x' * 2001}, 400)
        data = {'score': 0.5, 'review': '  Son sahne  ', 'spoilers': True}
        first(rating, 'PUT', data, 204)
        assert first(rating) == {'score': 0.5, 'review': 'Son sahne', 'spoilers': True}
        assert second(rating)['score'] is None
        second(rating, 'DELETE', expected=404)
        second(rating, 'PUT', {'score': 5}, 204)
        first(rating, 'PUT', {'score': 4, 'review': '   ', 'spoilers': True}, 204)
        first(rating, 'PUT', {'score': 4}, 204)
        assert first(rating) == {'score': 4, 'review': None, 'spoilers': False}
        assert second(rating)['score'] == 5
        summary = first(community)
        assert summary['votes'] == 2 and summary['average'] == 4.5
        first(rating, 'DELETE', expected=204)
        assert second(community)['votes'] == 1 and second(community)['average'] == 5
        second(rating, 'DELETE', expected=204)
        assert first(community)['votes'] == 0 and first(community)['average'] is None
    finally:
        for session in (first, second):
            if session(rating)['score'] is not None:
                session(rating, 'DELETE', expected=204)
        first(path, 'DELETE', expected=204)
    print('Rating validation, CRUD, session isolation and community totals passed.')


if __name__ == '__main__':
    verify()
