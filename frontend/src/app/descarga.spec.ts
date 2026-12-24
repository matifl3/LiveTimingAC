import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { GUARDAR_ARCHIVO } from './descarga';
import { RespuestaSala } from './estado-sala';
import { CODIGO, mostrar, sala } from './pantalla-falsa';
import { TEXTOS } from './textos';
import { RespuestaVueltas } from './vueltas-sala';

const URL = `/api/salas/${CODIGO}/vueltas`;

const respuesta: RespuestaVueltas = {
  codigo: CODIGO,
  pista: 'monza',
  layout: 'gp',
  tipo: 2,
  autos: [
    {
      i: 0,
      piloto: 'Ana',
      auto: 'tcr',
      version: 1,
      mediana: 90000,
      vueltas: [{ numero: 1, tiempo: 90000, boxes: false, cuenta: true }],
    },
  ],
};

describe('descarga', () => {
  const guardados: { nombre: string; contenido: string }[] = [];

  async function abrir(foto: RespuestaSala = sala()) {
    guardados.length = 0;
    TestBed.overrideProvider(GUARDAR_ARCHIVO, {
      useValue: (nombre: string, contenido: string) => guardados.push({ nombre, contenido }),
    });
    const pantalla = await mostrar(foto);
    const rest = TestBed.inject(HttpTestingController);
    const botones = () => [...pantalla.dom.querySelectorAll<HTMLButtonElement>('app-descarga button')];
    const bajar = (formato: 'CSV' | 'JSON') => {
      botones().find((b) => b.textContent!.includes(formato))!.click();
      pantalla.actualizar();
    };
    const responder = (cuerpo: RespuestaVueltas, opciones?: { status: number; statusText: string }) => {
      rest.expectOne(URL).flush(cuerpo, opciones);
      pantalla.actualizar();
    };
    return { ...pantalla, rest, botones, bajar, responder };
  }

  afterEach(() => vi.useRealTimers());

  it('ofrece los dos formatos y avisa que las vueltas se borran', async () => {
    const { botones, texto, rest } = await abrir();

    expect(botones().map((b) => b.textContent!.trim())).toEqual([
      TEXTOS.descarga.csv,
      TEXTOS.descarga.json,
    ]);
    expect(texto('app-descarga .nota')).toEqual([TEXTOS.descarga.seBorran]);
    // No se pide nada hasta que se toca un botón.
    rest.expectNone(URL);
  });

  it.each([
    ['sin datos', sala({ sinDatosMs: 30000 })],
    ['finalizada', sala({ estado: 'finalizada' })],
    ['sin pilotos', sala({ autos: [] })],
  ])('se ofrece con la sala %s', async (_, foto) => {
    const { botones } = await abrir(foto);

    expect(botones().length).toBe(2);
  });

  it('no se ofrece con la sala inactiva', async () => {
    const { botones } = await abrir({ estado: 'inactiva' });

    expect(botones().length).toBe(0);
  });

  it.each([
    ['CSV', 'csv', 'Ana;tcr;1;90000;no;sí'],
    ['JSON', 'json', '"tiempo": 90000'],
  ] as const)('baja el %s con lo que hay en ese momento', async (formato, extension, trozo) => {
    const { bajar, responder } = await abrir();

    bajar(formato);
    responder(respuesta);

    expect(guardados.length).toBe(1);
    expect(guardados[0].nombre).toMatch(
      new RegExp(`^vueltas_monza_carrera_\\d{4}-\\d\\d-\\d\\d_\\d{4}\\.${extension}$`),
    );
    expect(guardados[0].contenido).toContain(trozo);
  });

  it('mientras baja no se puede pedir otra', async () => {
    const { bajar, botones, responder } = await abrir();

    bajar('CSV');
    expect(botones().map((b) => b.disabled)).toEqual([true, true]);
    responder(respuesta);

    expect(botones().map((b) => b.disabled)).toEqual([false, false]);
  });

  it('si falla avisa, deja la tabla y permite reintentar', async () => {
    const { bajar, responder, texto } = await abrir();

    bajar('CSV');
    responder(respuesta, { status: 429, statusText: 'Demasiados pedidos' });

    expect(texto('app-descarga .fallo')).toEqual([TEXTOS.descarga.fallo]);
    expect(texto('tbody tr').length).toBe(1);
    expect(guardados).toEqual([]);

    bajar('CSV');
    expect(texto('app-descarga .fallo')).toEqual([]);
    responder(respuesta);
    expect(guardados.length).toBe(1);
  });

  it('a los 10 s sin respuesta se da por fallida', async () => {
    const { bajar, texto, rest, actualizar } = await abrir();
    vi.useFakeTimers();

    bajar('CSV');
    vi.advanceTimersByTime(9_999);
    actualizar();
    expect(texto('app-descarga .fallo')).toEqual([]);
    vi.advanceTimersByTime(1);
    actualizar();

    expect(texto('app-descarga .fallo')).toEqual([TEXTOS.descarga.fallo]);
    expect(rest.expectOne(URL).cancelled).toBe(true);
  });

  it('si la sala dejó de estar activa no baja un archivo vacío', async () => {
    const { bajar, responder, texto } = await abrir();

    bajar('JSON');
    responder({ estado: 'inactiva' });

    expect(guardados).toEqual([]);
    expect(texto('app-descarga .fallo')).toEqual([TEXTOS.descarga.fallo]);
  });
});
