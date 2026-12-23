import { mostrar, sala } from './pantalla-falsa';
import { TEXTOS } from './textos';

describe('pantalla-sala: cabecera', () => {
  it('muestra pista, layout, tipo y estado de una sala activa', async () => {
    const { texto } = await mostrar(sala());

    expect(texto('header .pista')).toEqual(['monza']);
    expect(texto('header .layout')).toEqual(['gp']);
    expect(texto('header .tipo')).toEqual(['Carrera']);
    expect(texto('header .estado')).toEqual([TEXTOS.activa]);
  });

  it('sin datos muestra hace cuántos segundos enteros', async () => {
    const { texto } = await mostrar(sala({ estado: 'sin_datos', sinDatosMs: 4900 }));

    expect(texto('header .estado')).toEqual(['sin datos hace 4 s']);
  });

  it('finalizada no muestra hace cuánto', async () => {
    const { texto } = await mostrar(sala({ estado: 'finalizada', sinDatosMs: 130_000 }));

    expect(texto('header .estado')).toEqual([TEXTOS.finalizada]);
  });

  it.each([
    [-1, '—'],
    [0, 'Práctica'],
    [1, 'Qualy'],
    [2, 'Carrera'],
  ])('el tipo %i es %s', async (tipo, nombre) => {
    const { texto } = await mostrar(sala({ tipo }));

    expect(texto('header .tipo')).toEqual([nombre]);
  });

  it.each([null, ''])('con pista %o y sin layout muestra — y omite el layout', async (pista) => {
    const { texto } = await mostrar(sala({ pista, layout: '' }));

    expect(texto('header .pista')).toEqual([TEXTOS.sinDato]);
    expect(texto('header .layout')).toEqual([]);
  });
});
