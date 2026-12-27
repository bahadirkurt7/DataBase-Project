# Owner: Bahadır Kurt
"""Test local account CRUD with disposable profiles and independent sessions."""
import secrets
from check_watchlists import client


def run():
    owner, visitor = client(), client()
    username = 'check_' + secrets.token_hex(6)
    credentials = {'username': username, 'password': secrets.token_urlsafe(16)}
    confirm = {'password': credentials['password']}
    assert owner('users/me')['demo']
    visitor('users/me', 'PUT', {'displayName': 'Test'}, 403)
    visitor('users/me', 'DELETE', confirm, 403)
    owner('users', 'POST', dict(credentials, password='short'), 400)
    owner('users', 'POST', dict(credentials, username='ml_small_9999'), 400)
    created = owner('users', 'POST', dict(credentials, displayName='İlk hesap'), 201)
    try:
        assert created['username'] == username and 'password' not in created and 'hash' not in created
        visitor('users', 'POST', credentials, 409)
        visitor('users/login', 'POST', dict(credentials, password='wrongpass'), 401)
        visitor('demo-user', 'PUT', {'username': username}, 400)
        assert visitor('users/me')['demo']
        owner('users/me', 'PUT', {'bio': 'x' * 501}, 400)
        changed = owner('users/me', 'PUT', {'displayName': '  Çağrı  ', 'bio': 'Sinemasever'})
        assert changed['displayName'] == 'Çağrı' and changed['bio'] == 'Sinemasever'
        owner('users/logout', 'POST', expected=204)
        assert owner('users/me')['demo']
        assert owner('users/login', 'POST', credentials) == changed
        assert visitor('users/login', 'POST', credentials) == changed
        owner('users/me', 'DELETE', {'password': 'wrongpass'}, 401)
        saved = owner('watchlists', 'POST', {'title': 'Profil testi'}, 201)
        try:
            owner('users/me', 'DELETE', confirm, 409)
            assert owner('users/me') == changed
            assert any(row['id'] == saved['id'] for row in owner('watchlists'))
        finally:
            owner('watchlists/' + str(saved['id']), 'DELETE', expected=204)
    finally:
        owner('users/login', 'POST', credentials)
        owner('users/me', 'DELETE', confirm, 204)
    assert owner('users/me')['demo']
    visitor('users/me', expected=401)
    owner('users/login', 'POST', credentials, 401)
    print('Account creation, profile edits, session isolation and deletion checks passed.')


if __name__ == '__main__':
    run()
