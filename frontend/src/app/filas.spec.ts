import { auto, mostrar, sala } from './pantalla-falsa';

describe('pantalla-sala: filas', () => {
  const autos = [
    auto({ i: 0, posicion: 1 }),
    auto({ i: 1, posicion: 2, viejo: true }),
    auto({ i: 2, posicion: 3, estado: 'desconectado', viejo: true }),
  ];
  const clases = (dom: Element) => [...dom.querySelectorAll('tbody tr')].map((f) => f.className);

  it('atenuaDesconectados', async () => {
    const { dom, texto } = await mostrar(sala({ autos }));

    expect(clases(dom).map((c) => c.includes('desconectado'))).toEqual([false, false, true]);
    expect(texto('tbody tr:nth-child(3) .estado-auto')).toEqual(['Desconectado']);
  });

  it('marcaDatoViejoSoloEnSalaActiva: activa', async () => {
    const { dom } = await mostrar(sala({ autos }));

    expect(clases(dom).map((c) => c.includes('viejo'))).toEqual([false, true, true]);
  });

  it.each(['sin_datos', 'finalizada'] as const)('en %s no marca fila por fila', async (estado) => {
    const { dom } = await mostrar(sala({ estado, sinDatosMs: 5000, autos }));

    expect(clases(dom).some((c) => c.includes('viejo'))).toBe(false);
  });
});
