import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { AutoEstado, EstadoSala, RespuestaSala } from './estado-sala';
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

  it('grafica las vueltas que cuentan', async () => {
    const { dom, tocar, responder } = await abrir();
    tocar('tbody tr:nth-child(1)');

    responder(respuesta(historial()));

    expect(dom.querySelectorAll('app-grafico-ritmo path.punto').length).toBe(1);
  });

  const tres = [...dos, auto({ i: 2, posicion: 3, piloto: 'Carla' })];
  const beto = historial({ i: 1, piloto: 'Beto', version: 1 });

  async function comparando() {
    const pantalla = await abrir(tres);
    pantalla.tocar('tbody tr:nth-child(1)');
    pantalla.responder(respuesta(historial(), beto));
    const elegir = (valor: string) => {
      const select = pantalla.dom.querySelector('select')!;
      select.value = valor;
      select.dispatchEvent(new Event('change'));
      pantalla.actualizar();
    };
    elegir('1');
    const [cliente] = pantalla.stomp.clientes;
    cliente.conectar();
    const llega = (autos: typeof tres) => {
      cliente.mandar(sala({ autos }));
      pantalla.actualizar();
    };
    const series = () => pantalla.texto('app-grafico-ritmo .leyenda li');
    return { ...pantalla, elegir, llega, series };
  }

  it('se puede comparar con cualquier otro piloto de la tabla', async () => {
    const { texto, series, elegir, rest } = await comparando();

    expect(texto('select option')).toEqual([TEXTOS.panel.nadie, 'Beto', 'Carla']);
    expect(series()).toEqual(['Ana', 'Beto']);
    // Ya tenía las vueltas de Beto: no hace falta pedirlas.
    rest.expectNone(URL);

    elegir('');
    expect(series()).toEqual(['Ana']);
  });

  it('pide las vueltas cuando cambian las del comparado', async () => {
    const { llega, responder } = await comparando();

    llega([tres[0], { ...tres[1], versionVueltas: 2 }, tres[2]]);

    responder(respuesta(historial(), { ...beto, version: 2 }));
  });

  it('quita la comparación si el comparado desaparece, y no vuelve sola', async () => {
    const { llega, series } = await comparando();

    llega([tres[0], tres[2]]);
    expect(series()).toEqual(['Ana']);
    llega(tres);

    expect(series()).toEqual(['Ana']);
  });

  it('quita la comparación si cambia el piloto de ese auto', async () => {
    const { llega, series } = await comparando();

    llega([tres[0], { ...tres[1], piloto: 'Dani' }, tres[2]]);

    expect(series()).toEqual(['Ana']);
  });

  it('quita la comparación si se borra su historial', async () => {
    const { llega, series, responder } = await comparando();
    llega([tres[0], { ...tres[1], versionVueltas: 2 }, tres[2]]);

    responder(respuesta(historial()));

    expect(series()).toEqual(['Ana']);
  });

  it('compara con un piloto sin vueltas sin quitarlo', async () => {
    const { elegir, series } = await comparando();

    elegir('2');

    expect(series()).toEqual(['Ana', 'Carla']);
  });

  it('al pasar a mirar al comparado se quita la comparación', async () => {
    const { tocar, series } = await comparando();

    tocar('tbody tr:nth-child(2)');

    expect(series()).toEqual(['Beto']);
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

  async function abiertoEnAna() {
    const pantalla = await abrir();
    pantalla.tocar('tbody tr:nth-child(1)');
    pantalla.responder(respuesta(historial()));
    const [cliente] = pantalla.stomp.clientes;
    cliente.conectar();
    const llega = (foto: RespuestaSala) => {
      cliente.mandar(foto);
      pantalla.actualizar();
    };
    const hayPanel = () => pantalla.dom.querySelector('app-panel-piloto') !== null;
    return { ...pantalla, cliente, llega, hayPanel };
  }

  const cierres: [string, EstadoSala | RespuestaSala][] = [
    ['la sala pasa a inactiva', { estado: 'inactiva' }],
    ['la sala se reinicia', sala({ autos: dos, reinicios: 1 })],
    ['cambia el piloto del auto', sala({ autos: [auto({ piloto: 'Carla' }), dos[1]] })],
    ['la fila desaparece', sala({ autos: [dos[1]] })],
  ];

  it.each(cierres)('se cierra cuando %s', async (_, foto) => {
    const { llega, hayPanel, dom } = await abiertoEnAna();

    llega(foto);

    expect(hayPanel()).toBe(false);
    expect(dom.querySelector('tr.abierta')).toBeNull();
  });

  it('cerrado solo, no se vuelve a abrir cuando la sala vuelve a ser la de antes', async () => {
    const { llega, hayPanel } = await abiertoEnAna();
    llega(sala({ autos: [dos[1]] }));

    llega(sala({ autos: dos }));

    expect(hayPanel()).toBe(false);
  });

  it('se cierra con la sala llena', async () => {
    const { cliente, hayPanel, actualizar } = await abiertoEnAna();

    cliente.rechazar('sala_llena');
    actualizar();

    expect(hayPanel()).toBe(false);
  });

  it('sigue abierto, con lo que mostraba, si se corta la conexión', async () => {
    const { cliente, texto, actualizar } = await abiertoEnAna();

    cliente.cortar();
    actualizar();

    expect(texto('app-panel-piloto h2')).toEqual(['Ana']);
    expect(texto('app-panel-piloto .vuelta').length).toBe(3);
  });

  it('sigue abierto si el piloto se desconecta', async () => {
    const { llega, hayPanel } = await abiertoEnAna();

    llega(sala({ autos: [auto({ estado: 'desconectado', posicion: 2 }), dos[1]] }));

    expect(hayPanel()).toBe(true);
  });

  it('si el pedido falla y no hay nada que mostrar, avisa', async () => {
    const { texto, tocar, rest, actualizar } = await abrir();
    tocar('tbody tr:nth-child(1)');

    rest.expectOne(URL).flush(null, { status: 500, statusText: 'error' });
    actualizar();

    expect(texto('app-panel-piloto .aviso')).toEqual([TEXTOS.sinConexion]);
  });
});

