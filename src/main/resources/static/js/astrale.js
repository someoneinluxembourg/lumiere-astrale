// Lumière Astrale: a busca de cidades, a hora desconhecida, a impressao e o filtro da edicao.
(() => {
  'use strict';

  // ---- cidade: escolhe-se da lista; digitar de novo desfaz a escolha ----
  const cidade = document.getElementById('cidade');
  const cidadeId = document.getElementById('cidadeId');
  const lista = document.getElementById('sugestoes');
  if (cidade && cidadeId && lista) {
    let itens = [];
    let marcado = -1;
    let espera = null;
    let pedido = 0;

    const fechar = () => {
      lista.hidden = true;
      cidade.setAttribute('aria-expanded', 'false');
      marcado = -1;
    };
    const marcar = (i) => {
      marcado = i;
      [...lista.children].forEach((li, k) => li.setAttribute('aria-selected', String(k === i)));
      if (i >= 0 && lista.children[i]) lista.children[i].scrollIntoView({ block: 'nearest' });
    };
    const escolher = (i) => {
      const c = itens[i];
      if (!c) return;
      cidade.value = c.rotulo;
      cidadeId.value = c.id;
      cidade.setCustomValidity('');
      fechar();
    };
    const mostrar = (dados) => {
      itens = dados;
      lista.replaceChildren();
      if (!dados.length) {
        const li = document.createElement('li');
        li.className = 'vazio';
        li.textContent = 'Nenhuma cidade com esse nome';
        lista.append(li);
      }
      dados.forEach((c, i) => {
        const li = document.createElement('li');
        li.setAttribute('role', 'option');
        li.id = 'cid-' + c.id;
        li.textContent = c.rotulo;
        li.addEventListener('mousedown', (e) => {
          e.preventDefault();
          escolher(i);
        });
        lista.append(li);
      });
      lista.hidden = false;
      cidade.setAttribute('aria-expanded', 'true');
      marcar(dados.length ? 0 : -1);
    };

    cidade.addEventListener('input', () => {
      cidadeId.value = '';
      clearTimeout(espera);
      const q = cidade.value.trim();
      if (q.length < 2) {
        fechar();
        return;
      }
      espera = setTimeout(async () => {
        const meu = ++pedido;
        try {
          const r = await fetch('/cidades?q=' + encodeURIComponent(q), { headers: { Accept: 'application/json' } });
          if (!r.ok || meu !== pedido) return;
          mostrar(await r.json());
        } catch {
          /* sem rede: a lista so' nao aparece */
        }
      }, 180);
    });
    cidade.addEventListener('keydown', (e) => {
      if (lista.hidden) return;
      if (e.key === 'ArrowDown') {
        e.preventDefault();
        marcar(Math.min(marcado + 1, itens.length - 1));
      } else if (e.key === 'ArrowUp') {
        e.preventDefault();
        marcar(Math.max(marcado - 1, 0));
      } else if (e.key === 'Enter') {
        if (marcado >= 0) {
          e.preventDefault();
          escolher(marcado);
        }
      } else if (e.key === 'Escape') {
        fechar();
      }
    });
    cidade.addEventListener('blur', () => setTimeout(fechar, 120));

    const form = document.getElementById('formulario');
    form?.addEventListener('submit', (e) => {
      if (!cidadeId.value) {
        e.preventDefault();
        cidade.setCustomValidity('Escolha a cidade na lista.');
        cidade.reportValidity();
      }
    });
  }

  // ---- hora desconhecida ----
  const semHora = document.getElementById('semHora');
  const hora = document.getElementById('hora');
  if (semHora && hora) {
    const ajustar = () => {
      hora.disabled = semHora.checked;
      hora.required = !semHora.checked;
    };
    semHora.addEventListener('change', ajustar);
    ajustar();
  }

  // ---- imprimir ----
  document.querySelectorAll('[data-imprimir]').forEach((b) => b.addEventListener('click', () => window.print()));

  // ---- filtro da lista de textos ----
  const filtro = document.getElementById('filtro');
  if (filtro) {
    const tirar = (s) => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
    filtro.addEventListener('input', () => {
      const q = tirar(filtro.value.trim());
      document.querySelectorAll('[data-busca]').forEach((li) => {
        li.hidden = q && !tirar(li.dataset.busca).includes(q);
      });
      document.querySelectorAll('details.grupo').forEach((g) => {
        const visiveis = g.querySelectorAll('[data-busca]:not([hidden])').length;
        g.hidden = visiveis === 0;
        if (q) g.open = true;
      });
    });
  }
})();
