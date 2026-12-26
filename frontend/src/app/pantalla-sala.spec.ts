import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { appConfig } from './app.config';
import { auto, CODIGO, mostrar, sala } from './pantalla-falsa';
import { TEXTOS } from './textos';

/** Abre una URL con las rutas reales de la app y devuelve lo que se ve. */
async function abrir(url: string): Promise<string> {
  TestBed.configureTestingModule({
    providers: [...appConfig.providers, provideHttpClientTesting()],
  });
  const harness = await RouterTestingHarness.create(url);
  harness.detectChanges();
  return harness.routeNativeElement?.textContent?.trim() ?? '';
}

describe('Ruta de la sala', () => {
  it('con un código válido abre la sala', async () => {
    expect(await abrir('/s/0123456789abcdef')).toBe(TEXTOS.cargando);
  });

  it.each([
    [400, TEXTOS.linkInvalido],
    [500, TEXTOS.sinConexion],
    [429, TEXTOS.cargando],
  ])('si el pedido responde %i muestra «%s»', async (status, texto) => {
    TestBed.configureTestingModule({
      providers: [...appConfig.providers, provideHttpClientTesting()],
    });
    const harness = await RouterTestingHarness.create('/s/0123456789abcdef');
    harness.detectChanges();

    TestBed.inject(HttpTestingController)
      .expectOne('/api/salas/0123456789abcdef/estado')
      .flush(null, { status, statusText: 'error' });
    harness.detectChanges();

    expect(harness.routeNativeElement?.textContent?.trim()).toBe(texto);
  });

  it.each([
    ['la raíz', '/'],
    ['sin código', '/s'],
    ['un código corto', '/s/01234567'],
    ['un código largo', '/s/0123456789abcdef0'],
    ['mayúsculas', '/s/0123456789ABCDEF'],
    ['una letra que no es hexadecimal', '/s/0123456789abcdeg'],
    ['otra URL', '/otra/0123456789abcdef'],
    ['un código en la query', '/?codigo=0123456789abcdef'],
    ['un código como parámetro de matriz', '/otra;codigo=0123456789abcdef'],
    ['algo después del código', '/s/0123456789abcdef/x'],
  ])('muestraLinkInvalidoSinPedidos: %s', async (_caso, url) => {
    expect(await abrir(url)).toBe(TEXTOS.linkInvalido);
    TestBed.inject(HttpTestingController).expectNone(() => true);
  });
});

describe('Seguir a un piloto', () => {
  const autos = [auto(), auto({ i: 1, posicion: 2, piloto: 'Beto' })];
  const marcadas = (dom: Element) =>
    [...dom.querySelectorAll('tbody tr.seguido .piloto')].map((c) => c.textContent!.replace(/\s+/g, ' ').trim());

  async function abrir(consulta = '') {
    const pantalla = await mostrar(sala({ autos }), consulta);
    const tocar = async (selector: string) => {
      pantalla.dom.querySelector<HTMLElement>(selector)!.click();
      await new Promise((listo) => setTimeout(listo));
      pantalla.actualizar();
    };
    return { ...pantalla, tocar, url: () => TestBed.inject(Router).url };
  }

  it('seguir desde el panel pone ?piloto y marca la fila; dejar lo quita', async () => {
    const { dom, tocar, url } = await abrir();
    await tocar('tbody tr:nth-child(2)');

    await tocar('app-panel-piloto .seguir');
    expect(url()).toContain('?piloto=1');
    expect(marcadas(dom)).toEqual(['★ Beto']);

    await tocar('app-panel-piloto .seguir');
    expect(url()).not.toContain('piloto');
    expect(marcadas(dom)).toEqual([]);
  });

  it('abrir una dirección con ?piloto marca la fila', async () => {
    const { dom } = await abrir('?piloto=1');

    expect(marcadas(dom)).toEqual(['★ Beto']);
  });

  it('con un valor inválido muestra la sala sin marca y sin «link inválido»', async () => {
    const { dom } = await abrir('?piloto=01');

    expect(dom.querySelectorAll('tbody tr')).toHaveLength(2);
    expect(marcadas(dom)).toEqual([]);
  });
});

