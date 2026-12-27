// Owner: Bahadır Kurt
function labelButton(text, onClick, className = 'plain') {
    const button = document.createElement('button');
    button.type = 'button';
    button.className = className;
    button.textContent = text;
    button.onclick = onClick;
    return button;
}

function labelText(type, value) {
    const element = document.createElement(type);
    element.textContent = value;
    return element;
}

function tagRow(tag, refresh, status, showFilm) {
    const row = document.createElement('section');
    row.className = 'label-row';
    const detail = document.createElement('div');
    const visibility = !tag.isPublic ? 'Özel' : tag.status === 'approved' ? 'Herkese açık'
        : tag.status === 'hidden' ? 'Gizlendi' : 'Onay bekliyor';
    const movie = tag.title + (tag.year ? ' (' + tag.year + ')' : '');
    detail.append(labelText('b', tag.text), labelText('small', showFilm ? movie + ' · ' + visibility : visibility));

    async function modify(method, data) {
        row.querySelectorAll('button').forEach(button => button.disabled = true);
        status.textContent = '';
        try {
            await request('tags/' + tag.id, method, data);
            await refresh();
        } catch (error) {
            status.textContent = error.message;
        } finally {
            row.querySelectorAll('button').forEach(button => button.disabled = false);
        }
    }

    const editTag = labelButton('Düzenle', () => {
        const form = document.createElement('form');
        const input = document.createElement('input');
        input.value = tag.text;
        input.required = true;
        input.maxLength = 255;
        input.setAttribute('aria-label', 'Etiket metni');
        const visible = document.createElement('input');
        visible.type = 'checkbox';
        visible.checked = tag.isPublic;
        const label = document.createElement('label');
        label.append(visible, ' Onaydan sonra herkese açık');
        const submit = document.createElement('button');
        submit.textContent = 'Kaydet';
        const cancelEdit = labelButton('Vazgeç', () => {
            row.replaceWith(tagRow(tag, refresh, status, showFilm));
            status.textContent = '';
        });
        form.append(labelText('small', movie), input, label, cancelEdit, submit);
        form.onsubmit = event => {
            event.preventDefault();
            modify('PUT', {text: input.value, isPublic: visible.checked});
        };
        row.replaceChildren(form);
        input.focus();
    });
    const deleteTag = labelButton('Sil', () => {
        if (confirm('“' + tag.text + '” etiketi silinsin mi?')) modify('DELETE');
    }, 'danger');
    row.append(detail, editTag, deleteTag);
    return row;
}

function initClassification(id, isCurrent, reloadCommunity) {
    const own = document.querySelector('#own-labels');
    const types = document.querySelector('#film-types');
    const personal = document.querySelector('#personal-tags');
    const tagForm = document.querySelector('#tag-form');
    const notice = document.querySelector('#tag-notice');
    const links = document.querySelector('#film-options');
    const linkNotice = document.querySelector('#link-notice');
    const base = 'movies/' + id;
    own.open = types.open = false;
    personal.replaceChildren();
    links.replaceChildren();
    tagForm.reset();
    tagForm.querySelector('button').disabled = false;
    notice.textContent = linkNotice.textContent = '';

    async function displayTags() {
        notice.textContent = 'Etiketler yükleniyor…';
        try {
            const data = await request('tags?movieId=' + id);
            if (!isCurrent()) return;
            personal.replaceChildren(...data.map(tag => tagRow(tag, refreshTags, notice, false)));
            notice.textContent = data.length ? '' : 'Bu filme henüz etiket eklemedin.';
        } catch (error) {
            if (isCurrent()) notice.textContent = error.message;
        }
    }

    async function refreshTags() {
        if (isCurrent()) await Promise.all([displayTags(), reloadCommunity()]);
    }

    own.ontoggle = () => {
        if (own.open) displayTags();
    };
    tagForm.onsubmit = async event => {
        event.preventDefault();
        const button = tagForm.querySelector('button');
        button.disabled = true;
        try {
            await request(base + '/tags', 'POST', {
                text: tagForm.elements.text.value,
                isPublic: tagForm.elements.isPublic.checked
            });
            if (!isCurrent()) return;
            tagForm.reset();
            await refreshTags();
        } catch (error) {
            if (isCurrent()) notice.textContent = error.message;
        } finally {
            if (isCurrent()) button.disabled = false;
        }
    };

    types.ontoggle = async () => {
        if (!types.open) return;
        linkNotice.textContent = 'Türler yükleniyor…';
        try {
            const [genres, assigned] = await Promise.all([request('genres'), request(base + '/genres')]);
            if (!isCurrent()) return;
            links.replaceChildren();
            for (const genre of genres) {
                if (!genre.active && !assigned.includes(genre.id)) continue;
                const label = document.createElement('label');
                const box = document.createElement('input');
                box.type = 'checkbox';
                box.checked = assigned.includes(genre.id);
                box.onchange = async () => {
                    if (!box.checked && !confirm(genre.name + ' türü bu filmden kaldırılsın mı?')) {
                        box.checked = true;
                        return;
                    }
                    box.disabled = true;
                    try {
                        await request(base + '/genres/' + genre.id, box.checked ? 'PUT' : 'DELETE');
                        if (!isCurrent()) return;
                        if (!genre.active) label.remove();
                        linkNotice.textContent = genre.name + (box.checked ? ' eklendi.' : ' kaldırıldı.');
                        await reloadCommunity();
                        await loadMovies();
                    } catch (error) {
                        box.checked = !box.checked;
                        if (isCurrent()) linkNotice.textContent = error.message;
                    } finally {
                        box.disabled = false;
                    }
                };
                label.append(box, ' ' + genre.name + (genre.active ? '' : ' (pasif)'));
                links.append(label);
            }
            linkNotice.textContent = links.childElementCount ? '' : 'Seçilebilir tür yok.';
        } catch (error) {
            if (isCurrent()) linkNotice.textContent = error.message;
        }
    };
}

