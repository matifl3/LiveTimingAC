import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';

import { RespuestaSala } from './estado-sala';
import { visibles } from './eventos';
import { auto, sala } from './pantalla-falsa';
import { ServicioSala, Problema } from './servicio-sala';
import { ServicioSeguimiento } from './servicio-seguimiento';

const ana = (c = {}) => auto({ i: 0, posicion: 1, piloto: 'Ana', ...c });
const beto = (c = {}) => auto({ i: 1, posicion: 2, piloto: 'Beto', ...c });
const normal = () => sala({ autos: [ana(), beto()] });
const enBoxes = (c = {}) => sala({ autos: [ana({ estado: 'boxes' }), beto()], ...c });

function crear() {
  const falso = {
    foto: signal<RespuestaSala | null>(null),
    problema: signal<Problema | null>(null),
  };
  TestBed.configureTestingModule({
    providers: [
      provideRouter([{ path: '**', children: [] }]),
      { provide: ServicioSala, useValue: falso },
      ServicioSeguimiento,
    ],
  });
  const seguimiento = TestBed.inject(ServicioSeguimiento);
  const router = TestBed.inject(Router);
  const navegar = vi.spyOn(router, 'navigateByUrl');
  const llega = (foto: RespuestaSala) => {
    falso.foto.set(foto);
    TestBed.tick();
  };
  const problema = (p: Problema | null) => {
    falso.problema.set(p);
    TestBed.tick();
  };
  const textos = () => visibles(seguimiento.registro(), null).map((e) => e.texto);
  return { seguimiento, router, navegar, llega, problema, textos };
}

describe('Servicio de seguimiento', () => {
  beforeEach(() => vi.useFakeTimers({ now: 0 }));
  afterEach(() => vi.useRealTimers());

  it('seguir y dejar de seguir cambian la dirección sin sumar historial', async () => {
    const { seguimiento, router, navegar, llega } = crear();
    llega(normal());

    seguimiento.seguir(beto());
    await vi.advanceTimersByTimeAsync(0);
    expect(router.url).toBe('/?piloto=1');
    expect(seguimiento.seguido()).toEqual({ i: 1, piloto: 'Beto' });

    seguimiento.dejar();
    await vi.advanceTimersByTimeAsync(0);
    expect(router.url).toBe('/');
    expect(seguimiento.seguido()).toBeNull();
    for (const llamada of navegar.mock.calls) {
      expect(llamada[1]).toEqual({ replaceUrl: true });
    }
  });

  it('si el lugar pasa a otro nombre, deja de seguir y avisa hasta que se cierre', async () => {
    const { seguimiento, router, llega } = crear();
    llega(normal());
    seguimiento.seguir(beto());
    TestBed.tick();

    llega(sala({ reinicios: 1, autos: [ana(), beto({ piloto: 'Dario' })] }));
    await vi.advanceTimersByTimeAsync(0);

    expect(seguimiento.seguido()).toBeNull();
    expect(seguimiento.aviso()).toBe('Beto');
    expect(router.url).toBe('/');
    seguimiento.cerrarAviso();
    expect(seguimiento.aviso()).toBeNull();
  });

  it('conserva el seguimiento tras un reinicio y una interrupción', () => {
    const { seguimiento, llega, problema } = crear();
    llega(normal());
    seguimiento.seguir(beto());

    problema('sin_conexion');
    llega({ estado: 'inactiva' });
    problema(null);
    llega(sala({ reinicios: 1, autos: [] }));
    llega(normal());

    expect(seguimiento.seguido()).toEqual({ i: 1, piloto: 'Beto' });
  });

  it('anota los eventos y el cambio de posición a los 3 s sin otra foto', () => {
    const { llega, textos } = crear();
    llega(normal());
    llega(sala({ autos: [ana({ posicion: 2 }), beto({ posicion: 1 })] }));
    expect(textos()).toEqual([]);

    vi.advanceTimersByTime(3000);

    expect(textos()).toEqual(['Beto: de 2.º a 1.º', 'Ana: de 1.º a 2.º']);
  });

  it.each<Problema>(['sin_conexion', 'sala_llena'])(
    'no anota lo que cambió durante %s, ni con la foto anterior',
    (corte) => {
      const { llega, problema, textos } = crear();
      llega(normal());
      problema(corte);
      // Al reconectar, el problema se borra antes de que llegue una foto nueva.
      problema(null);
      llega(enBoxes());

      expect(textos()).toEqual([]);
      llega(normal());
      llega(enBoxes());
      expect(textos()).toEqual(['Ana entró a boxes']);
    },
  );

  it('la foto que llega antes de reconectar sirve de base', () => {
    const { llega, problema, textos } = crear();
    llega(normal());
    problema('sin_conexion');
    llega(normal());
    problema(null);
    llega(enBoxes());

    expect(textos()).toEqual(['Ana entró a boxes']);
  });

  it('no anota lo que cambió durante un silencio, y conserva los eventos', () => {
    const { llega, textos } = crear();
    llega(normal());
    llega(enBoxes());
    llega(enBoxes({ estado: 'sin_datos', sinDatosMs: 4000 }));
    llega(sala({ autos: [ana({ estado: 'desconectado' }), beto()] }));

    expect(textos()).toEqual(['Ana entró a boxes']);
  });

  it.each([
    ['un reinicio', () => sala({ reinicios: 1 }) as RespuestaSala],
    ['la sala inactiva', () => ({ estado: 'inactiva' }) as RespuestaSala],
  ])('vacía el feed con %s', (_, foto) => {
    const { llega, textos } = crear();
    llega(normal());
    llega(enBoxes());

    llega(foto());

    expect(textos()).toEqual([]);
  });

  it('mide la tendencia del seguido y la descarta en una interrupción', () => {
    const { seguimiento, llega, problema } = crear();
    const vuelta = (vueltas: number, intervalo: number) =>
      sala({ autos: [ana(), beto({ vueltas, intervalo })] });
    llega(vuelta(3, 1000));
    seguimiento.seguir(beto());
    TestBed.tick();
    llega(vuelta(4, 1000));
    llega(vuelta(5, 700));
    expect(seguimiento.tendencia().adelante?.cambio).toBe(-300);

    problema('sin_conexion');

    expect(seguimiento.tendencia().adelante).toBeUndefined();
  });
});
