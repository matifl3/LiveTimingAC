import { auto, mostrar, sala } from './pantalla-falsa';
import { TEXTOS } from './textos';

describe('pantalla-sala: tabla', () => {
  const tres = [
    auto({
      i: 2,
      posicion: 3,
      piloto: 'Carla',
      auto: null,
      gapLider: null,
      vueltasDoblado: 1,
      intervalo: null,
    }),
    auto({ i: 0, posicion: 1, piloto: 'Ana' }),
    auto({ i: 1, posicion: 2, piloto: 'Beto', estado: 'boxes', gapLider: 1234, intervalo: 1234 }),
  ];

  it('tiene las columnas de RF-3 y las filas en el orden de posicion', async () => {
    const { texto } = await mostrar(sala({ autos: tres }));

    expect(texto('thead th')).toEqual(Object.values(TEXTOS.columnas));
    expect(texto('tbody tr:nth-child(1) td')).toEqual([
      '1',
      'Ana',
      'tcr',
      '3',
      '1:23.456',
      '1:22.000',
      '1:23.000',
      '—',
      '—',
      'En pista',
    ]);
    expect(texto('tbody tr:nth-child(2) td')).toEqual([
      '2',
      'Beto',
      'tcr',
      '3',
      '1:23.456',
      '1:22.000',
      '1:23.000',
      '+1.2',
      '+1.2',
      'Boxes',
    ]);
    expect(texto('tbody tr:nth-child(3) td')).toEqual([
      '3',
      'Carla',
      '—',
      '3',
      '1:23.456',
      '1:22.000',
      '1:23.000',
      '+1 vuelta',
      '—',
      'En pista',
    ]);
  });

  it('sin autos avisa que todavía no hay pilotos', async () => {
    const { texto, dom } = await mostrar(sala({ autos: [] }));

    expect(texto('.sin-pilotos')).toEqual([TEXTOS.sinPilotos]);
    expect(dom.querySelector('table')).toBeNull();
  });

  it('vueltas, última y mejor sin dato son —', async () => {
    const { texto } = await mostrar(
      sala({ autos: [auto({ vueltas: null, ultima: null, mejor: null })] }),
    );

    expect(texto('tbody td').slice(3, 6)).toEqual(['—', '—', '—']);
  });

  it('muestra el ritmo de cada piloto, o — sin dato', async () => {
    const { texto } = await mostrar(
      sala({
        autos: [auto({ ritmo: 91500 }), auto({ i: 1, posicion: 2, piloto: 'Beto', ritmo: null })],
      }),
    );

    expect(texto('tbody .ritmo')).toEqual(['1:31.500', '—']);
  });

  it('cero vueltas se muestra como 0', async () => {
    const { texto } = await mostrar(sala({ autos: [auto({ vueltas: 0 })] }));

    expect(texto('tbody td')[3]).toBe('0');
  });
});

describe('pantalla-sala: datos de carrera', () => {
  it('muestra las ganadas y perdidas junto a la posición, y nada con 0 o sin dato', async () => {
    const autos = [3, -1, 0, null].map((cambioPosicion, i) =>
      auto({ i, posicion: i + 1, piloto: `P${i}`, cambioPosicion }),
    );

    const { texto, dom } = await mostrar(sala({ autos }));

    expect(texto('tbody .posicion')).toEqual(['1 ↑3', '2 ↓1', '3', '4']);
    expect(dom.querySelectorAll('.cambio.perdio')).toHaveLength(1);
  });

  it('avisa el posible incidente en lugar del estado', async () => {
    const autos = [auto({ incidente: true }), auto({ i: 1, posicion: 2, piloto: 'Beto' })];
    const { texto, dom } = await mostrar(sala({ autos }));

    expect(texto('tbody .estado-auto')).toEqual([TEXTOS.incidente, TEXTOS.estadosAuto.en_pista]);
    expect(texto('tbody .incidente')).toEqual([TEXTOS.incidente]);
    expect(dom.querySelectorAll('.incidente')).toHaveLength(1);
    expect(TEXTOS.incidente).toBe('⚠ posible incidente');
  });
});
