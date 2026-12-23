import { Component, type ReactNode } from 'react';
import { ehErroDeCarregamento, estaRecarregando } from '@/lib/versaoNova';
import { Carregando } from './Carregando';
import { ErroAoCarregar } from './ErroAoCarregar';

type Props = {
  children: ReactNode;
  /** Endereço da tela. Quando muda, o erro da tela anterior some. */
  tela?: string;
  aoTentarDeNovo?: () => void;
};
type Estado = { falhou: boolean; erro?: unknown };

/** Mostra um aviso no lugar da tela que falhou, que sem isto ficaria em branco. Só uma classe consegue fazer isso. */
export class ErroDeTela extends Component<Props, Estado> {
  state: Estado = { falhou: false };

  static getDerivedStateFromError(erro: unknown): Estado {
    return { falhou: true, erro };
  }

  componentDidUpdate(anterior: Props) {
    if (this.state.falhou && anterior.tela !== this.props.tela) {
      this.setState({ falhou: false, erro: undefined });
    }
  }

  render() {
    const { children, aoTentarDeNovo = () => window.location.reload() } = this.props;
    if (!this.state.falhou) return children;

    const carregamento = ehErroDeCarregamento(this.state.erro);
    // A página ainda leva um instante para recarregar: sem isto, o erro piscaria
    if (carregamento && estaRecarregando()) return <Carregando />;

    return (
      <div className="mx-auto max-w-lg p-4">
        <ErroAoCarregar
          mensagem={
            carregamento
              ? 'Não foi possível abrir esta tela. Verifique sua internet.'
              : 'Algo deu errado nesta tela.'
          }
          aoTentarDeNovo={aoTentarDeNovo}
        />
      </div>
    );
  }
}
