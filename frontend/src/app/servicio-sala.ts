import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { DestroyRef, Injectable, InjectionToken, inject, signal } from '@angular/core';
import { Client, StompConfig, TickerStrategy } from '@stomp/stompjs';
import { Subscription, timeout } from 'rxjs';

import { RespuestaSala } from './estado-sala';

export type Problema = 'link_invalido' | 'sin_conexion';

type ClienteStomp = Pick<Client, 'activate' | 'deactivate' | 'subscribe'>;

/** Cada cuánto se reintenta: rápido el primer minuto y después más espaciado. */
const RAPIDO_MS = 3_000;
const LENTO_MS = 10_000;
const UN_MINUTO_MS = 60_000;
/** Un pedido o una conexión que no responde en este tiempo se da por perdido. */
const ESPERA_MAXIMA_MS = 10_000;
/** Heartbeats STOMP en los dos sentidos (RB-18). */
const LATIDO_MS = 10_000;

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
  private reintento?: ReturnType<typeof setTimeout>;
  /** Desde cuándo se está sin sala o sin conexión; null si no es el caso. */
  private desde: number | null = null;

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
    this.pedido?.unsubscribe();
    clearTimeout(this.reintento);
    this.pedido = this.http
      .get<RespuestaSala>(`/api/salas/${this.codigo}/estado`)
      .pipe(timeout(ESPERA_MAXIMA_MS))
      .subscribe({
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
      connectionTimeout: ESPERA_MAXIMA_MS,
      heartbeatIncoming: LATIDO_MS,
      heartbeatOutgoing: LATIDO_MS,
      // El navegador frena los temporizadores de una pestaña oculta, pero no los de un Web Worker.
      heartbeatStrategy: TickerStrategy.Worker,
      // Con la red caída, cerrar el socket puede tardar mucho: se lo abandona y se avisa ya.
      discardWebsocketOnCommFailure: true,
      onWebSocketClose: () => {
        if (this.cliente === cliente) {
          this.desconectar();
          this.problema.set('sin_conexion');
          this.programarReintento();
        }
      },
      onConnect: () => {
        this.desde = null;
        this.problema.set(null);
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
      this.problema.set(null);
      this.programarReintento();
    }
  }

  private programarReintento(): void {
    clearTimeout(this.reintento);
    this.desde ??= Date.now();
    const espera = Date.now() - this.desde < UN_MINUTO_MS ? RAPIDO_MS : LENTO_MS;
    this.reintento = setTimeout(() => this.pedir(), espera);
  }

  private desconectar(): void {
    const cliente = this.cliente;
    this.cliente = undefined;
    void cliente?.deactivate();
  }

  private cerrar(): void {
    this.pedido?.unsubscribe();
    clearTimeout(this.reintento);
    this.desde = null;
    this.desconectar();
  }

  /** Un 429 conserva lo que hay; un 400 es del link; el resto (5xx o sin red) es de la conexión. */
  private fallo(status: number): void {
    if (status !== 429) {
      this.problema.set(status === 400 ? 'link_invalido' : 'sin_conexion');
    }
    if (status !== 400 && !this.cliente) {
      this.programarReintento();
    }
  }
}
