import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { TickerStrategy } from '@stomp/stompjs';

import { EstadoSala } from './estado-sala';
import { ServicioSala } from './servicio-sala';
import { stompFalso } from './stomp-falso';

const CODIGO = '0123456789abcdef';
const URL = `/api/salas/${CODIGO}/estado`;
const SALA: EstadoSala = {
  codigo: CODIGO,
  estado: 'activa',
  sinDatosMs: null,
  pista: 'monza',
  layout: null,
  tipo: 2,
  reinicios: 0,
  largadaVista: false,
  anterior: 0,
  autos: [],
};

describe('servicio-sala: foto inicial', () => {
  let servicio: ServicioSala;
  let rest: HttpTestingController;
  let stomp: ReturnType<typeof stompFalso>;

  beforeEach(() => {
    stomp = stompFalso();
    TestBed.configureTestingModule({
      providers: [ServicioSala, provideHttpClientTesting(), stomp.proveedor],
    });
    servicio = TestBed.inject(ServicioSala);
    rest = TestBed.inject(HttpTestingController);
    servicio.abrir(CODIGO);
  });

  const fallar = (status: number) =>
    rest.expectOne(URL).flush(null, { status, statusText: 'error' });

  it('pide la foto y la deja cargada', () => {
    expect(servicio.foto()).toBeNull();

    rest.expectOne(URL).flush(SALA);

    expect(servicio.foto()).toEqual(SALA);
    expect(servicio.problema()).toBeNull();
  });

  it('una sala inactiva también es una foto', () => {
    rest.expectOne(URL).flush({ estado: 'inactiva' });

    expect(servicio.foto()).toEqual({ estado: 'inactiva' });
  });

  it('con 400 queda link inválido', () => {
    fallar(400);

    expect(servicio.problema()).toBe('link_invalido');
  });

  it('con 429 en la primera carga sigue cargando', () => {
    fallar(429);

    expect(servicio.foto()).toBeNull();
    expect(servicio.problema()).toBeNull();
  });

  it.each([500, 502, 503])('con %i queda sin conexión', (status) => {
    fallar(status);

    expect(servicio.problema()).toBe('sin_conexion');
  });

  it('sin red queda sin conexión', () => {
    rest.expectOne(URL).error(new ProgressEvent('error'));

    expect(servicio.problema()).toBe('sin_conexion');
  });

  it('al abrir otra sala descarta el pedido anterior y lo que había', () => {
    const anterior = rest.expectOne(URL);

    servicio.abrir('fedcba9876543210');

    expect(anterior.cancelled).toBe(true);
    expect(servicio.foto()).toBeNull();
    rest.expectOne('/api/salas/fedcba9876543210/estado');
  });

  describe('suscripción', () => {
    it('actualiza la foto con cada mensaje', () => {
      rest.expectOne(URL).flush(SALA);
      const [cliente] = stomp.clientes;
      cliente.conectar();

      expect(cliente.activo).toBe(true);
      expect(cliente.config.brokerURL).toBe(`ws://${location.host}/ws`);
      expect(cliente.destinos).toEqual([`/topic/sala/${CODIGO}`]);
      for (const pista of ['spa', 'imola', 'monza']) {
        cliente.mandar({ ...SALA, pista });
        expect(servicio.foto()).toEqual({ ...SALA, pista });
      }
    });

    it('noSeSuscribeConLaSalaInactiva', () => {
      rest.expectOne(URL).flush({ estado: 'inactiva' });

      expect(stomp.clientes).toEqual([]);
    });

    it('cierra la conexión al recibir inactiva', () => {
      rest.expectOne(URL).flush(SALA);
      const [cliente] = stomp.clientes;
      cliente.conectar();

      cliente.mandar({ estado: 'inactiva' });

      expect(cliente.activo).toBe(false);
      expect(servicio.foto()).toEqual({ estado: 'inactiva' });
    });

    it('al abrir otra sala cierra la conexión anterior y no le hace caso', () => {
      rest.expectOne(URL).flush(SALA);
      const [cliente] = stomp.clientes;
      cliente.conectar();

      servicio.abrir('fedcba9876543210');
      cliente.mandar(SALA);

      expect(cliente.activo).toBe(false);
      expect(servicio.foto()).toBeNull();
    });
  });

  describe('reintentos', () => {
    const INACTIVA = { estado: 'inactiva' };

    beforeEach(() => vi.useFakeTimers());
    afterEach(() => vi.useRealTimers());

    /** Adelanta el reloj y contesta lo que se vaya pidiendo; devuelve cuántos pedidos hubo. */
    function correr(ms: number, responder = (p: TestRequest) => p.flush(INACTIVA)): number {
      let pedidos = 0;
      for (let t = 0; t < ms; t += 500) {
        vi.advanceTimersByTime(500);
        for (const pedido of rest.match(URL)) {
          responder(pedido);
          pedidos++;
        }
      }
      return pedidos;
    }

    it('reintentaCada3sYLuegoCada10s', () => {
      rest.expectOne(URL).flush(INACTIVA);

      expect(correr(2500)).toBe(0);
      expect(correr(500)).toBe(1);
      expect(correr(57_000)).toBe(19);
      expect(correr(10_000)).toBe(1);
      expect(correr(10_000)).toBe(1);
    });

    it('el minuto vuelve a empezar después de salir del estado', () => {
      rest.expectOne(URL).flush(INACTIVA);
      correr(70_000);
      correr(10_000, (p) => p.flush(SALA));
      stomp.clientes[0].conectar();

      stomp.clientes[0].mandar(INACTIVA);

      expect(correr(3000)).toBe(1);
    });

    it.each([429, 500])('tras un %i reintenta a su ritmo', (status) => {
      fallar(status);

      expect(correr(3000)).toBe(1);
    });

    it('tras un 400 no reintenta', () => {
      fallar(400);

      expect(correr(20_000)).toBe(0);
    });
  });

  describe('reconexión', () => {
    beforeEach(() => {
      vi.useFakeTimers();
      rest.expectOne(URL);
      servicio.abrir(CODIGO);
    });
    afterEach(() => vi.useRealTimers());

    const abrirSala = () => {
      rest.expectOne(URL).flush(SALA);
      const cliente = stomp.clientes.at(-1)!;
      cliente.conectar();
      return cliente;
    };

    it('reconectaTrasUnCorteConservandoLaTabla', () => {
      const primero = abrirSala();

      primero.cortar();

      expect(servicio.problema()).toBe('sin_conexion');
      expect(servicio.foto()).toEqual(SALA);
      expect(primero.activo).toBe(false);
      expect(primero.config.reconnectDelay).toBe(0);

      vi.advanceTimersByTime(3000);
      const segundo = abrirSala();

      expect(segundo).not.toBe(primero);
      expect(segundo.destinos).toEqual([`/topic/sala/${CODIGO}`]);
      expect(servicio.problema()).toBeNull();
    });

    it('si el WebSocket sigue fallando, después de un minuto espacia los intentos', () => {
      abrirSala().cortar();
      let pedidos = 0;
      for (let t = 0; t < 90_000; t += 500) {
        vi.advanceTimersByTime(500);
        for (const pedido of rest.match(URL)) {
          pedido.flush(SALA);
          stomp.clientes.at(-1)!.cortar();
          pedidos++;
        }
      }

      expect(pedidos).toBe(23);
    });

    it('un pedido que no responde en 10 s es falta de conexión', () => {
      const pedido = rest.expectOne(URL);

      vi.advanceTimersByTime(10_000);

      expect(pedido.cancelled).toBe(true);
      expect(servicio.problema()).toBe('sin_conexion');
    });
  });

  describe('con el WebSocket colgado o cerrándose', () => {
    beforeEach(() => {
      vi.useFakeTimers();
      rest.expectOne(URL);
      servicio.abrir(CODIGO);
    });
    afterEach(() => vi.useRealTimers());

    it('el corte cancela el pedido en curso', () => {
      rest.expectOne(URL).flush(SALA);
      vi.advanceTimersByTime(10_000);
      const pedido = rest.expectOne(URL);

      stomp.clientes[0].cortar();

      expect(pedido.cancelled).toBe(true);
      expect(stomp.clientes.length).toBe(1);
    });

    it('un REST que responde no quita el aviso mientras el WebSocket no conecta', () => {
      rest.expectOne(URL).flush(SALA);
      stomp.clientes[0].cortar();
      vi.advanceTimersByTime(3000);
      rest.expectOne(URL).flush(SALA);
      vi.advanceTimersByTime(3000);
      document.dispatchEvent(new Event('visibilitychange'));

      rest.expectOne(URL).flush(SALA);

      expect(servicio.problema()).toBe('sin_conexion');
      stomp.clientes.at(-1)!.conectar();
      expect(servicio.problema()).toBeNull();
    });

    it('volver a la pestaña no reinicia la espera de un pedido colgado', () => {
      const pedido = rest.expectOne(URL);
      vi.advanceTimersByTime(9000);

      document.dispatchEvent(new Event('visibilitychange'));

      rest.expectNone(URL);
      vi.advanceTimersByTime(1000);
      expect(pedido.cancelled).toBe(true);
      expect(servicio.problema()).toBe('sin_conexion');
    });

    it('cerrar la conexión por sala inactiva no muestra sin conexión', async () => {
      rest.expectOne(URL).flush(SALA);
      stomp.clientes[0].conectar();

      stomp.clientes[0].mandar({ estado: 'inactiva' });
      await Promise.resolve();

      expect(servicio.problema()).toBeNull();
    });
  });

  it('mandaHeartbeatsCada10s', () => {
    rest.expectOne(URL).flush(SALA);
    const { config } = stomp.clientes[0];

    expect(config.heartbeatOutgoing).toBe(10_000);
    expect(config.heartbeatIncoming).toBe(10_000);
    // Con un Web Worker, una pestaña oculta no frena los heartbeats.
    expect(config.heartbeatStrategy).toBe(TickerStrategy.Worker);
  });

  describe('refresco por REST', () => {
    let cliente: ReturnType<typeof stompFalso>['clientes'][number];

    beforeEach(() => {
      vi.useFakeTimers();
      rest.expectOne(URL);
      servicio.abrir(CODIGO);
      rest.expectOne(URL).flush(SALA);
      cliente = stomp.clientes.at(-1)!;
      cliente.conectar();
    });
    afterEach(() => vi.useRealTimers());

    const volverALaPestana = () => document.dispatchEvent(new Event('visibilitychange'));

    it('refrescaPorRestCada10s', () => {
      vi.advanceTimersByTime(9999);
      rest.expectNone(URL);

      vi.advanceTimersByTime(1);
      rest.expectOne(URL).flush({ ...SALA, pista: 'spa' });

      expect(servicio.foto()).toEqual({ ...SALA, pista: 'spa' });
      vi.advanceTimersByTime(10_000);
      rest.expectOne(URL);
    });

    it('al volver a la pestaña pide en el acto', () => {
      volverALaPestana();

      rest.expectOne(URL);
    });

    it('al volver a la pestaña sin conexión no espera al reintento', () => {
      cliente.cortar();

      volverALaPestana();

      rest.expectOne(URL);
    });

    it('descartaRestMasViejoQueStomp', () => {
      vi.advanceTimersByTime(10_000);
      const pedido = rest.expectOne(URL);
      cliente.mandar({ ...SALA, pista: 'nueva' });

      pedido.flush({ ...SALA, pista: 'vieja' });

      expect(servicio.foto()).toEqual({ ...SALA, pista: 'nueva' });
    });

    it('si el refresco trae inactiva cierra la conexión y deja de refrescar', () => {
      vi.advanceTimersByTime(10_000);
      rest.expectOne(URL).flush({ estado: 'inactiva' });

      expect(cliente.activo).toBe(false);
      vi.advanceTimersByTime(3000);
      rest.expectOne(URL).flush({ estado: 'inactiva' });
      vi.advanceTimersByTime(2999);
      rest.expectNone(URL);
    });

    it('un refresco que no responde en 10 s es falta de conexión', () => {
      vi.advanceTimersByTime(10_000);
      const colgado = rest.expectOne(URL);

      vi.advanceTimersByTime(10_000);

      expect(colgado.cancelled).toBe(true);
      expect(servicio.problema()).toBe('sin_conexion');
      vi.advanceTimersByTime(10_000);
      rest.expectOne(URL);
    });

    it('un 500 en el refresco avisa sin cortar, y el siguiente lo quita', () => {
      vi.advanceTimersByTime(10_000);
      fallar(500);
      expect(servicio.problema()).toBe('sin_conexion');
      expect(cliente.activo).toBe(true);

      vi.advanceTimersByTime(10_000);
      rest.expectOne(URL).flush(SALA);

      expect(servicio.problema()).toBeNull();
    });
  });

  describe('sala llena', () => {
    beforeEach(() => {
      vi.useFakeTimers();
      rest.expectOne(URL);
      servicio.abrir(CODIGO);
    });
    afterEach(() => vi.useRealTimers());

    /** El pedido REST, la conexión y, si se pide, el rechazo del servidor. */
    const intentar = (rechazar: boolean) => {
      rest.expectOne(URL).flush(SALA);
      const cliente = stomp.clientes.at(-1)!;
      cliente.conectar();
      if (rechazar) {
        cliente.rechazar('sala_llena');
        cliente.cortar();
      }
      return cliente;
    };

    it('muestraSalaLlenaYReintenta', () => {
      const primero = intentar(true);

      expect(servicio.problema()).toBe('sala_llena');
      expect(primero.activo).toBe(false);
      vi.advanceTimersByTime(9999);
      rest.expectNone(URL);
      vi.advanceTimersByTime(1);
      intentar(true);
      expect(servicio.problema()).toBe('sala_llena');

      vi.advanceTimersByTime(10_000);
      intentar(false);
      vi.advanceTimersByTime(1999);
      expect(servicio.problema()).toBe('sala_llena');
      vi.advanceTimersByTime(1);

      expect(servicio.problema()).toBeNull();
    });

    it('el reintento se da por aceptado apenas llega una foto', () => {
      intentar(true);
      vi.advanceTimersByTime(10_000);

      intentar(false).mandar(SALA);

      expect(servicio.problema()).toBeNull();
    });

    it('reintenta cada 10 s aunque el pedido responda 429', () => {
      intentar(true);
      vi.advanceTimersByTime(10_000);

      fallar(429);

      expect(servicio.problema()).toBe('sala_llena');
      vi.advanceTimersByTime(9999);
      rest.expectNone(URL);
      vi.advanceTimersByTime(1);
      rest.expectOne(URL);
    });

    it.each(['un 500 en el pedido', 'un corte del WebSocket'])(
      '%s durante el reintento no saca el mensaje',
      (caso) => {
        intentar(true);
        vi.advanceTimersByTime(10_000);

        if (caso === 'un 500 en el pedido') {
          fallar(500);
        } else {
          intentar(false).cortar();
        }

        expect(servicio.problema()).toBe('sala_llena');
        vi.advanceTimersByTime(9999);
        rest.expectNone(URL);
        vi.advanceTimersByTime(1);
        rest.expectOne(URL);
      },
    );

    it('al pasar de sala llena a inactiva vuelve el minuto rápido', () => {
      intentar(true);
      for (let n = 0; n < 7; n++) {
        vi.advanceTimersByTime(10_000);
        intentar(true);
      }
      vi.advanceTimersByTime(10_000);
      rest.expectOne(URL).flush({ estado: 'inactiva' });

      vi.advanceTimersByTime(3000);

      rest.expectOne(URL);
    });

    it('sale del estado si la sala pasa a inactiva', () => {
      intentar(true);
      vi.advanceTimersByTime(10_000);

      rest.expectOne(URL).flush({ estado: 'inactiva' });

      expect(servicio.problema()).toBeNull();
    });
  });
});
