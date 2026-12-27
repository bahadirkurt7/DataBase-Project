// Owner: Bahadır Kurt
async function request(path, method = 'GET', data) {
    const response = await fetch('/api/' + path, {
        method,
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(data)
    });
    if (response.status === 204) return;
    const result = await response.json().catch(() => ({}));
    if (!response.ok) {
        throw new Error(result.message || (response.status === 404
            ? 'Kayıt bulunamadı.' : 'İşlem tamamlanamadı. Alanları kontrol edin.'));
    }
    return result;
}
