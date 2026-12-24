import { Component, computed, effect, inject, input, output, untracked } from '@angular/core';

import { AutoEstado } from './estado-sala';
import { formatearTiempo } from './formatos';
import { GraficoRitmo } from './grafico-ritmo';
import { ServicioVueltas } from './servicio-vueltas';
import { TEXTOS } from './textos';

/** El detalle de un piloto: su mediana de referencia y sus vueltas, de la más nueva a la más vieja. */
@Component({
  selector: 'app-panel-piloto',
  imports: [GraficoRitmo],
  providers: [ServicioVueltas],
  templateUrl: './panel-piloto.html',
  styleUrl: './panel-piloto.css',
})
export class PanelPiloto {
  readonly codigo = input.required<string>();
  /** La fila de la tabla que se está mirando. */
  readonly fila = input.required<AutoEstado>();
  readonly cerrar = output<void>();

  protected readonly servicio = inject(ServicioVueltas);
  protected readonly textos = TEXTOS;
  protected readonly tiempo = formatearTiempo;

  /** Sin entrada en la respuesta, el auto no tiene vueltas guardadas. */
  private readonly historial = computed(() =>
    this.servicio.datos()?.autos.find((auto) => auto.i === this.fila().i),
  );
  protected readonly mediana = computed(() => this.historial()?.mediana ?? null);
  protected readonly series = computed(() => [
    { nombre: this.fila().piloto, vueltas: this.historial()?.vueltas ?? [] },
  ]);
  protected readonly vueltas = computed(() => [...(this.historial()?.vueltas ?? [])].reverse());

  constructor() {
    effect(() => {
      const codigo = this.codigo();
      const { i, versionVueltas } = this.fila();
      // El servicio lee sus propias señales: no tienen que volver a disparar este efecto.
      untracked(() => this.servicio.seguir(codigo, { [i]: versionVueltas }));
    });
  }
}
