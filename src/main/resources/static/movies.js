// Owner: Bahadır Kurt
const search = document.querySelector('#search');
const results = document.querySelector('#results');
const statusText = document.querySelector('#status');
const dialog = document.querySelector('dialog');
const editor = document.querySelector('#editor');
const fields = editor.querySelector('fieldset');
const errorText = document.querySelector('#error');
const save = document.querySelector('#save');
const remove = document.querySelector('#delete');
let movieId;
let requestNumber = 0;

function showMovie(movie, readOnly) {
    movieId = movie?.id;
    document.querySelector('#heading').textContent = readOnly
        ? 'Film detayları' : movie ? 'Filmi düzenle' : 'Film ekle';
    fields.disabled = readOnly;
    for (const input of fields.querySelectorAll('input')) {
        input.value = movie?.[input.name] ?? '';
    }
    remove.hidden = !movie || readOnly;
    save.hidden = readOnly;
    errorText.textContent = '';
    dialog.showModal();
}

async function loadMovies() {
    const current = ++requestNumber;
    statusText.textContent = 'Filmler yükleniyor…';
    results.replaceChildren();
    try {
        const rows = await request('movies?' + new URLSearchParams(new FormData(search)));
        if (current !== requestNumber) return;
        for (const movie of rows) {
            const row = results.insertRow();
            const title = document.createElement('button');
            title.className = 'plain';
            title.textContent = movie.title;
            title.onclick = () => showMovie(movie, true);
            row.insertCell().append(title);
            row.insertCell().textContent = movie.releaseYear ?? '—';
            const edit = document.createElement('button');
            edit.textContent = 'Düzenle';
            edit.className = 'plain';
            edit.onclick = () => showMovie(movie, false);
            const addToList = document.createElement('button');
            addToList.className = 'plain';
            addToList.textContent = '+ Listeye ekle';
            addToList.onclick = () => chooseList(movie);
            row.insertCell().append(addToList, edit);
        }
        statusText.textContent = rows.length === 100 ? 'İlk 100 film gösteriliyor.'
            : rows.length ? rows.length + ' film' : 'Film bulunamadı.';
    } catch {
        if (current === requestNumber) statusText.textContent = 'Film listesi alınamadı. MySQL bağlantısını kontrol edin.';
    }
}

async function submitChange(method, data) {
    save.disabled = remove.disabled = true;
    document.querySelector('#cancel').disabled = true;
    try {
        await request(movieId ? 'movies/' + movieId : 'movies', method, data);
        dialog.close();
        await loadMovies();
    } catch (error) {
        errorText.textContent = error.message;
    } finally {
        save.disabled = remove.disabled = false;
        document.querySelector('#cancel').disabled = false;
    }
}

editor.onsubmit = event => {
    event.preventDefault();
    const data = Object.fromEntries(new FormData(editor));
    data.releaseYear = data.releaseYear ? Number(data.releaseYear) : null;
    data.tmdbId = data.tmdbId ? Number(data.tmdbId) : null;
    submitChange(movieId ? 'PUT' : 'POST', data);
};
remove.onclick = () => {
    if (confirm('Bu filmi silmek istediğine emin misin?')) submitChange('DELETE');
};
dialog.oncancel = event => {
    if (save.disabled) event.preventDefault();
};
document.querySelector('#cancel').onclick = () => dialog.close();
document.querySelector('#add').onclick = () => showMovie(null, false);
search.onsubmit = event => {
    event.preventDefault();
    loadMovies();
};
search.onreset = () => setTimeout(loadMovies);
search.elements.q.onsearch = loadMovies;
loadMovies();
