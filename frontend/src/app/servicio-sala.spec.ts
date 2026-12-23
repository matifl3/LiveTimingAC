import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { EstadoSala } from './estado-sala';
import { ServicioSala } from './servicio-sala';

const CODIGO = '0123456789abcdef';
const URL = `/api/salas/${CODIGO}/estado`;
const SALA: EstadoSala = {
  codigo: CODIGO,
  estado: 'activa',
  sinDatosMs: null,
  pista: 'monza',
  layout: null,
  tipo: 2,
  autos: [],
};

describe('servicio-sala: foto inicial', () => {
  let servicio: ServicioSala;
  let rest: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [ServicioSala, provideHttpClientTesting()] });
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
});
