// Owner: Bahadır Kurt
const feedback = document.querySelector('#feedback');
const credentials = document.querySelector('#credentials');
const edit = document.querySelector('#edit-profile');
const deletion = document.querySelector('#delete-profile');
const register = document.querySelector('#register');
const login = document.querySelector('#login');
const logout = document.querySelector('#logout');
let registering = true;

function message(text, error = false) {
    feedback.textContent = text;
    feedback.classList.toggle('alert', error);
}

function renderProfile(user) {
    document.querySelector('#profile-layout').hidden = false;
    document.querySelector('#access').hidden = !user.demo;
    document.querySelector('#demo-note').hidden = !user.demo;
    document.querySelector('#settings').hidden = user.demo;
    logout.hidden = user.demo;
    const name = user.displayName || user.username;
    document.querySelector('#name').textContent = name;
    document.querySelector('#initial').textContent = Array.from(name)[0].toLocaleUpperCase('tr-TR');
    document.querySelector('#handle').textContent = '@' + user.username;
    document.querySelector('#about').textContent = user.bio || '';
    edit.elements.displayName.value = user.displayName ?? '';
    edit.elements.bio.value = user.bio ?? '';
}

function mode(create) {
    registering = create;
    register.setAttribute('aria-pressed', String(create));
    login.setAttribute('aria-pressed', String(!create));
    document.querySelector('#registration-name').hidden = !create;
    credentials.elements.password.autocomplete = create ? 'new-password' : 'current-password';
    credentials.elements.password.value = '';
    document.querySelector('#submit-account').textContent = create ? 'Hesap oluştur' : 'Giriş yap';
    message('');
}

register.onclick = () => mode(true);
login.onclick = () => mode(false);

async function perform(operation) {
    const controls = document.querySelectorAll('main button, main input, main textarea');
    controls.forEach(control => control.disabled = true);
    message('İşlem sürüyor…');
    try {
        await operation();
    } catch (error) {
        message(error.message, true);
        feedback.scrollIntoView({block: 'nearest'});
    } finally {
        controls.forEach(control => control.disabled = false);
    }
}

credentials.onsubmit = event => {
    event.preventDefault();
    const data = Object.fromEntries(new FormData(credentials));
    if (!registering) delete data.displayName;
    perform(async () => {
        await request(registering ? 'users' : 'users/login', 'POST', data);
        location.reload();
    });
};

edit.onsubmit = event => {
    event.preventDefault();
    const data = Object.fromEntries(new FormData(edit));
    perform(async () => {
        renderProfile(await request('users/me', 'PUT', data));
        message('Profilin güncellendi.');
    });
};

logout.onclick = () => perform(async () => {
    await request('users/logout', 'POST');
    location.reload();
});

deletion.onsubmit = event => {
    event.preventDefault();
    if (!confirm('Hesabın kalıcı olarak silinecek. Devam edilsin mi?')) return;
    const password = deletion.elements.password.value;
    deletion.reset();
    perform(async () => {
        await request('users/me', 'DELETE', {password});
        location.reload();
    });
};

accountReady.then(() => request('users/me')).then(user => {
    renderProfile(user);
    message('');
}).catch(error => message(error.message, true));
