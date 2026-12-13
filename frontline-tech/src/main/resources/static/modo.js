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
  function trocarModo() {
    localStorage.setItem('modoPortal', raiz.classList.toggle('modo-escuro') ? 'escuro' : 'claro');
    mostrarModo();
  }
  document.addEventListener('DOMContentLoaded', mostrarModo);
  window.mostrarModo = mostrarModo;
})();
