import { Vuelta } from './vueltas-sala';

/** Las posiciones van de 0 a 1; y = 0 es arriba, donde queda el tiempo más lento. */
export interface Punto {
  numero: number;
  tiempo: number;
  x: number;
  y: number;
}

export interface Serie {
  puntos: Punto[];
  /** Los puntos de vueltas seguidas: la línea se corta donde falta una. */
  tramos: Punto[][];
}

export interface Grafico {
  series: Serie[];
  minimo: number;
  maximo: number;
  primera: number;
  ultima: number;
}

/** Solo las vueltas que cuentan, con la misma escala para todas las series; null si no hay ninguna. */
export function armarGrafico(series: Vuelta[][]): Grafico | null {
  const validas = series.map((vueltas) => vueltas.filter((v) => v.cuenta && v.tiempo !== null));
  const todas = validas.flat();
  if (!todas.length) {
    return null;
  }
  const tiempos = todas.map((v) => v.tiempo!);
  const numeros = todas.map((v) => v.numero);
  const [minimo, maximo] = [Math.min(...tiempos), Math.max(...tiempos)];
  const [primera, ultima] = [Math.min(...numeros), Math.max(...numeros)];
  // Sin rango, al centro.
  const lugar = (valor: number, desde: number, hasta: number) =>
    hasta === desde ? 0.5 : (valor - desde) / (hasta - desde);

  return {
    minimo,
    maximo,
    primera,
    ultima,
    series: validas.map((vueltas) => {
      const puntos = vueltas.map((v) => ({
        numero: v.numero,
        tiempo: v.tiempo!,
        x: lugar(v.numero, primera, ultima),
        y: 1 - lugar(v.tiempo!, minimo, maximo),
      }));
      const tramos: Punto[][] = [];
      for (const punto of puntos) {
        const tramo = tramos.at(-1);
        if (tramo && tramo.at(-1)!.numero === punto.numero - 1) {
          tramo.push(punto);
        } else {
          tramos.push([punto]);
        }
      }
      return { puntos, tramos };
    }),
  };
}

/** El punto más cercano a (x, y), en píxeles dentro de un gráfico de ese tamaño. */
export function puntoMasCercano<P extends Punto>(
  puntos: P[],
  x: number,
  y: number,
  ancho: number,
  alto: number,
): P | null {
  const distancia = (p: P) => Math.hypot(p.x * ancho - x, p.y * alto - y);
  return puntos.reduce<P | null>(
    (mejor, punto) => (!mejor || distancia(punto) < distancia(mejor) ? punto : mejor),
    null,
  );
}
