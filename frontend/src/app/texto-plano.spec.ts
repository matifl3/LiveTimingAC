import { auto, mostrar, sala } from './pantalla-falsa';

describe('pantalla-sala: nombres como texto', () => {
  it('muestra el HTML de un nombre tal cual, sin interpretarlo', async () => {
    const malo = '<b>x</b>';
    const { dom, texto } = await mostrar(
      sala({ pista: malo, layout: malo, autos: [auto({ piloto: malo, auto: malo })] }),
    );

    expect(texto('tbody .piloto')).toEqual([malo]);
    expect(texto('tbody .auto')).toEqual([malo]);
    expect(texto('header .pista')).toEqual([malo]);
    expect(dom.querySelector('b')).toBeNull();
  });
});
