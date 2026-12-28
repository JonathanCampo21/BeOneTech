// Eventos da sede (Agenda global): a sede marca no Frontline Global e eles aparecem no calendário de todas as igrejas.
(function () {
  const esc = t => String(t ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const MESES = ['janeiro', 'fevereiro', 'março', 'abril', 'maio', 'junho', 'julho', 'agosto', 'setembro', 'outubro', 'novembro', 'dezembro'];

  /** quando: um dia (2027-01-31), um mês (2027-01) ou um ano (2027). O evento vale do primeiro ao último dia. */
  const eventosEm = (eventos, quando) => eventos.filter(e => e.inicio.slice(0, quando.length) <= quando && e.fim.slice(0, quando.length) >= quando);

  /** "9 a 11 de julho"; o ano só aparece quando o evento vira o ano. */
  function periodo({ inicio, fim }) {
    const [a1, m1, d1] = inicio.split('-').map(Number), [a2, m2, d2] = fim.split('-').map(Number), ate = `${d2} de ${MESES[m2 - 1]}`;
    if (inicio === fim) return ate;
    if (a1 !== a2) return `${d1} de ${MESES[m1 - 1]} de ${a1} a ${ate} de ${a2}`;
    return m1 === m2 ? `${d1} a ${ate}` : `${d1} de ${MESES[m1 - 1]} a ${ate}`;
  }

  /** botoes(evento): só na Agenda global, para quem edita. */
  const eventosDaSedeHtml = (eventos, botoes = () => '') => `<ul class="eventos-sede">${eventos.map(e => `<li data-evento="${e.id}"><i class="fas fa-flag" aria-hidden="true"></i>
    <div><strong>${esc(e.nome)}</strong><span>${periodo(e)}</span>${e.detalhes ? `<p>${esc(e.detalhes)}</p>` : ''}</div>${botoes(e)}</li>`).join('')}</ul>`;

  /** A bandeira no dia do calendário, com o nome do evento para o leitor de tela. */
  const bandeira = doDia => doDia.length ? `<i class="fas fa-flag bandeira" role="img" aria-label="Evento da sede: ${esc(doDia.map(e => e.nome).join(', '))}"></i>` : '';

  /** Sem resposta, o calendário da igreja continua funcionando sem os eventos da sede. */
  const buscarEventosDaSede = () => fetch('/api/agenda-global', { headers: { Authorization: 'Bearer ' + localStorage.getItem('token') } })
    .then(r => r.ok ? r.json() : Promise.reject(r.status)).then(a => a.eventos).catch(x => { console.error('Agenda global', x); return []; });

  Object.assign(window, { eventosEm, periodo, eventosDaSedeHtml, bandeira, buscarEventosDaSede });

  // Início: os próximos, na seção que a tela já traz escondida
  window.document?.addEventListener('DOMContentLoaded', async () => {
    const lugar = document.querySelector('[data-eventos-sede]');
    if (!lugar) return;
    const hoje = new Date().toLocaleDateString('sv-SE'), proximos = (await buscarEventosDaSede()).filter(e => e.fim >= hoje).slice(0, 3);
    if (!proximos.length) return;
    lugar.innerHTML = eventosDaSedeHtml(proximos);
    lugar.closest('section').hidden = false;
  });
})();
