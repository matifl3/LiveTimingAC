import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { RouterTestingHarness } from '@angular/router/testing';

import { appConfig } from './app.config';
import { AutoEstado, EstadoSala, RespuestaSala } from './estado-sala';
import { stompFalso } from './stomp-falso';

export const CODIGO = '0123456789abcdef';

export function auto(cambios: Partial<AutoEstado> = {}): AutoEstado {
  return {
    i: 0,
    posicion: 1,
    piloto: 'Ana',
    auto: 'tcr',
    vueltas: 3,
    ultima: 83456,
    mejor: 82000,
    gapLider: null,
    intervalo: null,
    vueltasDoblado: null,
    estado: 'en_pista',
    viejo: false,
    mejorGlobal: false,
    mejorPersonal: false,
    ritmo: 83000,
    versionVueltas: 1,
    cambioPosicion: null,
    paradas: 0,
    boxesMs: null,
    vueltasDesdeParada: null,
    velocidadMaxima: null,
    incidente: false,
    spline: 0.5,
    ...cambios,
  };
}

export function sala(cambios: Partial<EstadoSala> = {}): EstadoSala {
  return {
    codigo: CODIGO,
    estado: 'activa',
    sinDatosMs: null,
    pista: 'monza',
    layout: 'gp',
    tipo: 2,
    reinicios: 0,
    largadaVista: true,
    anterior: 0,
    autos: [auto()],
    ...cambios,
  };
}

/** Abre la sala con las rutas reales, contesta el primer pedido REST y devuelve lo dibujado. */
export async function mostrar(foto: RespuestaSala, consulta = '') {
  const stomp = stompFalso();
  TestBed.configureTestingModule({
    providers: [...appConfig.providers, provideHttpClientTesting(), stomp.proveedor],
  });
  const harness = await RouterTestingHarness.create(`/s/${CODIGO}${consulta}`);
  harness.detectChanges();
  const rest = TestBed.inject(HttpTestingController);
  rest.expectOne(`/api/salas/${CODIGO}/estado`).flush(foto);
  harness.detectChanges();
  const dom = harness.routeNativeElement!;
  return {
    dom,
    stomp,
    actualizar: () => harness.detectChanges(),
    texto: (selector: string) =>
      [...dom.querySelectorAll(selector)].map((e) => e.textContent!.replace(/\s+/g, ' ').trim()),
  };
}