function initLibrary() {
    const list = document.querySelector('#label-list');
    const notice = document.querySelector('#label-status');
    const create = document.querySelector('#create-genre');
    const genreTab = document.querySelector('#genre-tab');
    const tagTab = document.querySelector('#tag-tab');
    const modal = document.querySelector('#genre-dialog');
    const form = document.querySelector('#genre-form');
    const errorText = form.querySelector('.alert');
    let generation = 0;

    function editGenre(genre) {
        document.querySelector('#genre-heading').textContent = genre ? 'Türü düzenle' : 'Yeni tür';
        form.elements.namedItem('name').value = genre?.name ?? '';
        form.elements.description.value = genre?.description ?? '';
        form.elements.displayOrder.value = genre?.displayOrder ?? 0;
        form.elements.active.checked = genre?.active ?? true;
        errorText.textContent = '';
        form.onsubmit = async event => {
            event.preventDefault();
            const data = {
                name: form.elements.namedItem('name').value,
                description: form.elements.description.value,
                displayOrder: Number(form.elements.displayOrder.value),
                active: form.elements.active.checked
            };
            const submit = form.querySelector('button:last-child');
            submit.disabled = true;
            try {
                await request(genre ? 'genres/' + genre.id : 'genres', genre ? 'PUT' : 'POST', data);
                modal.close();
                await loadLibrary(false);
            } catch (error) {
                errorText.textContent = error.message;
            } finally {
                submit.disabled = false;
            }
        };
        modal.showModal();
    }

    function genreRow(genre) {
        const row = document.createElement('section');
        row.className = 'label-row';
        const info = document.createElement('div');
        info.append(labelText('b', genre.name), labelText('small',
            genre.movieCount.toLocaleString('tr-TR') + ' film · ' + (genre.active ? 'Aktif' : 'Pasif')
            + ' · Sıra ' + genre.displayOrder));
        if (genre.description) info.append(labelText('p', genre.description));
        row.append(info, labelButton('Düzenle', () => editGenre(genre)));
        if (!genre.movieCount) {
            row.append(labelButton('Sil', async () => {
                if (!confirm('“' + genre.name + '” türü silinsin mi?')) return;
                try {
                    await request('genres/' + genre.id, 'DELETE');
                    await loadLibrary(false);
                } catch (error) {
                    notice.textContent = error.message;
                }
            }, 'danger'));
        }
        return row;
    }

    async function loadLibrary(personal) {
        const current = ++generation;
        genreTab.setAttribute('aria-pressed', String(!personal));
        tagTab.setAttribute('aria-pressed', String(personal));
        create.hidden = personal;
        list.replaceChildren();
        notice.textContent = 'Yükleniyor…';
        try {
            const rows = await request(personal ? 'tags' : 'genres');
            if (current !== generation) return;
            const summary = personal
                ? rows.length + ' etiket · Yeni etiket eklemek için katalogda film adına tıkla.'
                : rows.length + ' tür · Filme bağlı türleri silmeden pasife alabilirsin.';
            notice.textContent = summary;
            for (const item of rows) {
                list.append(personal ? tagRow(item, () => loadLibrary(true), notice, true) : genreRow(item));
            }
        } catch (error) {
            if (current === generation) notice.textContent = error.message;
        }
    }

    create.onclick = () => editGenre(null);
    document.querySelector('#dismiss-genre').onclick = () => modal.close();
    genreTab.onclick = () => loadLibrary(false);
    tagTab.onclick = () => loadLibrary(true);
    loadLibrary(false);
}

if (document.querySelector('#library')) initLibrary();