describe('panel-piloto: datos de carrera', () => {
  async function abrir(fila: Partial<AutoEstado>, cambios: Partial<EstadoSala> = {}) {
    const pantalla = await mostrar(sala({ autos: [auto(fila)], ...cambios }));
    pantalla.dom.querySelector<HTMLElement>('tbody tr')!.click();
    pantalla.actualizar();
    return pantalla;
  }

  it('muestra las paradas, la última y la velocidad máxima', async () => {
    const { texto } = await abrir({
      paradas: 2,
      boxesMs: 65400,
      vueltasDesdeParada: 3,
      velocidadMaxima: 247,
    });

    expect(texto('app-panel-piloto .carrera div')).toEqual([
      'Paradas 2',
      'Última en boxes 1:05.400',
      'Vueltas desde la última 3',
      'Velocidad máxima 247 km/h',
    ]);
    expect(texto('app-panel-piloto .nota')).toEqual([]);
  });

  it('sin paradas ni velocidad muestra 0 y —', async () => {
    const { texto } = await abrir({ paradas: 0 });

    expect(texto('app-panel-piloto .carrera div')).toEqual([
      'Paradas 0',
      'Última en boxes —',
      'Vueltas desde la última —',
      'Velocidad máxima —',
    ]);
  });

  it('sin largada vista aclara desde cuándo se cuenta', async () => {
    const { texto } = await abrir({}, { largadaVista: false });

    expect(texto('app-panel-piloto .nota')).toEqual([TEXTOS.panel.sinLargada]);
  });

  it('en práctica deja solo la velocidad máxima', async () => {
    const { texto } = await abrir(
      { paradas: null, velocidadMaxima: 180 },
      { tipo: 0, largadaVista: false },
    );

    expect(texto('app-panel-piloto .carrera div')).toEqual(['Velocidad máxima 180 km/h']);
    expect(texto('app-panel-piloto .nota')).toEqual([]);
  });
});
