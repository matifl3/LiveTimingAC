import { Component, computed, input, signal } from '@angular/core';

import { formatearTiempo } from './formatos';
import { Punto, armarSeries, puntoMasCercano } from './grafico';
import { TEXTOS } from './textos';
import { Vuelta } from './vueltas-sala';

export interface SerieDelGrafico {
  nombre: string;
  vueltas: Vuelta[];
}

/** Margen dentro del cuadro de 100 × 100, para que los puntos de los bordes no queden cortados. */
const MARGEN = 3;
const x = (p: Punto) => MARGEN + p.x * (100 - 2 * MARGEN);
const y = (p: Punto) => MARGEN + p.y * (100 - 2 * MARGEN);

/** El tiempo de cada vuelta que cuenta contra su número. Con más de una serie, comparten la escala. */
@Component({
  selector: 'app-grafico-ritmo',
  templateUrl: './grafico-ritmo.html',
  styleUrl: './grafico-ritmo.css',
})
export class GraficoRitmo {
  readonly series = input.required<SerieDelGrafico[]>();

  protected readonly textos = TEXTOS;
  protected readonly tiempo = formatearTiempo;
  /** La primera serie con línea continua y puntos redondos; la segunda, de trazos y cuadrados. */
  protected readonly puntas = ['round', 'square'];

  protected readonly grafico = computed(() => armarSeries(this.series().map((s) => s.vueltas)));

  protected readonly dibujo = computed(() =>
    (this.grafico()?.series ?? []).map((serie) => ({
      lineas: serie.tramos
        .filter((tramo) => tramo.length > 1)
        .map((tramo) => 'M' + tramo.map((p) => `${x(p)} ${y(p)}`).join('L')),
      // Un trazo de largo cero con punta: no se deforma al estirar el cuadro.
      puntos: serie.puntos.map((p) => `M${x(p)} ${y(p)}h0`),
    })),
  );

  /** El nombre confirma que en ese lugar sigue el mismo piloto; dos pueden llamarse igual. */
  private readonly elegido = signal<{ n: number; nombre: string; numero: number } | null>(null);

  protected readonly senalado = computed(() => {
    const elegido = this.elegido();
    if (!elegido || this.series()[elegido.n]?.nombre !== elegido.nombre) {
      return '';
    }
    const punto = this.grafico()?.series[elegido.n].puntos.find((p) => p.numero === elegido.numero);
    return punto ? this.textos.grafico.punto(elegido.nombre, punto.numero, this.tiempo(punto.tiempo)) : '';
  });

  protected senalar(evento: MouseEvent): void {
    const caja = (evento.currentTarget as Element).getBoundingClientRect();
    const puntos = (this.grafico()?.series ?? []).flatMap((serie, n) =>
      serie.puntos.map((p) => ({ ...p, x: x(p) / 100, y: y(p) / 100, n })),
    );
    const punto = puntoMasCercano(
      puntos,
      evento.clientX - caja.left,
      evento.clientY - caja.top,
      caja.width,
      caja.height,
    );
    this.elegido.set(
      punto && { n: punto.n, nombre: this.series()[punto.n].nombre, numero: punto.numero },
    );
  }
}
