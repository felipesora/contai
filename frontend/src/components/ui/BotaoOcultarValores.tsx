import { useValoresOcultos } from '@/hooks/useValoresOcultos';
import { ACAO_DA_LINHA } from '@/lib/estilos';
import { ocultarValores } from '@/lib/valoresOcultos';
import { IconeOlho, IconeOlhoRiscado } from './Icones';

export function BotaoOcultarValores() {
  const ocultos = useValoresOcultos();
  const rotulo = ocultos ? 'Mostrar valores' : 'Ocultar valores';
  return (
    <button
      type="button"
      aria-label={rotulo}
      title={rotulo}
      onClick={() => ocultarValores(!ocultos)}
      className={`${ACAO_DA_LINHA} shrink-0`}
    >
      {ocultos ? <IconeOlhoRiscado /> : <IconeOlho />}
    </button>
  );
}
