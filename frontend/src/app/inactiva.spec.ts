import { mostrar, sala } from './pantalla-falsa';
import { TEXTOS } from './textos';

describe('pantalla-sala: sala inactiva', () => {
  it('muestra el aviso y no la tabla', async () => {
    const { dom } = await mostrar({ estado: 'inactiva' });

    expect(dom.textContent!.trim()).toBe(TEXTOS.salaInactiva);
    expect(dom.querySelector('table')).toBeNull();
  });

  it('sin conexión conserva la tabla atenuada', async () => {
    const { dom, stomp, actualizar, texto } = await mostrar(sala());
    stomp.clientes[0].conectar();

    stomp.clientes[0].cortar();
    actualizar();

    expect(texto('.aviso')).toEqual([TEXTOS.sinConexion]);
    expect(dom.querySelector('.atenuada table')).not.toBeNull();
  });

  it('con sala llena no muestra la tabla', async () => {
    const { dom, stomp, actualizar } = await mostrar(sala());
    stomp.clientes[0].conectar();

    stomp.clientes[0].rechazar('sala_llena');
    actualizar();

    expect(dom.textContent!.trim()).toBe(TEXTOS.salaLlena);
  });
});
