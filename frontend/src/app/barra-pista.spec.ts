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
    expect(marcas(dom)[0].getAttribute('aria-label')).toBe('1 Ana');
    expect(marcas(dom)[0].title).toBe('1 Ana');
  });

  it.each([0, 1, -1])('con tipo %s no se muestra', async (tipo) => {
    const { dom } = await mostrar(sala({ tipo, autos }));

    expect(dom.querySelector('app-barra-pista')).toBeNull();
  });

  it('destaca al seguido', async () => {
    const { dom } = await mostrar(sala({ autos }), '?piloto=1');

    expect(marcas(dom).map((m) => m.classList.contains('seguido'))).toEqual([false, true]);
  });

  it('al cruzar la meta o pasarse, el botón es el mismo y no se anima', async () => {
    const vuelta = (ana: number, beto: number, vueltas: number) =>
      sala({
        autos: [
          auto({ i: 0, posicion: 2, piloto: 'Ana', spline: ana, vueltas }),
          auto({ i: 1, posicion: 1, piloto: 'Beto', spline: beto }),
        ],
      });
    const { dom, stomp, actualizar } = await mostrar(vuelta(0.99, 0.5, 1));
    stomp.clientes[0].conectar();
    const llega = (foto: object) => {
      stomp.clientes[0].mandar(foto);
      actualizar();
    };
    const [primero, segundo] = marcas(dom);
    primero.focus();

    llega(vuelta(0.01, 0.52, 2));

    expect(marcas(dom)).toEqual([primero, segundo]);
    expect(document.activeElement).toBe(primero);
    expect(marcas(dom).map((m) => m.classList.contains('salto'))).toEqual([true, false]);

    llega(vuelta(0.03, 0.54, 2));

    expect(primero.classList.contains('salto')).toBe(false);
  });

  it('tocar un auto abre su panel', async () => {
    const { dom, texto, actualizar } = await mostrar(sala({ autos }));

    marcas(dom)[1].click();
    actualizar();

    expect(texto('app-panel-piloto h2')).toEqual(['Beto']);
  });
});
