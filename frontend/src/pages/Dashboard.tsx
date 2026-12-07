import { StatusApi } from '@/components/StatusApi';

export function Dashboard() {
  return (
    <section className="space-y-4">
      <h1 className="text-2xl font-bold">Dashboard</h1>
      <StatusApi />
    </section>
  );
}
