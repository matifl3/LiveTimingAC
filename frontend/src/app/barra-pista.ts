import { Component, input, linkedSignal, output } from '@angular/core';

import { AutoEstado } from './estado-sala';

/** Una línea que es la vuelta, con la meta a la izquierda y cada auto en pista según su avance. */
@Component({
  selector: 'app-barra-pista',
  templateUrl: './barra-pista.html',
  styleUrl: './barra-pista.css',
})
export class BarraPista {
  readonly filas = input.required<AutoEstado[]>();
  /** El lugar del seguido; null sin ninguno. */
  readonly seguido = input<number | null>(null);
  readonly abrir = output<AutoEstado>();

  /**
   * Sin boxes ni desconectados. Van por lugar y no por posición, para que un sobrepaso no mueva el
   * botón enfocado. `salto` marca el cruce de la meta, que no se anima: retrocedería por toda la línea.
   */
  protected readonly enPista = linkedSignal<AutoEstado[], (AutoEstado & { salto: boolean })[]>({
    source: this.filas,
    computation: (filas, anterior) =>
      filas
        .filter((fila) => fila.estado === 'en_pista' && fila.spline !== null)
        .sort((a, b) => a.i - b.i)
        .map((fila) => {
          const antes = anterior?.value.find((otra) => otra.i === fila.i);
          return { ...fila, salto: !!antes && Math.abs(fila.spline! - antes.spline!) > 0.5 };
        }),
  });
}
