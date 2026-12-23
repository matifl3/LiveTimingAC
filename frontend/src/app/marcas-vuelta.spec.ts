import { auto, mostrar, sala } from './pantalla-falsa';

/** Contraste WCAG de un color `rgb(r, g, b)` contra blanco. */
function contraste(color: string): number {
  const [r, g, b] = color.match(/\d+/g)!.map((v) => {
    const c = Number(v) / 255;
    return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  });
  return 1.05 / (0.2126 * r + 0.7152 * g + 0.0722 * b + 0.05);
}

describe('marcaVioletaYVerdeConSimbolo', () => {
  const autos = [
    auto({ i: 0, posicion: 1, mejorGlobal: true }),
    auto({ i: 1, posicion: 2, mejorPersonal: true }),
  ];

  it.each([
    ['mejorGlobal en la celda Mejor', 1, '.mejor', '◆', 'rgb(123, 31, 162)'],
    ['mejorPersonal en la celda Última', 2, '.ultima', '▲', 'rgb(27, 94, 32)'],
  ])('%s', async (_caso, fila, celda, simbolo, color) => {
    const { dom } = await mostrar(sala({ autos }));

    const marca = dom.querySelector<HTMLElement>(`tbody tr:nth-child(${fila}) ${celda} .marca`)!;

    expect(marca.textContent).toContain(simbolo);
    // El tiempo no se puede perder al marcar la celda.
    expect(marca.textContent).toContain(celda === '.mejor' ? '1:22.000' : '1:23.456');
    expect(marca.style.color).toBe(color);
    expect(contraste(marca.style.color)).toBeGreaterThanOrEqual(4.5);
  });

  it('sin marca no hay color ni símbolo', async () => {
    const { dom } = await mostrar(sala({ autos: [auto()] }));

    expect(dom.querySelector('tbody .marca')).toBeNull();
    expect(dom.querySelector('tbody tr')!.textContent).not.toMatch(/[◆▲]/);
  });
});
