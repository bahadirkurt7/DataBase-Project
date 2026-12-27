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
const pagination = document.querySelector('#pagination');
const previous = document.querySelector('#previous');
const next = document.querySelector('#next');
let page = 1;
let filters = new URLSearchParams();

const community = document.querySelector('#community');
const score = document.querySelector('#score');
let detailRequest = 0;

function showLabels(container, label, values) {
    container.replaceChildren();
    if (!values.length) return;
    const heading = document.createElement('b');
    heading.textContent = label;
    container.append(heading);
    for (const value of values) {
        const chip = document.createElement('span');
        chip.textContent = value;
        container.append(chip);
    }
}

async function loadCommunity(id, current) {
    score.textContent = 'Puan ve tür bilgileri yükleniyor…';
    document.querySelector('#genres').replaceChildren();
    document.querySelector('#tags').replaceChildren();
    try {
        const data = await request('movies/' + id + '/community');
        if (current !== detailRequest) return;
        score.textContent = data.votes
            ? data.average.toLocaleString('tr-TR', {minimumFractionDigits: 2}) + ' / 5 · '
                + data.votes.toLocaleString('tr-TR') + ' oy'
            : 'Henüz puan verilmedi.';
        showLabels(document.querySelector('#genres'), 'Türler', data.genres);
        showLabels(document.querySelector('#tags'), 'Etiketler', data.tags);
    } catch {
        if (current === detailRequest) score.textContent = 'Puan, tür ve etiket bilgileri alınamadı.';
    }
}

function showMovie(movie, readOnly) {
    community.hidden = !readOnly;
    const current = ++detailRequest;
    if (readOnly) loadCommunity(movie.id, current);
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

async function loadMovies(targetPage = page) {
    pagination.hidden = true;
    const params = new URLSearchParams(filters);
    params.set('page', targetPage);
    const current = ++requestNumber;
    statusText.textContent = 'Filmler yükleniyor…';
    results.replaceChildren();
    try {
        const {items, total, totalPages, pageSize, page: actualPage} = await request('movies?' + params);
        if (current !== requestNumber) return;
        for (const movie of items) {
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
        page = actualPage;
        const start = (page - 1) * pageSize + 1;
        statusText.textContent = total ? `${total.toLocaleString('tr-TR')} film · ${start}–${start + items.length - 1} arası gösteriliyor` : 'Film bulunamadı.';
        previous.disabled = page === 1;
        next.disabled = page >= totalPages;
        document.querySelector('#page-number').textContent = `Sayfa ${page} / ${totalPages}`;
        pagination.hidden = totalPages <= 1;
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
function applySearch() {
    filters = new URLSearchParams(new FormData(search));
    loadMovies(1);
}

async function goToPage(target) {
    await loadMovies(target);
    search.scrollIntoView({block: 'start'});
}

previous.onclick = () => goToPage(page - 1);
next.onclick = () => goToPage(page + 1);
search.onsubmit = event => {
    event.preventDefault();
    applySearch();
};
search.onreset = () => setTimeout(applySearch);
search.elements.q.onsearch = applySearch;
search.elements.genre.onchange = () => search.requestSubmit();
request('movies/genres').then(names => {
    for (const name of names) search.elements.genre.add(new Option(name, name));
}).catch(() => {
    search.elements.genre.disabled = true;
    search.elements.genre.options[0].text = 'Türler alınamadı';
});
applySearch();
