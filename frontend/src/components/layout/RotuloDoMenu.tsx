type Props = { recolhido: boolean; children: string };

/**
 * O nome de um item do menu lateral. Recolhido, vira uma dica ao lado do ícone, ao passar o mouse ou focar pelo
 * teclado; o texto continua no item, então o leitor de tela sempre ouve o nome. O item precisa da classe `group/item`.
 * `fixed` sem `top` fica na altura do item e não é cortado pela rolagem do menu, mas ignora quanto ele rolou: o
 * MenuLateral informa isso em `--rolagem`.
 */
export function RotuloDoMenu({ recolhido, children }: Props) {
  if (!recolhido) return <span className="truncate">{children}</span>;
  return (
    <span className="pointer-events-none fixed left-20 z-50 -translate-y-(--rolagem,0px) rounded-lg bg-texto px-2.5 py-1.5 text-sm font-medium whitespace-nowrap text-fundo opacity-0 group-hover/item:opacity-100 group-focus-visible/item:opacity-100">
      {children}
    </span>
  );
}
