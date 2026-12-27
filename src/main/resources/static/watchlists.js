// Owner: Bahadır Kurt
const picker = document.querySelector('#picker');
const listEditor = document.querySelector('#list-editor');

function action(label, handler, style = 'plain') {
    const button = document.createElement('button');
    button.type = 'button';
    button.className = style;
    button.textContent = label;
    button.onclick = handler;
    return button;
}

async function listRequest(path = '', method = 'GET', data) {
    return request('watchlists' + path, method, data);
}

async function changeList(modal, operation) {
    const alert = modal.querySelector('.alert');
    alert.textContent = '';
    const controls = modal.querySelectorAll('button, input, textarea');
    controls.forEach(control => control.disabled = true);
    modal.oncancel = event => event.preventDefault();
    try {
        await operation();
        modal.close();
    } catch (error) {
        alert.textContent = error.message;
    } finally {
        controls.forEach(control => control.disabled = false);
        modal.oncancel = null;
    }
}

async function chooseList(movie) {
    const choices = picker.querySelector('#choices');
    const quick = picker.querySelector('#quick');
    const alert = picker.querySelector('.alert');
    picker.querySelector('#chosen-movie').textContent = movie.title;
    picker.querySelector('#dismiss').onclick = () => picker.close();
    alert.textContent = '';
    quick.reset();
    choices.textContent = 'Listeler yükleniyor…';
    picker.showModal();

    function addToList(list) {
        return listRequest('/' + list.id + '/movies/' + movie.id, 'POST');
    }

    quick.onsubmit = event => {
        event.preventDefault();
        changeList(picker, async () => {
            const list = await listRequest('', 'POST', {title: quick.elements.title.value});
            try {
                await addToList(list);
            } catch (error) {
                await displayChoices();
                throw new Error('Liste oluşturuldu. Film eklenemedi. ' + error.message);
            }
            statusText.textContent = 'Film yeni listeye eklendi.';
        });
    };

    async function displayChoices() {
        const lists = await listRequest();
        if (!picker.open || picker.dataset.movie !== String(movie.id)) return;
        choices.replaceChildren();
        for (const list of lists) {
            const button = action(list.title + ' · ' + list.movieCount + ' film', () =>
                changeList(picker, async () => {
                    await addToList(list);
                    statusText.textContent = 'Film “' + list.title + '” listesine eklendi.';
                }), 'choice');
            choices.append(button);
        }
        if (!lists.length) choices.textContent = 'İlk izleme listeni oluştur.';
    }
    picker.dataset.movie = movie.id;
    try {
        await displayChoices();
    } catch {
        choices.textContent = 'Listeler alınamadı.';
    }
}

if (listEditor) {
    const modal = listEditor.closest('dialog');
    const container = document.querySelector('#lists');
    const notice = document.querySelector('#list-status');
    const mine = document.querySelector('#mine');
    const shared = document.querySelector('#shared');
    const newList = document.querySelector('#new-list');
    let showingShared = false;
    let listVersion = 0;

    function switchView(publicView) {
        showingShared = publicView;
        newList.hidden = publicView;
        mine.setAttribute('aria-pressed', String(!publicView));
        shared.setAttribute('aria-pressed', String(publicView));
        document.querySelector('h1').textContent = publicView ? 'Herkese açık listeler' : 'İzleme listelerim';
        loadLists();
    }

    mine.onclick = () => switchView(false);
    shared.onclick = () => switchView(true);

    function editList(list) {
        document.querySelector('#list-heading').textContent = list ? 'Listeyi düzenle' : 'Yeni liste';
        listEditor.elements.title.value = list?.title ?? '';
        listEditor.elements.description.value = list?.description ?? '';
        listEditor.elements.isPublic.checked = list?.isPublic ?? false;
        modal.querySelector('.alert').textContent = '';
        listEditor.onsubmit = event => {
            event.preventDefault();
            const data = {
                title: listEditor.elements.title.value,
                description: listEditor.elements.description.value,
                isPublic: listEditor.elements.isPublic.checked
            };
            changeList(modal, async () => {
                const created = await listRequest(list ? '/' + list.id : '', list ? 'PUT' : 'POST', data);
                await loadLists(list?.id ?? created.id);
            });
        };
        modal.showModal();
    }

    async function deleteList(list) {
        if (!confirm('“' + list.title + '” listesi silinsin mi? Filmler katalogda kalacak.')) return;
        try {
            await listRequest('/' + list.id, 'DELETE');
            await loadLists();
        } catch (error) {
            notice.textContent = error.message;
        }
    }

    async function showEntries(list, content) {
        content.textContent = 'Filmler yükleniyor…';
        try {
            const entries = await listRequest('/' + list.id + '/movies');
            content.replaceChildren();
            if (!entries.length) content.textContent = 'Bu listede henüz film yok.';
            for (const movie of entries) {
                const line = document.createElement('div');
                const name = document.createElement('span');
                name.textContent = movie.title + (movie.releaseYear ? ' (' + movie.releaseYear + ')' : '');
                line.append(name);
                content.append(line);
                if (showingShared) continue;
                const removeMovie = action('Listeden çıkar', async () => {
                    removeMovie.disabled = true;
                    try {
                        await listRequest('/' + list.id + '/movies/' + movie.id, 'DELETE');
                        await loadLists(list.id);
                    } catch (error) {
                        notice.textContent = error.message;
                        removeMovie.disabled = false;
                    }
                });
                line.append(removeMovie);
            }
            if (showingShared) return;
            const link = document.createElement('a');
            link.href = '/';
            link.textContent = '+ Katalogdan film ekle';
            content.append(link);
        } catch (error) {
            content.textContent = error.message;
        }
    }

    async function loadLists(selectedId) {
        const current = ++listVersion;
        container.replaceChildren();
        notice.textContent = 'Listeler yükleniyor…';
        try {
            const lists = await listRequest(showingShared ? '?shared=true' : '');
            if (current !== listVersion) return;
            notice.textContent = lists.length ? lists.length + ' liste' : showingShared
                ? 'Diğer kullanıcılar henüz liste paylaşmadı.' : 'İlk listen için “+ Yeni liste”ye tıkla.';
            for (const list of lists) {
                const section = document.createElement('section');
                const bar = document.createElement('div');
                const content = document.createElement('div');
                content.className = 'entries';
                content.hidden = true;
                const toggle = action(list.title, () => {
                    content.hidden = !content.hidden;
                    toggle.setAttribute('aria-expanded', String(!content.hidden));
                    if (!content.hidden) showEntries(list, content);
                });
                toggle.setAttribute('aria-expanded', 'false');
                const info = document.createElement('span');
                info.textContent = list.movieCount + ' film · ' + (list.isPublic ? 'Herkese açık' : 'Özel');
                bar.append(toggle, info);
                if (showingShared) {
                    info.textContent = '@' + list.owner + ' · ' + list.movieCount + ' film';
                } else {
                    bar.append(action('Düzenle', () => editList(list)),
                        action('Sil', () => deleteList(list), 'danger'));
                }
                section.append(bar);
                if (list.description) {
                    const description = document.createElement('p');
                    description.textContent = list.description;
                    section.append(description);
                }
                section.append(content);
                container.append(section);
                if (selectedId === list.id) toggle.click();
            }
        } catch (error) {
            if (current === listVersion) notice.textContent = error.message;
        }
    }

    newList.onclick = () => editList();
    document.querySelector('#close-list').onclick = () => modal.close();
    loadLists();
}