describe('Ver la sesión anterior', () => {
  const URL = `/api/salas/${CODIGO}/anterior`;
  const resultado = (numero: number, pista = 'spa') => ({
    numero,
    pista,
    layout: null,
    tipo: 1,
    cierre: null,
    autos: [],
  });

  async function abrir(cambios = {}, consulta = '') {
    const pantalla = await mostrar(sala({ anterior: 1, ...cambios }), consulta);
    const cliente = pantalla.stomp.clientes[0];
    cliente.conectar();
    const rest = TestBed.inject(HttpTestingController);
    const tocar = (selector: string) => {
      pantalla.dom.querySelector<HTMLElement>(selector)!.click();
      pantalla.actualizar();
    };
    const llega = (foto: object) => {
      cliente.mandar(foto);
      pantalla.actualizar();
    };
    const responder = (numero: number, pista?: string) => {
      rest.expectOne(URL).flush(resultado(numero, pista));
      pantalla.actualizar();
    };
    const viendo = () => pantalla.dom.querySelector('app-resultado-anterior') !== null;
    return { ...pantalla, cliente, tocar, llega, responder, viendo };
  }

  it('el botón está solo si hay un resultado', async () => {
    const { dom, llega } = await abrir({ anterior: 0 });
    expect(dom.querySelector('.ver-anterior')).toBeNull();

    llega(sala({ anterior: 1 }));
    expect(dom.querySelector('.ver-anterior')!.textContent!.trim()).toBe('Sesión anterior');
  });

  it('toma el lugar de la barra, la tabla y la descarga, y se puede volver', async () => {
    const { dom, tocar, responder, viendo } = await abrir();
    tocar('.ver-anterior');
    responder(1);

    expect(viendo()).toBe(true);
    for (const selector of ['app-barra-pista', '.sala > table']) {
      expect(dom.querySelector(selector), selector).toBeNull();
    }
    expect(dom.querySelector<HTMLElement>('app-descarga')!.hidden).toBe(true);

    tocar('app-resultado-anterior .volver');
    expect(viendo()).toBe(false);
    expect(dom.querySelector('.sala > table')).not.toBeNull();
    expect(dom.querySelector<HTMLElement>('app-descarga')!.hidden).toBe(false);
  });

  it('no corta una descarga en curso, y al volver se ve si falló', async () => {
    const { tocar, actualizar, texto } = await abrir();
    tocar('app-descarga button');
    const pedido = TestBed.inject(HttpTestingController).expectOne(`/api/salas/${CODIGO}/vueltas`);

    tocar('.ver-anterior');
    expect(pedido.cancelled).toBe(false);
    pedido.flush(null, { status: 500, statusText: 'error' });
    actualizar();
    tocar('app-resultado-anterior .volver');

    expect(texto('app-descarga .fallo')).toHaveLength(1);
  });

  it('cierra el panel y el feed, y conserva el seguimiento', async () => {
    const { dom, tocar, texto } = await abrir({}, '?piloto=0');
    tocar('.ver-eventos');
    tocar('.ver-anterior');
    expect(dom.querySelector('app-feed-eventos')).toBeNull();

    tocar('app-resultado-anterior .volver');
    tocar('tbody tr');
    expect(dom.querySelector('app-panel-piloto')).not.toBeNull();
    tocar('.ver-anterior');
    expect(dom.querySelector('app-panel-piloto')).toBeNull();
    expect(texto('app-barra-seguimiento').join()).toContain('Siguiendo a Ana');
  });

  it('si la sesión vuelve a cambiar muestra la nueva anterior', async () => {
    const { tocar, llega, responder, texto } = await abrir();
    tocar('.ver-anterior');
    responder(1);

    llega(sala({ anterior: 2, reinicios: 1 }));
    responder(2, 'monza');

    expect(texto('app-resultado-anterior h2')).toEqual(['Sesión anterior: Qualy · monza']);
  });

  it('con un corte de conexión conserva lo que muestra', async () => {
    const { cliente, actualizar, tocar, responder, texto } = await abrir();
    tocar('.ver-anterior');
    responder(1);

    cliente.cortar();
    actualizar();

    expect(texto('.aviso')).toEqual(['sin conexión, reintentando']);
    expect(texto('app-resultado-anterior h2')).toEqual(['Sesión anterior: Qualy · spa']);
  });

  it('con la sala inactiva se cierra, y no se abre sola cuando la sala vuelve', async () => {
    const { tocar, llega, viendo } = await abrir();
    tocar('.ver-anterior');

    llega({ estado: 'inactiva' });
    expect(viendo()).toBe(false);

    llega(sala({ anterior: 1 }));
    expect(viendo()).toBe(false);
  });

  it('con la sala llena se cierra', async () => {
    const { cliente, actualizar, tocar, viendo } = await abrir();
    tocar('.ver-anterior');

    cliente.rechazar('sala_llena');
    actualizar();
    expect(viendo()).toBe(false);
  });
});
