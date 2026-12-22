import html from '../../index.html?raw';
import texto from '../../public/manifest.webmanifest?raw';

type Icone = { src: string; sizes: string; type: string; purpose: string };

const manifesto = JSON.parse(texto);
const icones: Icone[] = manifesto.icons;
const arquivos = import.meta.glob<string>('../../public/icones/*.png', {
  query: '?inline',
  import: 'default',
  eager: true,
});

it('o index.html aponta para o manifesto e usa a mesma descrição', () => {
  const pagina = new DOMParser().parseFromString(html, 'text/html');
  const link = pagina.querySelector('link[rel="manifest"]');
  const descricao = pagina.querySelector('meta[name="description"]');
  expect(link?.getAttribute('href')).toBe('/manifest.webmanifest');
  expect(descricao?.getAttribute('content')).toBe(manifesto.description);
});

it('abre como app, na raiz', () => {
  expect(manifesto).toMatchObject({
    id: '/',
    start_url: '/',
    scope: '/',
    name: 'ContAI',
    short_name: 'ContAI',
    lang: 'pt-BR',
    display: 'standalone',
  });
});

it('tem os ícones que o Chrome exige para instalar', () => {
  expect(icones.map((i) => `${i.sizes} ${i.purpose}`)).toEqual([
    '192x192 any',
    '512x512 any',
    '512x512 maskable',
  ]);
});

it.each(icones)('$src existe e tem o tamanho declarado', ({ src, sizes, type }) => {
  const [cabecalho, base64] = arquivos[`../../public${src}`].split(',');
  const png = Uint8Array.from(atob(base64), (letra) => letra.charCodeAt(0));
  // No PNG, a largura e a altura ficam a partir do byte 16
  const medidas = new DataView(png.buffer, 16, 8);
  expect(cabecalho).toBe(`data:${type};base64`);
  expect(`${medidas.getUint32(0)}x${medidas.getUint32(4)}`).toBe(sizes);
});
