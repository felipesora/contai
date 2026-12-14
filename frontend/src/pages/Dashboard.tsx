import { StatusApi } from '@/components/StatusApi';
import { TituloPagina } from '@/components/ui/TituloPagina';

export function Dashboard() {
  return (
    <section className="space-y-4">
      <TituloPagina titulo="Dashboard" />
      <h1 className="text-2xl font-bold">Dashboard</h1>
      <StatusApi />
    </section>
  );
}
