// Owner: Bahadır Kurt
async function request(path, method = 'GET', data) {
    const headers = { 'Content-Type': 'application/json' };
    if (path === 'users/me' || path.startsWith('watchlists') || path.startsWith('tags') || path.endsWith('/tags') || path.endsWith('/rating')) {
        await accountReady;
        if (!displayedUser) throw new Error('Hesap bilgisi alınamadı. Sayfayı yenileyin.');
        headers['X-Demo-User'] = displayedUser;
    }
    const response = await fetch('/api/' + path, {
        method,
        headers,
        body: JSON.stringify(data)
    });
    if (response.status === 204) return;
    if (response.status === 401) {
        if (path === 'users/login') throw new Error('Kullanıcı adı veya şifre hatalı.');
        if (method === 'DELETE' && path === 'users/me') throw new Error('Şifre doğrulanamadı.');
        throw new Error('Oturum sona erdi. Sayfayı yenileyin.');
    }
    if (response.status === 409 && headers['X-Demo-User']) {
        const state = await request('demo-user');
        if (state.username !== displayedUser) {
            location.reload();
            throw new Error('Hesap değişti. Sayfa yenileniyor.');
        }
    }
    const result = await response.json().catch(() => ({}));
    if (!response.ok) {
        throw new Error(result.message || (response.status === 404
            ? 'Kayıt bulunamadı.' : 'İşlem tamamlanamadı. Alanları kontrol edin.'));
    }
    return result;
}

const account = document.querySelector('#demo-user');
let displayedUser;

async function initDemoUser() {
    try {
        const state = await request('demo-user');
        displayedUser = state.username;
        account.replaceChildren(...state.accounts.map(name => new Option('@' + name, name)));
        if (!state.accounts.includes(displayedUser)) {
            const badge = document.createElement('a');
            badge.href = '/profile.html';
            badge.className = 'demo-user';
            badge.textContent = '@' + displayedUser;
            account.closest('label').replaceWith(badge);
        } else {
            account.value = displayedUser;
            account.disabled = false;
        }
    } catch {
        account.options[0].text = 'Hesap alınamadı';
    }
}

account.onchange = async () => {
    account.disabled = true;
    try {
        await request('demo-user', 'PUT', {username: account.value});
        location.reload();
    } catch (error) {
        account.value = displayedUser;
        account.disabled = false;
        alert('Örnek hesap değiştirilemedi. ' + error.message);
    }
};

window.addEventListener('pageshow', event => {
    if (event.persisted) location.reload();
});
const accountReady = initDemoUser();
