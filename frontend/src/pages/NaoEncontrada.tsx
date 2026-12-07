import { Link } from 'react-router-dom';

export function NaoEncontrada() {
  return (
    <section className="space-y-2">
      <h1 className="text-2xl font-bold">Página não encontrada</h1>
      <p className="text-slate-500">O endereço acessado não existe.</p>
      <Link to="/" className="text-emerald-700 underline">
        Voltar ao Dashboard
      </Link>
    </section>
  );
}
