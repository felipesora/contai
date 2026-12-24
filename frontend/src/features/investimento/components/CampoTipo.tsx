import { useId, type ComponentProps } from 'react';
import { Campo } from '@/components/form/Campo';

const TIPOS_SUGERIDOS = ['CDB', 'LCI ou LCA', 'Tesouro', 'Fundo', 'Ações', 'Cripto'];

/** Texto livre com sugestões. */
export function CampoTipo(props: Omit<ComponentProps<typeof Campo>, 'rotulo' | 'list'>) {
  const id = useId();
  return (
    <>
      <Campo rotulo="Tipo" placeholder="Ex.: CDB, Tesouro, ações" list={id} {...props} />
      <datalist id={id}>
        {TIPOS_SUGERIDOS.map((tipo) => (
          <option key={tipo} value={tipo} />
        ))}
      </datalist>
    </>
  );
}
