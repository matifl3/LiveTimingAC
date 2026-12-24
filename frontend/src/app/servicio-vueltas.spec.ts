import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { CODIGO } from './pantalla-falsa';
import { ServicioVueltas } from './servicio-vueltas';
import { VueltasSala } from './vueltas-sala';

const URL = `/api/salas/${CODIGO}/vueltas`;

function vueltas(...versiones: number[]): VueltasSala {
  return {
    codigo: CODIGO,
    pista: 'monza',
    layout: 'gp',
    tipo: 2,
    autos: versiones.map((version, i) => ({
      i,
      piloto: `Piloto ${i}`,
      auto: 'tcr',
      version,
      mediana: null,
      vueltas: [],
    })),
  };
}

describe('servicio-vueltas', () => {
  let servicio: ServicioVueltas;
  let rest: HttpTestingController;

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({
      providers: [ServicioVueltas, provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(ServicioVueltas);
    rest = TestBed.inject(HttpTestingController);
  });

  afterEach(() => vi.useRealTimers());

  const responder = (datos: VueltasSala | { estado: 'inactiva' }) =>
    rest.expectOne(URL).flush(datos);
  const fallar = (status: number) =>
    rest.expectOne(URL).flush(null, { status, statusText: 'error' });

  it('pide al abrir y deja cargadas las vueltas', () => {
    servicio.seguir(CODIGO, { 0: 1 });

    responder(vueltas(1));

    expect(servicio.datos()).toEqual(vueltas(1));
    expect(servicio.fallo()).toBe(false);
  });

  it('pide una vez por cada cambio de versión, y ninguna si no cambia', () => {
    servicio.seguir(CODIGO, { 0: 1 });
    responder(vueltas(1));

    servicio.seguir(CODIGO, { 0: 1 });
    rest.expectNone(URL);

    servicio.seguir(CODIGO, { 0: 2 });
    responder(vueltas(2));
    rest.expectNone(URL);
  });

  it('al sumar el piloto comparado vuelve a pedir solo si no tiene sus vueltas', () => {
    servicio.seguir(CODIGO, { 0: 1 });
    responder(vueltas(1, 4));

    servicio.seguir(CODIGO, { 0: 1, 1: 4 });
    rest.expectNone(URL);

    servicio.seguir(CODIGO, { 0: 1, 1: 5 });
    responder(vueltas(1, 5));
  });

  it('un auto sin historial, que no viene en la respuesta, no se pide de nuevo', () => {
    servicio.seguir(CODIGO, { 3: 0 });
    responder(vueltas());

    servicio.seguir(CODIGO, { 3: 0 });

    rest.expectNone(URL);
  });

  it('si la versión cambia con un pedido en curso, pide otra vez al terminar', () => {
    servicio.seguir(CODIGO, { 0: 1 });
    const primero = rest.expectOne(URL);

    servicio.seguir(CODIGO, { 0: 2 });
    rest.expectNone(URL);
    primero.flush(vueltas(1));

    responder(vueltas(2));
  });

  it('un fallo conserva lo anterior y reintenta a los 3 s', () => {
    servicio.seguir(CODIGO, { 0: 1 });
    responder(vueltas(1));
    servicio.seguir(CODIGO, { 0: 2 });

    fallar(500);

    expect(servicio.datos()).toEqual(vueltas(1));
    expect(servicio.fallo()).toBe(true);
    vi.advanceTimersByTime(2_999);
    rest.expectNone(URL);
    vi.advanceTimersByTime(1);
    responder(vueltas(2));
    expect(servicio.datos()).toEqual(vueltas(2));
    expect(servicio.fallo()).toBe(false);
  });

  it('pasado un minuto fallando reintenta cada 10 s, y también con 429', () => {
    servicio.seguir(CODIGO, { 0: 1 });
    for (let n = 0; n < 20; n++) {
      fallar(429);
      vi.advanceTimersByTime(3_000);
    }
    fallar(429);

    vi.advanceTimersByTime(9_999);
    rest.expectNone(URL);
    vi.advanceTimersByTime(1);
    responder(vueltas(1));
  });

  it('un pedido sin respuesta en 10 s se da por perdido y se reintenta', () => {
    servicio.seguir(CODIGO, { 0: 1 });
    const colgado = rest.expectOne(URL);

    vi.advanceTimersByTime(10_000);

    expect(colgado.cancelled).toBe(true);
    expect(servicio.fallo()).toBe(true);
    vi.advanceTimersByTime(3_000);
    responder(vueltas(1));
  });

  it('una sala inactiva no borra lo que había', () => {
    servicio.seguir(CODIGO, { 0: 1 });
    responder(vueltas(1));
    servicio.seguir(CODIGO, { 0: 2 });

    responder({ estado: 'inactiva' });

    expect(servicio.datos()).toEqual(vueltas(1));
  });

  it('al cerrar descarta todo y no reintenta', () => {
    servicio.seguir(CODIGO, { 0: 1 });
    fallar(500);

    servicio.cerrar();
    vi.advanceTimersByTime(60_000);

    rest.expectNone(URL);
    expect(servicio.datos()).toBeNull();
    expect(servicio.fallo()).toBe(false);
  });
});
