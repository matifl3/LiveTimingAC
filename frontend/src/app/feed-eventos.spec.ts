import { auto, mostrar, sala } from './pantalla-falsa';
import { TEXTOS } from './textos';

const ana = (c = {}) => auto({ i: 0, posicion: 1, piloto: 'Ana', ...c });
const beto = (c = {}) => auto({ i: 1, posicion: 2, piloto: 'Beto', ...c });
const autos = [ana(), beto()];

async function abrir(consulta = '') {
  const pantalla = await mostrar(sala({ autos }), consulta);
  const [cliente] = pantalla.stomp.clientes;
  cliente.conectar();
  const esperar = async () => {
    await new Promise((listo) => setTimeout(listo));
    pantalla.actualizar();
  };
  const llega = async (cambios: Parameters<typeof sala>[0]) => {
    cliente.mandar(sala({ autos, ...cambios }));
    await esperar();
  };
  const tocar = async (selector: string) => {
    pantalla.dom.querySelector<HTMLElement>(selector)!.click();
    await esperar();
  };
  const eventos = () => pantalla.texto('app-feed-eventos li .que');
  const abiertos = () => [
    pantalla.dom.querySelectorAll('app-feed-eventos').length,
    pantalla.dom.querySelectorAll('app-panel-piloto').length,
  ];
  return { ...pantalla, llega, tocar, eventos, abiertos };
}

describe('feed-eventos', () => {
  it('sin eventos lo dice, y se cierra', async () => {
    const { tocar, texto, abiertos } = await abrir();

    await tocar('.ver-eventos');
    expect(texto('app-feed-eventos .vacio')).toEqual([TEXTOS.feed.sinEventos]);
    await tocar('app-feed-eventos .cerrar');

    expect(abiertos()).toEqual([0, 0]);
  });

  it('muestra los eventos del más nuevo al más viejo, con su hora', async () => {
    const { tocar, llega, eventos, texto } = await abrir();

    await llega({ autos: [ana({ estado: 'boxes' }), beto()] });
    await llega({ autos: [ana({ estado: 'boxes' }), beto({ estado: 'desconectado' })] });
    await tocar('.ver-eventos');

    expect(eventos()).toEqual(['Beto se desconectó', 'Ana entró a boxes']);
    expect(texto('app-feed-eventos li time')[0]).toMatch(/^\d\d:\d\d:\d\d$/);
    expect(texto('app-feed-eventos .solo')).toEqual([]);
  });

  it('marca los del seguido, filtra por él y vuelve a mostrar todos al dejarlo', async () => {
    const { tocar, llega, eventos, texto } = await abrir('?piloto=1');
    await llega({ autos: [ana({ estado: 'boxes' }), beto({ estado: 'boxes' })] });
    await tocar('.ver-eventos');
    expect(texto('app-feed-eventos li.seguido .que')).toEqual(['Beto entró a boxes']);

    await tocar('app-feed-eventos .solo input');
    expect(texto('app-feed-eventos .solo')).toEqual(['Solo Beto']);
    expect(eventos()).toEqual(['Beto entró a boxes']);

    await tocar('app-barra-seguimiento .seguido button');
    expect(eventos()).toEqual(['Beto entró a boxes', 'Ana entró a boxes']);
  });

  it('el feed y el panel comparten el lugar: abrir uno cierra el otro', async () => {
    const { tocar, abiertos } = await abrir();

    await tocar('tbody tr:nth-child(1)');
    await tocar('.ver-eventos');
    expect(abiertos()).toEqual([1, 0]);
    await tocar('tbody tr:nth-child(1)');

    expect(abiertos()).toEqual([0, 1]);
  });

  it('cerrado solo al quedar la sala inactiva, no vuelve a abrirse', async () => {
    const { tocar, abiertos, stomp, actualizar, llega } = await abrir();
    await tocar('.ver-eventos');

    stomp.clientes[0].mandar({ estado: 'inactiva' });
    await new Promise((listo) => setTimeout(listo));
    actualizar();
    expect(abiertos()).toEqual([0, 0]);
  });
});
