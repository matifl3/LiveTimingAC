import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { Subscription } from 'rxjs';

import { RespuestaSala } from './estado-sala';

export type Problema = 'link_invalido' | 'sin_conexion';

/** La sala que se está mirando. Sin foto y sin problema, está cargando. */
@Injectable()
export class ServicioSala {
  private readonly http = inject(HttpClient);
  private pedido?: Subscription;

  readonly foto = signal<RespuestaSala | null>(null);
  readonly problema = signal<Problema | null>(null);

  constructor() {
    inject(DestroyRef).onDestroy(() => this.pedido?.unsubscribe());
  }

  abrir(codigo: string): void {
    this.pedido?.unsubscribe();
    this.foto.set(null);
    this.problema.set(null);
    this.pedido = this.http.get<RespuestaSala>(`/api/salas/${codigo}/estado`).subscribe({
      next: (foto) => this.foto.set(foto),
      error: (error: HttpErrorResponse) => this.fallo(error.status),
    });
  }

  /** Un 429 conserva lo que hay; un 400 es del link; el resto (5xx o sin red) es de la conexión. */
  private fallo(status: number): void {
    if (status !== 429) {
      this.problema.set(status === 400 ? 'link_invalido' : 'sin_conexion');
    }
  }
}
