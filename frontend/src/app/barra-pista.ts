import { Component, computed, input, output } from '@angular/core';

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

  /** Sin boxes ni desconectados. */
  protected readonly enPista = computed(() =>
    this.filas().filter((fila) => fila.estado === 'en_pista' && fila.spline !== null),
  );
}
