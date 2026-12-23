import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { DestroyRef, Injectable, InjectionToken, inject, signal } from '@angular/core';
import { Client, StompConfig, TickerStrategy } from '@stomp/stompjs';
import { Subscription, timeout } from 'rxjs';

import { RespuestaSala } from './estado-sala';

export type Problema = 'link_invalido' | 'sin_conexion' | 'sala_llena';

type ClienteStomp = Pick<Client, 'activate' | 'deactivate' | 'subscribe'>;

/** Cada cuánto se reintenta: rápido el primer minuto y después más espaciado. */
const RAPIDO_MS = 3_000;
const LENTO_MS = 10_000;
const UN_MINUTO_MS = 60_000;
/** Un pedido o una conexión que no responde en este tiempo se da por perdido. */
const ESPERA_MAXIMA_MS = 10_000;
/** Heartbeats STOMP en los dos sentidos (RB-18). */
const LATIDO_MS = 10_000;
/** Con la sala abierta, cada cuánto se vuelve a pedir la foto por REST. */
const REFRESCO_MS = 10_000;
/** El servidor no confirma la suscripción: sin `ERROR` en este tiempo, se da por aceptada. */
const ACEPTACION_MS = 2_000;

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
  /** Si el cliente actual llegó a conectar: mientras tanto, los datos no están en vivo. */
  private conectado = false;
  private reintento?: ReturnType<typeof setTimeout>;
  private refresco?: ReturnType<typeof setInterval>;
  private aceptacion?: ReturnType<typeof setTimeout>;
  /** Fotos recibidas por STOMP, para saber si una respuesta REST llegó tarde. */
  private porStomp = 0;
  /** Desde cuándo se está sin sala o sin conexión; null si no es el caso. */
  private desde: number | null = null;

  readonly foto = signal<RespuestaSala | null>(null);
  readonly problema = signal<Problema | null>(null);

  constructor() {
    const alCambiarLaVisibilidad = () => {
      // Sin problema de link y con una sala abierta: pide ya, y si no hay conexión, reconecta.
      // Con un pedido en curso no se pide otro: cancelarlo le impediría vencer y avisar.
      if (!document.hidden && this.codigo && this.problema() !== 'link_invalido') {
        this.pedirSiNoHayOtro();
      }
    };
    document.addEventListener('visibilitychange', alCambiarLaVisibilidad);
    inject(DestroyRef).onDestroy(() => {
      document.removeEventListener('visibilitychange', alCambiarLaVisibilidad);
      this.cerrar();
    });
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
    const antes = this.porStomp;
    this.pedido = this.http
      .get<RespuestaSala>(`/api/salas/${this.codigo}/estado`)
      .pipe(timeout(ESPERA_MAXIMA_MS))
      .subscribe({
        next: (foto) => {
          // Suscribirse no envía la foto, así que se refresca por REST; si STOMP se adelantó, esta ya es vieja.
          if (this.porStomp !== antes) {
            return;
          }
          if (this.conectado && this.problema() === 'sin_conexion') {
            this.problema.set(null);
          }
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
      // El rechazo llega como trama ERROR y después el servidor cierra la conexión.
      onStompError: (trama) => {
        if (this.cliente === cliente && trama.headers['message'] === 'sala_llena') {
          this.desconectar();
          this.problema.set('sala_llena');
          this.programarReintento();
        }
      },
      onWebSocketClose: () => {
        if (this.cliente === cliente) {
          this.desconectar();
          this.sinConexion();
          this.programarReintento();
        }
      },
      onConnect: () => {
        this.conectado = true;
        if (this.problema() === 'sala_llena') {
          this.aceptacion = setTimeout(() => this.aceptar(), ACEPTACION_MS);
        } else {
          this.aceptar();
        }
        cliente.subscribe(`/topic/sala/${this.codigo}`, (mensaje) => {
          if (this.cliente === cliente) {
            this.porStomp++;
            this.aceptar();
            this.recibir(JSON.parse(mensaje.body));
          }
        });
      },
    });
    this.cliente = cliente;
    cliente.activate();
    this.refresco = setInterval(() => this.pedirSiNoHayOtro(), REFRESCO_MS);
  }

  private pedirSiNoHayOtro(): void {
    if (this.pedido?.closed !== false) {
      this.pedir();
    }
  }

  private aceptar(): void {
    this.desde = null;
    this.problema.set(null);
  }

  private recibir(foto: RespuestaSala): void {
    this.foto.set(foto);
    if (foto.estado === 'inactiva') {
      this.desconectar();
      // Con la sala llena el minuto rápido no corre: empieza al entrar en sala inactiva.
      if (this.problema() === 'sala_llena') {
        this.desde = null;
      }
      this.problema.set(null);
      this.programarReintento();
    }
  }

  private programarReintento(): void {
    clearTimeout(this.reintento);
    this.desde ??= Date.now();
    const rapido = this.problema() !== 'sala_llena' && Date.now() - this.desde < UN_MINUTO_MS;
    const espera = rapido ? RAPIDO_MS : LENTO_MS;
    this.reintento = setTimeout(() => this.pedir(), espera);
  }

  private desconectar(): void {
    const cliente = this.cliente;
    this.cliente = undefined;
    this.conectado = false;
    // Una respuesta en camino crearía otro cliente sin esperar el reintento.
    this.pedido?.unsubscribe();
    clearInterval(this.refresco);
    clearTimeout(this.aceptacion);
    void cliente?.deactivate();
  }

  private cerrar(): void {
    this.pedido?.unsubscribe();
    clearTimeout(this.reintento);
    this.desde = null;
    this.desconectar();
  }

  /** Mientras se reintenta con la sala llena, el mensaje no cambia por un fallo de la conexión. */
  private sinConexion(): void {
    if (this.problema() !== 'sala_llena') {
      this.problema.set('sin_conexion');
    }
  }

  /** Un 429 conserva lo que hay; un 400 es del link; el resto (5xx o sin red) es de la conexión. */
  private fallo(status: number): void {
    if (status === 400) {
      this.problema.set('link_invalido');
    } else if (status !== 429) {
      this.sinConexion();
    }
    if (status !== 400 && !this.cliente) {
      this.programarReintento();
    }
  }
}
