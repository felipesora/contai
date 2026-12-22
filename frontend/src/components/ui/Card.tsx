import type { ComponentPropsWithoutRef, ElementType } from 'react';

type Props<T extends ElementType> = { como?: T; className?: string } & Omit<
  ComponentPropsWithoutRef<T>,
  'como' | 'className'
>;

/**
 * A caixa branca das telas. `como` escolhe o elemento (`section`, `ul`, `Link`…), para o card não trocar o significado
 * do que está dentro. O espaço interno é de quem usa: uma lista encosta nas bordas, um resumo não.
 */
export function Card<T extends ElementType = 'div'>({ como, className = '', ...props }: Props<T>) {
  const Elemento: ElementType = como ?? 'div';
  return (
    <Elemento
      className={`rounded-card border border-borda bg-superficie shadow-(--sombra-card) ${className}`}
      {...props}
    />
  );
}
