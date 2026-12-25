import { auto } from './pantalla-falsa';
import { actualizarSeguido, leerLugar, vecinos } from './seguimiento';

/** Tres autos en orden: Ana, Beto y Carla, en los lugares 4, 7 y 9. */
const filas = [
  auto({ i: 4, posicion: 1, piloto: 'Ana' }),
  auto({ i: 7, posicion: 2, piloto: 'Beto', intervalo: 800 }),
  auto({ i: 9, posicion: 3, piloto: 'Carla', intervalo: 1500 }),
];

describe('Seguimiento', () => {
  it('lee un lugar válido, y el primero si se repite', () => {
    expect(leerLugar('0')).toBe(0);
    expect(leerLugar('17')).toBe(17);
    expect(leerLugar(['3', '5'])).toBe(3);
  });

  it('ignora un lugar no válido', () => {
    for (const valor of [undefined, '', '07', '-1', '1.5', 'abc', ' 2', '1e3', ['x', '1']]) {
      expect(leerLugar(valor), String(valor)).toBeNull();
    }
  });

  it('sigue al piloto del lugar y recuerda su nombre', () => {
    expect(actualizarSeguido(null, 7, filas)).toEqual({
      seguido: { i: 7, piloto: 'Beto' },
      perdido: null,
    });
  });

  it('espera sin límite a que el lugar tenga piloto', () => {
    const vacio = { seguido: { i: 2, piloto: null }, perdido: null };
    expect(actualizarSeguido(null, 2, filas)).toEqual(vacio);
    expect(actualizarSeguido(null, 2, [auto({ i: 2, piloto: '' })])).toEqual(vacio);
    // Tras un reinicio el lugar puede quedar vacío: se conserva el nombre.
    const beto = { i: 7, piloto: 'Beto' };
    expect(actualizarSeguido(beto, 7, [])).toEqual({ seguido: beto, perdido: null });
  });

  it('deja de seguir si en el lugar aparece otro nombre', () => {
    expect(actualizarSeguido({ i: 7, piloto: 'Dario' }, 7, filas)).toEqual({
      seguido: null,
      perdido: 'Dario',
    });
  });

  it('cambiar de lugar no cuenta como cambio de piloto, y sin lugar no sigue a nadie', () => {
    const beto = { i: 7, piloto: 'Beto' };
    expect(actualizarSeguido(beto, 9, filas).seguido).toEqual({ i: 9, piloto: 'Carla' });
    expect(actualizarSeguido(beto, null, filas)).toEqual({ seguido: null, perdido: null });
  });

  it('da los vecinos de adelante y de atrás con su intervalo', () => {
    const { adelante, atras } = vecinos(filas, 7);
    expect(adelante).toMatchObject({ fila: { piloto: 'Ana' }, intervalo: 800 });
    expect(atras).toMatchObject({ fila: { piloto: 'Carla' }, intervalo: 1500 });
  });

  it('el líder y el último tienen un solo vecino', () => {
    expect(vecinos(filas, 4).adelante).toBeUndefined();
    expect(vecinos(filas, 4).atras?.fila.piloto).toBe('Beto');
    expect(vecinos(filas, 9).atras).toBeUndefined();
  });

  it('un seguido desconectado no tiene vecinos, y los desconectados no son vecinos', () => {
    const conUno = [...filas, auto({ i: 1, posicion: 4, estado: 'desconectado' })];
    expect(vecinos(conUno, 1)).toEqual({});
    expect(vecinos(conUno, 9).atras).toBeUndefined();
    expect(vecinos(filas, 99)).toEqual({});
  });
});
