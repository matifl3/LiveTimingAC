import { StompConfig } from '@stomp/stompjs';

import { CREAR_CLIENTE } from './servicio-sala';

/** Doble del cliente STOMP para los tests: el test decide cuándo conecta, llega una foto o se corta. */
export class ClienteFalso {
  activo = false;
  readonly destinos: string[] = [];
  private alLlegar?: (mensaje: { body: string }) => void;

  constructor(readonly config: StompConfig) {}

  activate(): void {
    this.activo = true;
  }

  /** Como el cliente real, avisa el cierre del socket después, no durante la llamada. */
  deactivate(): Promise<void> {
    const estabaActivo = this.activo;
    this.activo = false;
    return Promise.resolve().then(() => {
      if (estabaActivo) {
        this.cortar();
      }
    });
  }

  subscribe(destino: string, alLlegar: (mensaje: { body: string }) => void): void {
    this.destinos.push(destino);
    this.alLlegar = alLlegar;
  }

  conectar(): void {
    this.config.onConnect!({} as never);
  }

  mandar(foto: object): void {
    this.alLlegar!({ body: JSON.stringify(foto) });
  }

  cortar(): void {
    this.config.onWebSocketClose!({} as never);
  }

  rechazar(mensaje: string): void {
    this.config.onStompError!({ headers: { message: mensaje } } as never);
  }
}

export function stompFalso() {
  const clientes: ClienteFalso[] = [];
  const crear = (config: StompConfig) => {
    clientes.push(new ClienteFalso(config));
    return clientes.at(-1)!;
  };
  return { clientes, proveedor: { provide: CREAR_CLIENTE, useValue: crear } };
}
