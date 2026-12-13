// Modo claro e escuro das telas do Frontline. Carregar no <head>, para a página já abrir na cor certa.
// A escolha fica no aparelho (chave "modoPortal"); sem escolha, vale o modo do aparelho.
(function () {
  const raiz = document.documentElement, salvo = localStorage.getItem('modoPortal');
  if (salvo ? salvo === 'escuro' : matchMedia('(prefers-color-scheme: dark)').matches) raiz.classList.add('modo-escuro');

  function mostrarModo() {
    const escuro = raiz.classList.contains('modo-escuro'), nome = escuro ? 'Usar modo claro' : 'Usar modo escuro';
    document.querySelectorAll('.btn-modo').forEach(b => {
      b.innerHTML = `<i class="fas ${escuro ? 'fa-sun' : 'fa-moon'}" aria-hidden="true"></i>`;
      b.setAttribute('aria-label', nome);
      b.title = nome;
      b.onclick = trocarModo;
    });
    document.querySelector('meta[name="theme-color"]').content = getComputedStyle(raiz).getPropertyValue('--fundo').trim();
  }
  // A cor nova se espalha a partir do botão, como tinta no papel. Sem suporte no navegador, troca direto;
  // para quem reduz animações no aparelho, as duas telas só se misturam.
  let emCurso = null;
  function trocarModo(ev) {
    const trocar = () => {
      localStorage.setItem('modoPortal', raiz.classList.toggle('modo-escuro') ? 'escuro' : 'claro');
      mostrarModo();
    };
    if (!document.startViewTransition) return trocar();

    const b = ev.currentTarget.getBoundingClientRect(), x = b.left + b.width / 2, y = b.top + b.height / 2;
    const raio = Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y));
    const espalhar = !matchMedia('(prefers-reduced-motion: reduce)').matches;
    raiz.classList.add('trocando-modo');
    raiz.classList.toggle('tinta', espalhar);
    const vez = emCurso = document.startViewTransition(trocar);
    vez.ready.then(() => espalhar && raiz.animate(
      { clipPath: [`circle(0 at ${x}px ${y}px)`, `circle(${raio}px at ${x}px ${y}px)`] },
      { duration: 550, easing: 'cubic-bezier(.65,0,.35,1)', pseudoElement: '::view-transition-new(root)' }
    )).catch(() => {}); // outro toque no meio interrompe esta troca
    vez.finished.finally(() => { if (emCurso === vez) raiz.classList.remove('trocando-modo', 'tinta'); });
  }
  document.addEventListener('DOMContentLoaded', mostrarModo);
  window.mostrarModo = mostrarModo;
})();
