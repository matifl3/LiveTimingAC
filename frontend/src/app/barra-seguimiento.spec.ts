import { AutoEstado } from './estado-sala';
import { auto, mostrar, sala } from './pantalla-falsa';

const ana = auto({ i: 0, posicion: 1, piloto: 'Ana' });
const beto = (c: Partial<AutoEstado> = {}) =>
  auto({ i: 1, posicion: 2, piloto: 'Beto', intervalo: 800, ...c });
const carla = auto({ i: 2, posicion: 3, piloto: 'Carla', intervalo: 1500 });
const tres = [ana, beto(), carla];

async function abrir(consulta: string, autos = tres, tipo = 2) {
  const pantalla = await mostrar(sala({ autos, tipo }), consulta);
  const [cliente] = pantalla.stomp.clientes;
  cliente.conectar();
  const llega = async (cambios: Parameters<typeof sala>[0]) => {
    cliente.mandar(sala({ autos, tipo, ...cambios }));
    await new Promise((listo) => setTimeout(listo));
    pantalla.actualizar();
  };
  const barra = (selector: string) => pantalla.texto(`app-barra-seguimiento ${selector}`);
  return { ...pantalla, llega, barra };
}

describe('barra-seguimiento', () => {
  it('sin seguimiento no muestra nada', async () => {
    const { barra } = await abrir('');

    expect(barra('p')).toEqual([]);
    expect(barra('li')).toEqual([]);
  });

  it('muestra a quién se sigue y deja de seguirlo', async () => {
    const { barra, dom, actualizar } = await abrir('?piloto=1');
    expect(barra('.seguido span')).toEqual(['Siguiendo a Beto']);

    dom.querySelector<HTMLElement>('app-barra-seguimiento .seguido button')!.click();
    await new Promise((listo) => setTimeout(listo));
    actualizar();

    expect(barra('.seguido')).toEqual([]);
  });

  it('con el lugar vacío espera', async () => {
    const { barra } = await abrir('?piloto=9');

    expect(barra('.seguido span')).toEqual(['esperando al lugar 9']);
  });

  it('avisa que dejó de seguir, hasta cerrarlo', async () => {
    const { barra, llega, dom, actualizar } = await abrir('?piloto=1');

    await llega({ autos: [ana, beto({ piloto: 'Dario' }), carla] });

    expect(barra('.aviso span')).toEqual(['dejaste de seguir a Beto: hay otro piloto en su lugar']);
    dom.querySelector<HTMLElement>('app-barra-seguimiento .aviso button')!.click();
    actualizar();
    expect(barra('.aviso')).toEqual([]);
  });

  it('en carrera muestra los dos vecinos con su intervalo y tendencia', async () => {
    const { barra, llega } = await abrir('?piloto=1');
    expect(barra('li')).toEqual(['Adelante: Ana +0.8 · —', 'Atrás: Carla +1.5 · —']);

    await llega({ autos: [ana, beto({ vueltas: 4 }), carla] });
    await llega({ autos: [ana, beto({ vueltas: 5, intervalo: 400 }), carla] });

    expect(barra('li')).toEqual([
      'Adelante: Ana +0.4 · se acerca 0.4 s por vuelta',
      'Atrás: Carla +1.5 · sin cambios',
    ]);
  });

  it('el líder solo tiene el de atrás', async () => {
    const { barra } = await abrir('?piloto=0');

    expect(barra('li')).toEqual(['Atrás: Beto +0.8 · —']);
  });

  it('en práctica no muestra vecinos', async () => {
    const { barra } = await abrir('?piloto=1', tres, 0);

    expect(barra('.seguido span')).toEqual(['Siguiendo a Beto']);
    expect(barra('li')).toEqual([]);
  });
});
