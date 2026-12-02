# ContAI — Frontend

SPA em React + TypeScript com Vite (ADR 0004).

## Como rodar

Pré-requisitos: Node 20+ e o backend rodando em `http://localhost:8080`.

```bash
npm install
npm run dev     # http://localhost:5173
```

O proxy do Vite encaminha `/api` e `/q` para o backend, então não há CORS em desenvolvimento.

## Scripts

| Script           | O que faz                          |
| ---------------- | ---------------------------------- |
| `npm run dev`    | Servidor de desenvolvimento (HMR)  |
| `npm run lint`   | ESLint                             |
| `npm run format` | Prettier em todos os arquivos      |
| `npm test`       | Testes com Vitest (execução única) |
| `npm run build`  | Checagem de tipos + build estático |

## Bibliotecas

- **React Router**: rotas.
- **TanStack Query**: requisições e cache.
- **React Hook Form + Zod**: formulários e validação.
- **Vitest + Testing Library**: testes.

### UI: Tailwind CSS

Escolhemos Tailwind em vez de MUI porque:

- gera CSS mínimo, com bundle menor;
- dá liberdade de visual, sem a cara de Material Design;
- nos faz aprender CSS de verdade, que é um dos objetivos do projeto.

O custo é construir os próprios componentes (botão, modal, tabela).

## Estrutura

```
src/
  pages/       telas (uma por rota)
  components/  componentes reutilizáveis
  api/         chamadas ao backend
  hooks/       hooks próprios
  lib/         utilitários e configuração (queryClient)
```

Imports usam o alias `@/` para `src/` (ex.: `@/lib/queryClient`).
