// Service worker do app instalado: páginas e arquivos vêm da rede e, sem internet, da última cópia salva.
// A API (/api) nunca é guardada: dados de membros ficam só no servidor.
const CACHE = 'frontline-v4';
const ACORDANDO = '/acordando.html';
const ESPERA_MS = 6000; // depois disso, uma página que não chegou é sinal de servidor dormindo

self.addEventListener('install', e => e.waitUntil(
    caches.open(CACHE).then(c => c.add(ACORDANDO)).then(() => self.skipWaiting())
));
self.addEventListener('activate', e => e.waitUntil(
    caches.keys().then(nomes => Promise.all(nomes.filter(n => n !== CACHE).map(n => caches.delete(n))))
        .then(() => self.clients.claim())
));

function daRede(req) {
    return fetch(req).then(resp => {
        if (resp.ok) { const copia = resp.clone(); caches.open(CACHE).then(c => c.put(req, copia)); }
        return resp;
    });
}

self.addEventListener('fetch', e => {
    const url = new URL(e.request.url);
    if (e.request.method !== 'GET' || url.origin !== location.origin || url.pathname.startsWith('/api/')) return;

    if (e.request.mode !== 'navigate') {
        e.respondWith(daRede(e.request).catch(() => caches.match(e.request)));
        return;
    }

    // Abrindo uma página: se o servidor não responder em ESPERA_MS, mostra a tela de "acordando",
    // que se recarrega sozinha quando ele volta
    const rede = daRede(e.request);
    const acordando = new Promise(ok => setTimeout(() => ok(caches.match(ACORDANDO)), ESPERA_MS));
    e.respondWith(
        Promise.race([rede, acordando])
            .then(resp => resp || rede)
            .catch(() => caches.match(e.request).then(salva => salva || caches.match(ACORDANDO)))
    );
});

// Avisos no celular: o servidor manda {titulo, corpo, marca}; a mesma marca substitui o aviso anterior
self.addEventListener('push', e => {
    const a = e.data ? e.data.json() : {};
    e.waitUntil(self.registration.showNotification(a.titulo || 'Frontline', {
        body: a.corpo || '', tag: a.marca || 'frontline', icon: '/img/icone-192.png', lang: 'pt-BR',
    }));
});
self.addEventListener('notificationclick', e => {
    e.notification.close();
    e.waitUntil(clients.matchAll({ type: 'window', includeUncontrolled: true }).then(async abas => {
        if (!abas.length) return clients.openWindow('/inicio.html');
        await abas[0].focus();
        return abas[0].navigate('/inicio.html').catch(() => {}); // aba que este app não controla: fica onde está
    }));
});
