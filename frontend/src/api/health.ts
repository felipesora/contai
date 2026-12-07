import { api } from './client';

export type Health = { status: 'UP' | 'DOWN' };

export const buscarHealth = () => api<Health>('/actuator/health');
