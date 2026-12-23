import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { DestroyRef, Injectable, InjectionToken, inject, signal } from '@angular/core';
import { Client, StompConfig } from '@stomp/stompjs';
import { Subscription } from 'rxjs';

import { RespuestaSala } from './estado-sala';

export type Problema = 'link_invalido' | 'sin_conexion';

type ClienteStomp = Pick<Client, 'activate' | 'deactivate' | 'subscribe'>;

/** Cómo se crea el cliente STOMP; los tests ponen un doble. */
export const CREAR_CLIENTE = new InjectionToken<(config: StompConfig) => ClienteStomp>(
  'cliente STOMP',
  {
    providedIn: 'root',
    factory: () => (config: StompConfig) => new Client(config),
  },
);

/** La sala que se está mirando. Sin foto y sin problema, está cargando. */
@Injectable()
export class ServicioSala {
  private readonly http = inject(HttpClient);
  private readonly crearCliente = inject(CREAR_CLIENTE);
  private codigo = '';
  private pedido?: Subscription;
  private cliente?: ClienteStomp;

  readonly foto = signal<RespuestaSala | null>(null);
  readonly problema = signal<Problema | null>(null);

  constructor() {
    inject(DestroyRef).onDestroy(() => this.cerrar());
  }

  abrir(codigo: string): void {
    this.cerrar();
    this.codigo = codigo;
    this.foto.set(null);
    this.problema.set(null);
    this.pedir();
  }

  private pedir(): void {
    this.pedido = this.http.get<RespuestaSala>(`/api/salas/${this.codigo}/estado`).subscribe({
      next: (foto) => {
        this.recibir(foto);
        // Solo se suscribe si la sala existe: así no ocupa un lugar de espectador de más.
        if (foto.estado !== 'inactiva' && !this.cliente) {
          this.suscribir();
        }
      },
      error: (error: HttpErrorResponse) => this.fallo(error.status),
    });
  }

  private suscribir(): void {
    const cliente: ClienteStomp = this.crearCliente({
      brokerURL: `${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}/ws`,
      // La reconexión la maneja este servicio, que antes vuelve a pedir la foto por REST.
      reconnectDelay: 0,
      onConnect: () => {
        cliente.subscribe(`/topic/sala/${this.codigo}`, (mensaje) => {
          if (this.cliente === cliente) {
            this.recibir(JSON.parse(mensaje.body));
          }
        });
      },
    });
    this.cliente = cliente;
    cliente.activate();
  }

  private recibir(foto: RespuestaSala): void {
    this.foto.set(foto);
    if (foto.estado === 'inactiva') {
      this.desconectar();
    }
  }

  private desconectar(): void {
    const cliente = this.cliente;
    this.cliente = undefined;
    void cliente?.deactivate();
  }

  private cerrar(): void {
    this.pedido?.unsubscribe();
    this.desconectar();
  }

  /** Un 429 conserva lo que hay; un 400 es del link; el resto (5xx o sin red) es de la conexión. */
  private fallo(status: number): void {
    if (status !== 429) {
      this.problema.set(status === 400 ? 'link_invalido' : 'sin_conexion');
    }
  }
}
