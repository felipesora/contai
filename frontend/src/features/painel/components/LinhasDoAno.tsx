import { useState, type KeyboardEvent } from 'react';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { Valor } from '@/components/ui/Valor';
import { Vazio } from '@/components/ui/Vazio';
import type { MesDoAno } from '@/features/painel/api/painel';
import { Bloco } from '@/features/painel/components/Bloco';
import { AreaCarregando, EsqueletoDeLinhasDoAno } from '@/features/painel/components/Esqueletos';
import { Marcador } from '@/features/painel/components/Marcador';
import { useMesesDoAno } from '@/features/painel/hooks/usePainel';
import {
  linhasDoAno,
  marcasDoEixo,
  NOME_DA_SERIE,
  pontosDaLinha,
  SERIES,
  TRACO_DA_SERIE,
  type LinhasDoAno as Linhas,
} from '@/features/painel/lib/graficos';
import { useMes } from '@/hooks/useMes';
import { mensagemErro } from '@/lib/errosApi';
import { formatarMoedaCurta } from '@/lib/formatadores';
import { formatarMes, nomeDoMesDe, type Mes } from '@/lib/mes';

/** Janeiro a dezembro do ano do mês do topo, com esse mês destacado. */
export function LinhasDoAno() {
  const { mes } = useMes();
  const ano = Number(mes.slice(0, 4));
  const meses = useMesesDoAno(ano);

  return (
    <Bloco
      id="titulo-linhas-do-ano"
      titulo={`O ano de ${ano}`}
      nota="Só o que já aconteceu"
      acao={<Legenda />}
    >
      {meses.isPending ? (
        <AreaCarregando texto="Carregando o ano…">
          <EsqueletoDeLinhasDoAno />
        </AreaCarregando>
      ) : meses.isError ? (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar o ano: ${mensagemErro(meses.error)}`}
          aoTentarDeNovo={() => meses.refetch()}
        />
      ) : (
        <Conteudo meses={meses.data} mes={mes} ano={ano} />
      )}
    </Bloco>
  );
}

function Legenda() {
  return (
    <ul aria-hidden="true" className="flex flex-wrap gap-x-4 gap-y-1 text-sm text-texto-suave">
      {SERIES.map((serie) => (
        <li key={serie} className="flex items-center gap-1.5">
          <Marcador serie={serie} />
          {NOME_DA_SERIE[serie]}
        </li>
      ))}
    </ul>
  );
}

function Conteudo({ meses, mes, ano }: { meses: MesDoAno[]; mes: Mes; ano: number }) {
  const linhas = linhasDoAno(meses);
  if (!linhas) return <Vazio>Nenhuma receita, despesa ou investimento em {ano} até agora.</Vazio>;
  return (
    <>
      {/* Ao trocar o mês do topo, o mês ativo volta a ser ele */}
      <Desenho key={mes} meses={meses} linhas={linhas} mes={mes} />
      {/* O sr-only vai na div: numa tabela ele não limita a largura, e o celular ganhava rolagem lateral */}
      <div className="sr-only">
        <table>
          <caption>Receitas, despesas e investimentos de cada mês de {ano}</caption>
          <thead>
            <tr>
              <th scope="col">Mês</th>
              {SERIES.map((serie) => (
                <th key={serie} scope="col">
                  {NOME_DA_SERIE[serie]}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {meses.slice(0, linhas.ultimoIndice + 1).map((item) => (
              <tr key={item.mes}>
                <th scope="row">{nomeDoMesDe(item.mes)}</th>
                {SERIES.map((serie) => (
                  <td key={serie}>
                    <Valor valor={item[serie] ?? '0'} neutro />
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

/**
 * Linhas em SVG esticado, que acompanha a largura da tela; os marcadores e os textos ficam em HTML por cima, nas
 * mesmas porcentagens, para não esticarem junto. Cada mês é uma coluna que responde ao mouse, ao toque e ao teclado:
 * o quadro acima do gráfico mostra os três valores do mês ativo.
 */
function Desenho({ meses, linhas, mes }: { meses: MesDoAno[]; linhas: Linhas; mes: Mes }) {
  const indiceDoTopo = meses.findIndex((item) => item.mes === mes);
  const inicial =
    indiceDoTopo >= 0 && indiceDoTopo <= linhas.ultimoIndice ? indiceDoTopo : linhas.ultimoIndice;
  const [ativo, setAtivo] = useState(inicial);
  const item = meses[ativo];

  function aoTeclar(evento: KeyboardEvent<HTMLDivElement>) {
    const destinos: Record<string, number> = {
      ArrowLeft: ativo - 1,
      ArrowRight: ativo + 1,
      Home: 0,
      End: meses.length - 1,
    };
    const destino = destinos[evento.key];
    if (destino === undefined) return;
    evento.preventDefault();
    const novo = Math.min(meses.length - 1, Math.max(0, destino));
    setAtivo(novo);
    evento.currentTarget.querySelectorAll<HTMLButtonElement>('button')[novo]?.focus();
  }

  return (
    <div className="space-y-2">
      <div aria-live="polite" className="min-h-12 rounded-xl bg-fundo px-3 py-2 text-sm">
        <p className="font-semibold first-letter:uppercase">{formatarMes(item.mes)}</p>
        {item.receitas === null ? (
          <p className="text-texto-suave">Este mês ainda não começou.</p>
        ) : (
          <dl className="flex flex-wrap gap-x-4 gap-y-1">
            {SERIES.map((serie) => (
              <div key={serie} className="flex items-center gap-1.5">
                <Marcador serie={serie} />
                <dt className="text-texto-suave">{NOME_DA_SERIE[serie]}</dt>
                <dd className="font-semibold">
                  <Valor valor={item[serie]!} neutro />
                </dd>
              </div>
            ))}
          </dl>
        )}
      </div>

      <div className="grid grid-cols-[auto_minmax(0,1fr)] gap-x-2">
        <div aria-hidden="true" className="relative h-48 w-14 sm:h-56">
          {marcasDoEixo(linhas.topo).map((valor) => (
            <span
              key={valor}
              className="absolute right-0 -translate-y-1/2 text-xs whitespace-nowrap text-texto-suave tabular-nums"
              style={{ top: `${(1 - valor / linhas.topo) * 100}%` }}
            >
              {formatarMoedaCurta(valor)}
            </span>
          ))}
        </div>

        <div className="relative h-48 sm:h-56">
          {marcasDoEixo(linhas.topo).map((valor) => (
            <div
              key={valor}
              aria-hidden="true"
              className="absolute inset-x-0 border-t border-borda"
              style={{ top: `${(1 - valor / linhas.topo) * 100}%` }}
            />
          ))}
          {indiceDoTopo >= 0 && (
            <div
              aria-hidden="true"
              className="absolute inset-y-0 rounded bg-marca-fundo"
              style={{ left: `${(indiceDoTopo / 12) * 100}%`, width: `${100 / 12}%` }}
            />
          )}
          <svg
            aria-hidden="true"
            viewBox="0 0 100 100"
            preserveAspectRatio="none"
            className="absolute inset-0 size-full overflow-visible"
          >
            {SERIES.map((serie) => (
              <polyline
                key={serie}
                points={pontosDaLinha(linhas.pontos[serie])}
                fill="none"
                strokeWidth={2}
                strokeLinejoin="round"
                vectorEffect="non-scaling-stroke"
                className={TRACO_DA_SERIE[serie]}
              />
            ))}
          </svg>
          {/* Com um mês só de dado, a linha vira um ponto: os marcadores fazem o gráfico não parecer vazio */}
          {SERIES.map((serie) =>
            linhas.pontos[serie].map(({ indice, x, y }) => (
              <Marcador
                key={`${serie}-${indice}`}
                serie={serie}
                className="absolute -translate-x-1/2 -translate-y-1/2"
                style={{ left: `${x}%`, top: `${y}%` }}
              />
            )),
          )}
          <div
            role="group"
            aria-label="Meses do ano"
            className="absolute inset-0 grid grid-cols-12"
            onKeyDown={aoTeclar}
          >
            {meses.map((m, indice) => (
              <button
                key={m.mes}
                type="button"
                aria-label={formatarMes(m.mes)}
                aria-pressed={indice === ativo}
                tabIndex={indice === ativo ? 0 : -1}
                className={`h-full ${indice === ativo ? 'border-x border-dashed border-texto-suave/40' : ''}`}
                onMouseEnter={() => setAtivo(indice)}
                onFocus={() => setAtivo(indice)}
                onClick={() => setAtivo(indice)}
              />
            ))}
          </div>
        </div>

        <div />
        <div
          aria-hidden="true"
          className="grid grid-cols-12 pt-2 text-center text-xs text-texto-suave"
        >
          {meses.map((m, indice) => {
            const nome = nomeDoMesDe(m.mes);
            const destaque = indice === indiceDoTopo ? 'font-bold text-texto' : '';
            return (
              <span key={m.mes} className={destaque}>
                {/* No celular, só a inicial: doze nomes de três letras não cabem sem sobrepor */}
                <span className="sm:hidden">{nome[0].toUpperCase()}</span>
                <span className="hidden sm:inline">{nome.slice(0, 3)}</span>
              </span>
            );
          })}
        </div>
      </div>
    </div>
  );
}
