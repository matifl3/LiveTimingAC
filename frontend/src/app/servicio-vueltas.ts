import { HttpClient } from '@angular/common/http';
import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { Subscription, timeout } from 'rxjs';

import { RespuestaVueltas, VueltasSala } from './vueltas-sala';

const RAPIDO_MS = 3_000;
const LENTO_MS = 10_000;
const UN_MINUTO_MS = 60_000;
/** Un pedido que no responde en este tiempo se da por perdido. */
const ESPERA_MAXIMA_MS = 10_000;

/** La `versionVueltas` que dice la foto para cada auto que se está mirando, por `i`. */
export type Versiones = Record<number, number>;

/** Las vueltas de la sala, para el panel. Solo se piden cuando cambia algo de lo que se mira. */
@Injectable()
export class ServicioVueltas {
  private readonly http = inject(HttpClient);
  private codigo = '';
  private versiones: Versiones = {};
  /** Las versiones que había en la foto cuando salió el último pedido respondido. */
  private respondidas: Versiones = {};
  private pedido?: Subscription;
  private reintento?: ReturnType<typeof setTimeout>;
  /** Desde cuándo se viene fallando; null si el último pedido anduvo. */
  private desde: number | null = null;

  readonly datos = signal<VueltasSala | null>(null);
  readonly fallo = signal(false);

  constructor() {
    inject(DestroyRef).onDestroy(() => this.cerrar());
  }

  /** Se llama con cada foto: pide solo si falta algo. */
  seguir(codigo: string, versiones: Versiones): void {
    if (codigo !== this.codigo) {
      this.cerrar();
      this.codigo = codigo;
    }
    this.versiones = versiones;
    // Con un pedido en curso o un reintento programado, se mira al terminar.
    if (this.pedido?.closed === false || this.fallo()) {
      return;
    }
    if (this.falta()) {
      this.pedir();
    }
  }

  cerrar(): void {
    this.pedido?.unsubscribe();
    clearTimeout(this.reintento);
    this.codigo = '';
    this.versiones = {};
    this.respondidas = {};
    this.desde = null;
    this.datos.set(null);
    this.fallo.set(false);
  }

  private falta(): boolean {
    const datos = this.datos();
    if (!datos) {
      return true;
    }
    return Object.entries(this.versiones).some(([i, version]) => {
      const recibida = datos.autos.find((auto) => auto.i === Number(i))?.version;
      // Un auto sin historial no viene en la respuesta: alcanza con haber preguntado por esa versión.
      return (recibida ?? this.respondidas[Number(i)]) !== version;
    });
  }

  private pedir(): void {
    clearTimeout(this.reintento);
    const pedidas = { ...this.versiones };
    this.pedido = this.http
      .get<RespuestaVueltas>(`/api/salas/${this.codigo}/vueltas`)
      .pipe(timeout(ESPERA_MAXIMA_MS))
      .subscribe({
        next: (respuesta) => {
          this.desde = null;
          this.fallo.set(false);
          this.respondidas = pedidas;
          // Con la sala inactiva no se pisa nada: el panel lo cierra la pantalla.
          if (!('estado' in respuesta)) {
            this.datos.set(respuesta);
          }
          // Se compara contra lo pedido: si la foto avanzó mientras tanto, hay que volver a preguntar.
          if (Object.entries(this.versiones).some(([i, v]) => pedidas[Number(i)] !== v)) {
            this.pedir();
          }
        },
        error: () => {
          this.desde ??= Date.now();
          this.fallo.set(true);
          const espera = Date.now() - this.desde < UN_MINUTO_MS ? RAPIDO_MS : LENTO_MS;
          this.reintento = setTimeout(() => this.pedir(), espera);
        },
      });
  }
}
