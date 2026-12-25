import { auto, mostrar, sala } from './pantalla-falsa';

describe('barra-pista', () => {
  const autos = [
    auto({ i: 0, posicion: 1, piloto: 'Ana', spline: 0.25 }),
    auto({ i: 1, posicion: 2, piloto: 'Beto', spline: 0.9 }),
    auto({ i: 2, posicion: 3, piloto: 'Carla', estado: 'boxes' }),
    auto({ i: 3, posicion: 4, piloto: 'Dani', estado: 'desconectado' }),
    auto({ i: 4, posicion: 5, piloto: 'Eli', spline: null }),
  ];
  const marcas = (dom: Element) => [...dom.querySelectorAll<HTMLElement>('app-barra-pista button')];

  it('en carrera dibuja cada auto en pista según su avance, con su posición', async () => {
    const { dom, texto } = await mostrar(sala({ autos }));

    expect(texto('app-barra-pista button')).toEqual(['1', '2']);
    expect(marcas(dom).map((m) => m.style.left)).toEqual(['25%', '90%']);
    expect(marcas(dom)[0].getAttribute('aria-label')).toBe('Ana');
  });

  it.each([0, 1, -1])('con tipo %s no se muestra', async (tipo) => {
    const { dom } = await mostrar(sala({ tipo, autos }));

    expect(dom.querySelector('app-barra-pista')).toBeNull();
  });

  it('destaca al seguido', async () => {
    const { dom } = await mostrar(sala({ autos }), '?piloto=1');

    expect(marcas(dom).map((m) => m.classList.contains('seguido'))).toEqual([false, true]);
  });

  it('tocar un auto abre su panel', async () => {
    const { dom, texto, actualizar } = await mostrar(sala({ autos }));

    marcas(dom)[1].click();
    actualizar();

    expect(texto('app-panel-piloto h2')).toEqual(['Beto']);
  });
});
