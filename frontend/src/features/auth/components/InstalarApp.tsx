import { Botao } from '@/components/ui/Botao';
import { instalar, type FormaDeInstalar } from '@/lib/instalacao';

type Props = { forma: Exclude<FormaDeInstalar, 'instalado'> };

export function InstalarApp({ forma }: Props) {
  if (forma === 'botao') {
    return (
      <Botao className="sm:w-auto sm:px-6" onClick={() => void instalar()}>
        Instalar o ContAI
      </Botao>
    );
  }
  if (forma === 'iphone') {
    return (
      <ol className="list-decimal space-y-1 pl-5">
        <li>
          Toque em <strong>Compartilhar</strong>, no navegador.
        </li>
        <li>
          Escolha <strong>Adicionar à Tela de Início</strong>.
        </li>
      </ol>
    );
  }
  return (
    <p>
      Procure por <strong>Instalar</strong> ou <strong>Adicionar à tela inicial</strong> no menu do
      navegador.
    </p>
  );
}
