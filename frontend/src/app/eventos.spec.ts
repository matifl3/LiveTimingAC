import { AutoEstado } from './estado-sala';
import { detectar, proximoVencimiento, Registro, SIN_EVENTOS, sinBase, visibles } from './eventos';
import { auto } from './pantalla-falsa';

const ana = (c: Partial<AutoEstado> = {}) => auto({ i: 0, posicion: 1, piloto: 'Ana', mejor: 90_000, ...c });
const beto = (c: Partial<AutoEstado> = {}) => auto({ i: 1, posicion: 2, piloto: 'Beto', mejor: 91_000, ...c });

/** Aplica cada estado en el instante dado, partiendo de Ana primera y Beto segundo. */
function correr(...pasos: [number, AutoEstado[]][]): Registro {
  return pasos.reduce(
    (r, [ms, filas]) => detectar(r, filas, ms),
    detectar(SIN_EVENTOS, [ana(), beto()], 0),
  );
}

const textos = (r: Registro) => visibles(r, null).map((e) => e.texto);
const cambiados = [ana({ posicion: 2 }), beto({ posicion: 1 })];

describe('Eventos', () => {
  it('el primer estado es la base y no genera eventos', () => {
    expect(textos(correr())).toEqual([]);
  });

  it('distingue la mejor vuelta de la sala de la mejor personal', () => {
    expect(textos(correr([1, [ana(), beto({ mejor: 89_500 })]]))).toEqual([
      'Beto: mejor vuelta de la sala 1:29.500',
    ]);
    expect(textos(correr([1, [ana(), beto({ mejor: 90_500 })]]))).toEqual([
      'Beto: mejor personal 1:30.500',
    ]);
  });

  it('la primera vuelta con tiempo de la sala también cuenta', () => {
    const sin = [ana({ mejor: null }), beto({ mejor: null })];
    const r = detectar(detectar(SIN_EVENTOS, sin, 0), [ana(), beto({ mejor: null })], 1);
    expect(textos(r)).toEqual(['Ana: mejor vuelta de la sala 1:30.000']);
  });

  it('si dos bajan el récord a la vez, solo el más rápido tiene la mejor de la sala', () => {
    const sin = [ana({ mejor: null }), beto({ mejor: null })];
    const r = detectar(detectar(SIN_EVENTOS, sin, 0), [ana({ mejor: 95_000 }), beto({ mejor: 96_200 })], 1);
    expect(textos(r)).toEqual(['Ana: mejor vuelta de la sala 1:35.000']);
  });

  it('tras volver a largar, la primera vuelta con tiempo vuelve a contar', () => {
    const sin = [ana({ mejor: null }), beto({ mejor: null })];
    const r = correr([1, sin], [2, [ana({ mejor: 95_000 }), beto({ mejor: null })]]);
    expect(textos(r)).toEqual(['Ana: mejor vuelta de la sala 1:35.000']);
  });

  it('avisa la entrada a boxes solo desde en pista', () => {
    const enBoxes = [ana({ estado: 'boxes' }), beto()];
    expect(textos(correr([1, enBoxes]))).toEqual(['Ana entró a boxes']);
    const desconectado = [ana({ estado: 'desconectado' }), beto()];
    expect(textos(correr([1, desconectado], [2, enBoxes]))).toEqual(['Ana se desconectó']);
  });

  it('un desconectado no genera cambio de posición, y el que sube sí', () => {
    const filas = [beto({ posicion: 1 }), ana({ posicion: 2, estado: 'desconectado' })];
    expect(textos(correr([1000, filas], [4000, filas]))).toEqual(['Beto: de 2.º a 1.º', 'Ana se desconectó']);
  });

  it('anota el cambio de posición recién a los 3 s', () => {
    expect(textos(correr([1000, cambiados], [3999, cambiados]))).toEqual([]);
    const r = correr([1000, cambiados], [4000, cambiados]);
    expect(textos(r)).toEqual(['Beto: de 2.º a 1.º', 'Ana: de 1.º a 2.º']);
    expect(visibles(r, null)[0].hora).toBe(4000);
  });

  it('no anota nada si vuelve a la posición registrada', () => {
    const r = correr([1000, cambiados], [2000, [ana(), beto()]], [9000, [ana(), beto()]]);
    expect(textos(r)).toEqual([]);
    expect(proximoVencimiento(r)).toBeNull();
  });

  it('una tercera posición reinicia la espera', () => {
    const tercera = [ana({ posicion: 3 }), beto({ posicion: 1 })];
    const r = correr([1000, cambiados], [3000, tercera], [5000, tercera]);
    expect(textos(r)).toEqual(['Beto: de 2.º a 1.º']);
    expect(proximoVencimiento(r)).toBe(6000);
    expect(textos(detectar(r, tercera, 6000))[0]).toBe('Ana: de 1.º a 3.º');
  });

  it('un piloto nuevo en un lugar no genera eventos', () => {
    const otro = [ana({ piloto: 'Dario', mejor: 80_000, estado: 'boxes' }), beto()];
    expect(textos(correr([1, otro]))).toEqual([]);
  });

  it('sin base no compara con lo anterior y conserva los eventos', () => {
    const boxes = [ana({ estado: 'boxes' }), beto()];
    const r = sinBase(correr([1, boxes]));
    expect(textos(detectar(r, [ana({ mejor: 80_000 }), beto({ estado: 'boxes' })], 2))).toEqual([
      'Ana entró a boxes',
    ]);
  });

  it('guarda 50 por piloto, muestra 50 y filtra por el seguido', () => {
    let r = correr([1, [ana(), beto({ estado: 'boxes' })]]);
    for (let n = 0; n < 60; n++) {
      r = detectar(r, [ana({ estado: 'boxes' }), beto({ estado: 'boxes' })], n);
      r = detectar(r, [ana(), beto({ estado: 'boxes' })], n);
    }
    expect(visibles(r, null)).toHaveLength(50);
    expect(visibles(r, { i: 0, piloto: 'Ana' })).toHaveLength(50);
    expect(visibles(r, { i: 1, piloto: 'Beto' }).map((e) => e.texto)).toEqual(['Beto entró a boxes']);
  });
});
