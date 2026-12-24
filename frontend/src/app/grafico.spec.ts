import { armarGrafico, puntoMasCercano } from './grafico';
import { Vuelta } from './vueltas-sala';

const vuelta = (numero: number, tiempo: number | null = 90000, cuenta = true): Vuelta => ({
  numero,
  tiempo,
  boxes: false,
  cuenta,
});

describe('grafico', () => {
  it('sin vueltas que cuenten no hay gráfico', () => {
    expect(armarGrafico([[]])).toBeNull();
    expect(armarGrafico([[vuelta(1, null, false), vuelta(2, 90000, false)]])).toBeNull();
  });

  it('con una sola vuelta el punto va al centro', () => {
    const grafico = armarGrafico([[vuelta(5)]])!;

    expect(grafico.series[0].puntos).toEqual([{ numero: 5, tiempo: 90000, x: 0.5, y: 0.5 }]);
    expect(grafico.series[0].tramos.length).toBe(1);
  });

  it('reparte por número de vuelta y deja los tiempos más lentos arriba', () => {
    const grafico = armarGrafico([[vuelta(1, 92000), vuelta(2, 90000), vuelta(3, 91000)]])!;

    expect(grafico.series[0].puntos.map((p) => [p.x, p.y])).toEqual([
      [0, 0],
      [0.5, 1],
      [1, 0.5],
    ]);
    expect([grafico.minimo, grafico.maximo, grafico.primera, grafico.ultima]).toEqual([
      90000, 92000, 1, 3,
    ]);
  });

  it('corta la línea donde falta una vuelta', () => {
    const grafico = armarGrafico([
      [vuelta(1), vuelta(2), vuelta(3, 90000, false), vuelta(4), vuelta(6)],
    ])!;

    expect(grafico.series[0].tramos.map((t) => t.map((p) => p.numero))).toEqual([[1, 2], [4], [6]]);
  });

  it('las dos series comparten la escala', () => {
    const grafico = armarGrafico([[vuelta(1, 90000)], [vuelta(3, 94000)]])!;

    expect(grafico.series.map((s) => [s.puntos[0].x, s.puntos[0].y])).toEqual([
      [0, 1],
      [1, 0],
    ]);
  });

  it('una serie sin vueltas queda vacía y no afecta a la otra', () => {
    const grafico = armarGrafico([[vuelta(1)], []])!;

    expect(grafico.series[1]).toEqual({ puntos: [], tramos: [] });
  });

  it('200 vueltas entran en el ancho', () => {
    const grafico = armarGrafico([Array.from({ length: 200 }, (_, n) => vuelta(n + 1))])!;

    const xs = grafico.series[0].puntos.map((p) => p.x);
    expect([xs.length, Math.min(...xs), Math.max(...xs)]).toEqual([200, 0, 1]);
  });

  it('busca el punto más cercano midiendo en píxeles', () => {
    const puntos = armarGrafico([[vuelta(1, 90000), vuelta(2, 92000)]])!.series[0].puntos;

    // En un gráfico muy ancho manda la distancia horizontal; en uno muy alto, la vertical.
    expect(puntoMasCercano(puntos, 100, 0, 1000, 10)!.numero).toBe(1);
    expect(puntoMasCercano(puntos, 0, 100, 10, 1000)!.numero).toBe(2);
    expect(puntoMasCercano([], 0, 0, 10, 10)).toBeNull();
  });
});
