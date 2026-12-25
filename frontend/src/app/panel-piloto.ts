import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';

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
  /** Todas las filas de la tabla, para elegir con quién comparar. */
  readonly filas = input.required<AutoEstado[]>();
  /** Si el piloto del panel es el seguido. */
  readonly seguido = input(false);
  /** En carrera, si la sala vio la largada. */
  readonly largadaVista = input(true);
  readonly cerrar = output<void>();
  readonly seguir = output<void>();
  readonly dejar = output<void>();

  protected readonly servicio = inject(ServicioVueltas);
  protected readonly textos = TEXTOS;
  protected readonly tiempo = formatearTiempo;
  protected readonly velocidad = computed(() => {
    const maxima = this.fila().velocidadMaxima;
    return maxima === null ? TEXTOS.sinDato : TEXTOS.panel.kmh(maxima);
  });

  /** Sin entrada en la respuesta, el auto no tiene vueltas guardadas. */
  private readonly historial = computed(() =>
    this.servicio.datos()?.autos.find((auto) => auto.i === this.fila().i),
  );
  protected readonly mediana = computed(() => this.historial()?.mediana ?? null);
  private readonly elegido = signal<{ i: number; piloto: string } | null>(null);
  /** El elegido ya llegó a tener vueltas: si se queda sin ninguna, es que se borró su historial. */
  private conVueltas = false;

  protected readonly otros = computed(() => this.filas().filter((f) => f.i !== this.fila().i));
  /** La fila con la que se compara; null si no hay, o si ya no es la que se eligió. */
  protected readonly comparada = computed(() => {
    const elegido = this.elegido();
    const fila = this.otros().find((f) => f.i === elegido?.i);
    return fila && fila.piloto === elegido!.piloto ? fila : null;
  });
  private readonly historialComparado = computed(() =>
    this.servicio.datos()?.autos.find((auto) => auto.i === this.comparada()?.i),
  );

  protected readonly series = computed(() => {
    const propia = { nombre: this.fila().piloto, vueltas: this.historial()?.vueltas ?? [] };
    const comparada = this.comparada();
    return comparada
      ? [propia, { nombre: comparada.piloto, vueltas: this.historialComparado()?.vueltas ?? [] }]
      : [propia];
  });
  protected readonly vueltas = computed(() => [...(this.historial()?.vueltas ?? [])].reverse());

  constructor() {
    effect(() => {
      const codigo = this.codigo();
      const { i, versionVueltas } = this.fila();
      const versiones = { [i]: versionVueltas };
      const comparada = this.comparada();
      if (comparada) {
        versiones[comparada.i] = comparada.versionVueltas;
      }
      // El servicio lee sus propias señales: no tienen que volver a disparar este efecto.
      untracked(() => this.servicio.seguir(codigo, versiones));
    });
    // Una comparación que dejó de valer no vuelve sola.
    effect(() => {
      const hayVueltas = !!this.historialComparado()?.vueltas.length;
      const borrado = this.conVueltas && this.servicio.datos() !== null && !hayVueltas;
      if (this.elegido() && (!this.comparada() || borrado)) {
        this.quitar();
      } else {
        this.conVueltas ||= hayVueltas;
      }
    });
  }

  protected comparar(valor: string): void {
    this.quitar();
    const fila = this.otros().find((f) => String(f.i) === valor);
    if (fila) {
      this.elegido.set({ i: fila.i, piloto: fila.piloto });
    }
  }

  private quitar(): void {
    this.conVueltas = false;
    this.elegido.set(null);
  }
}
