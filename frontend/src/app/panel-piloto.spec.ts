import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { auto, CODIGO, mostrar, sala } from './pantalla-falsa';
import { TEXTOS } from './textos';
import { VueltasAuto, VueltasSala } from './vueltas-sala';

const URL = `/api/salas/${CODIGO}/vueltas`;

function historial(cambios: Partial<VueltasAuto> = {}): VueltasAuto {
  return {
    i: 0,
    piloto: 'Ana',
    auto: 'tcr',
    version: 1,
    mediana: 91000,
    vueltas: [
      { numero: 1, tiempo: 90000, boxes: false, cuenta: true },
      { numero: 2, tiempo: 130000, boxes: true, cuenta: false },
      { numero: 3, tiempo: null, boxes: false, cuenta: false },
    ],
    ...cambios,
  };
}

const respuesta = (...autos: VueltasAuto[]): VueltasSala => ({
  codigo: CODIGO,
  pista: 'monza',
  layout: 'gp',
  tipo: 2,
  autos,
});

const dos = [auto(), auto({ i: 1, posicion: 2, piloto: 'Beto', auto: 'gt3' })];

describe('panel-piloto', () => {
  async function abrir(autos = dos) {
    const pantalla = await mostrar(sala({ autos }));
    const rest = TestBed.inject(HttpTestingController);
    const tocar = (selector: string) => {
      pantalla.dom.querySelector<HTMLElement>(selector)!.click();
      pantalla.actualizar();
    };
    const responder = (datos: VueltasSala) => {
      rest.expectOne(URL).flush(datos);
      pantalla.actualizar();
    };
    return { ...pantalla, rest, tocar, responder };
  }

  it('no hay panel ni pedido de vueltas hasta tocar una fila', async () => {
    const { dom, rest } = await abrir();

    expect(dom.querySelector('app-panel-piloto')).toBeNull();
    rest.expectNone(URL);
  });

  it('al tocar la fila muestra el piloto, el auto, la mediana y sus vueltas', async () => {
    const { texto, tocar, responder } = await abrir();

    tocar('tbody tr:nth-child(1) .vueltas');
    expect(texto('app-panel-piloto .cargando')).toEqual([TEXTOS.cargando]);
    responder(respuesta(historial()));

    expect(texto('app-panel-piloto h2')).toEqual(['Ana']);
    expect(texto('app-panel-piloto .del-auto')).toEqual(['tcr']);
    expect(texto('app-panel-piloto .mediana')).toEqual([`${TEXTOS.panel.mediana} 1:31.000`]);
    expect(texto('app-panel-piloto .vuelta')).toEqual([
      `3 — ${TEXTOS.panel.noCuenta}`,
      `2 2:10.000 ${TEXTOS.panel.marcaBoxes} ${TEXTOS.panel.noCuenta}`,
      '1 1:30.000',
    ]);
  });

  it('el nombre es un botón, para abrir sin mouse', async () => {
    const { dom, tocar, rest } = await abrir();

    expect(dom.querySelector('tbody .piloto button')).not.toBeNull();
    tocar('tbody .piloto button');

    rest.expectOne(URL);
  });

  it('tocar otra fila cambia de piloto y hay un solo panel', async () => {
    const { dom, texto, tocar, responder } = await abrir();
    tocar('tbody tr:nth-child(1)');
    responder(respuesta(historial()));

    tocar('tbody tr:nth-child(2)');

    expect(dom.querySelectorAll('app-panel-piloto').length).toBe(1);
    expect(texto('app-panel-piloto h2')).toEqual(['Beto']);
    expect(texto('tbody tr.abierta .piloto')).toEqual(['Beto']);
  });

  it('el botón cierra el panel', async () => {
    const { dom, tocar, responder } = await abrir();
    tocar('tbody tr:nth-child(1)');
    responder(respuesta(historial()));

    tocar('app-panel-piloto .cerrar');

    expect(dom.querySelector('app-panel-piloto')).toBeNull();
    expect(dom.querySelector('tr.abierta')).toBeNull();
  });

  it('sin vueltas lo dice y deja el panel abierto', async () => {
    const { texto, tocar, responder } = await abrir();
    tocar('tbody tr:nth-child(1)');

    responder(respuesta());

    expect(texto('app-panel-piloto .sin-vueltas')).toEqual([TEXTOS.panel.sinVueltas]);
    expect(texto('app-panel-piloto .mediana')).toEqual([`${TEXTOS.panel.mediana} —`]);
  });

  it('agrega las vueltas nuevas cuando la foto avisa que cambiaron', async () => {
    const { texto, tocar, responder, stomp, actualizar, rest } = await abrir();
    tocar('tbody tr:nth-child(1)');
    responder(respuesta(historial()));
    stomp.clientes[0].conectar();

    stomp.clientes[0].mandar(sala({ autos: [auto({ versionVueltas: 1, ultima: 1 })] }));
    actualizar();
    rest.expectNone(URL);
    stomp.clientes[0].mandar(sala({ autos: [auto({ versionVueltas: 2 })] }));
    actualizar();
    responder(
      respuesta(
        historial({ version: 2, vueltas: [{ numero: 4, tiempo: 89000, boxes: false, cuenta: true }] }),
      ),
    );

    expect(texto('app-panel-piloto .vuelta')).toEqual(['4 1:29.000']);
  });

  it('si el pedido falla y no hay nada que mostrar, avisa', async () => {
    const { texto, tocar, rest, actualizar } = await abrir();
    tocar('tbody tr:nth-child(1)');

    rest.expectOne(URL).flush(null, { status: 500, statusText: 'error' });
    actualizar();

    expect(texto('app-panel-piloto .aviso')).toEqual([TEXTOS.sinConexion]);
  });
});
