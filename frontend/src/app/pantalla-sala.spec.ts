import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { appConfig } from './app.config';
import { auto, mostrar, sala } from './pantalla-falsa';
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
