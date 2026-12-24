import { TestBed } from '@angular/core/testing';

import { GraficoRitmo, SerieDelGrafico } from './grafico-ritmo';
import { TEXTOS } from './textos';
import { Vuelta } from './vueltas-sala';

const vuelta = (numero: number, tiempo = 90000): Vuelta => ({
  numero,
  tiempo,
  boxes: false,
  cuenta: true,
});

describe('grafico-ritmo', () => {
  function dibujar(series: SerieDelGrafico[]) {
    const fixture = TestBed.createComponent(GraficoRitmo);
    fixture.componentRef.setInput('series', series);
    fixture.detectChanges();
    const dom: HTMLElement = fixture.nativeElement;
    const texto = (selector: string) =>
      [...dom.querySelectorAll(selector)].map((e) => e.textContent!.replace(/\s+/g, ' ').trim());
    const tocar = (clientX: number, clientY: number, tipo = 'pointerdown') => {
      const svg = dom.querySelector('svg')!;
      svg.getBoundingClientRect = () => ({ left: 0, top: 0, width: 300, height: 100 }) as DOMRect;
      svg.dispatchEvent(new MouseEvent(tipo, { clientX, clientY, bubbles: true }));
      fixture.detectChanges();
    };
    const cambiar = (nuevas: SerieDelGrafico[]) => {
      fixture.componentRef.setInput('series', nuevas);
      fixture.detectChanges();
    };
    return { dom, texto, tocar, cambiar };
  }

  const ana = { nombre: 'Ana', vueltas: [vuelta(1, 92000), vuelta(2, 90000), vuelta(4, 91000)] };
  const beto = { nombre: 'Beto', vueltas: [vuelta(1, 91500), vuelta(4, 90500)] };

  it('sin vueltas que cuenten lo dice', () => {
    const { dom, texto } = dibujar([{ nombre: 'Ana', vueltas: [] }]);

    expect(texto('.sin-vueltas')).toEqual([TEXTOS.grafico.sinVueltas]);
    expect(dom.querySelector('svg')).toBeNull();
  });

  it('dibuja los puntos, corta la línea y pone los extremos', () => {
    const { dom, texto } = dibujar([ana]);

    expect(dom.querySelectorAll('path.punto').length).toBe(3);
    // Las vueltas 1 y 2 van unidas; la 4 queda suelta.
    expect(dom.querySelectorAll('path.linea').length).toBe(1);
    expect(texto('.eje-tiempo span')).toEqual(['1:32.000', '1:30.000']);
    expect(texto('.eje-vuelta span')).toEqual(['1', '4']);
  });

  it('distingue las dos series por algo más que el color y las nombra', () => {
    const { dom, texto } = dibujar([ana, beto]);

    expect(texto('.leyenda li')).toEqual(['Ana', 'Beto']);
    const puntas = [0, 1].map((n) =>
      dom.querySelector(`.serie-${n} path.punto`)!.getAttribute('stroke-linecap'),
    );
    expect(puntas).toEqual(['round', 'square']);
    expect(dom.querySelector('.serie-1')!.classList).toContain('trazos');
  });

  it('al tocar o pasar el mouse muestra el punto más cercano', () => {
    const { texto, tocar } = dibujar([ana, beto]);
    expect(texto('.senalado')).toEqual(['']);

    tocar(0, 0);
    expect(texto('.senalado')).toEqual([TEXTOS.grafico.punto('Ana', 1, '1:32.000')]);
    tocar(300, 80, 'pointermove');
    expect(texto('.senalado')).toEqual([TEXTOS.grafico.punto('Beto', 4, '1:30.500')]);
  });

  it('con dos pilotos del mismo nombre muestra el punto de la serie tocada', () => {
    const { texto, tocar } = dibujar([ana, { ...beto, nombre: 'Ana' }]);

    tocar(300, 80);

    expect(texto('.senalado')).toEqual([TEXTOS.grafico.punto('Ana', 4, '1:30.500')]);
  });

  it('si el punto señalado deja de estar, se borra', () => {
    const { texto, tocar, cambiar } = dibujar([ana]);
    tocar(0, 0);

    cambiar([{ nombre: 'Ana', vueltas: [vuelta(9)] }]);

    expect(texto('.senalado')).toEqual(['']);
  });
});
