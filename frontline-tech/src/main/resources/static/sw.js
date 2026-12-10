// Service worker do app instalado: páginas e arquivos vêm da rede e, sem internet, da última cópia salva.
// A API (/api) nunca é guardada: dados de membros ficam só no servidor.
const CACHE = 'beone-v1';

self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', e => e.waitUntil(
    caches.keys().then(nomes => Promise.all(nomes.filter(n => n !== CACHE).map(n => caches.delete(n))))
        .then(() => self.clients.claim())
));

self.addEventListener('fetch', e => {
    const url = new URL(e.request.url);
    if (e.request.method !== 'GET' || url.origin !== location.origin || url.pathname.startsWith('/api/')) return;
    e.respondWith(
        fetch(e.request).then(resp => {
            if (resp.ok) { const copia = resp.clone(); caches.open(CACHE).then(c => c.put(e.request, copia)); }
            return resp;
        }).catch(() => caches.match(e.request))
    );
});
