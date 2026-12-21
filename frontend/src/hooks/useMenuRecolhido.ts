import { useState } from 'react';

const CHAVE = 'contai.menu-recolhido';

function lerDoNavegador() {
  try {
    return localStorage.getItem(CHAVE) === 'sim';
  } catch {
    return false;
  }
}

/** Se o navegador não deixar salvar, a escolha vale até recarregar. */
export function useMenuRecolhido() {
  const [recolhido, setRecolhido] = useState(lerDoNavegador);

  function alternar() {
    const novo = !recolhido;
    setRecolhido(novo);
    try {
      localStorage.setItem(CHAVE, novo ? 'sim' : 'nao');
    } catch {
      // Sem salvar, a escolha continua valendo na tela aberta
    }
  }

  return { recolhido, alternar };
}
