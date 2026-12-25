import { AutoEstado } from './estado-sala';
import { auto, sala } from './pantalla-falsa';
import { describir, medir, SIN_TENDENCIA, Tendencia } from './tendencia';

interface Vuelta {
  vueltas?: number;
  /** Intervalo del seguido (con el de adelante) y del de atrás (con el seguido). */
  adelante?: number | null;
  atras?: number | null;
  cambios?: Partial<AutoEstado>[];
  tipo?: number;
}

/** Ana adelante, Beto seguido (lugar 1) y Carla atrás. */
function foto({ vueltas = 3, adelante = 1000, atras = 2000, cambios = [], tipo = 2 }: Vuelta = {}) {
  const autos = [
    auto({ i: 0, posicion: 1, piloto: 'Ana' }),
    auto({ i: 1, posicion: 2, piloto: 'Beto', vueltas, intervalo: adelante }),
    auto({ i: 2, posicion: 3, piloto: 'Carla', intervalo: atras }),
  ];
  return sala({ tipo, autos: autos.map((a, n) => ({ ...a, ...cambios[n] })) });
}

function correr(...fotos: Vuelta[]): Tendencia {
  return fotos.reduce((estado, f) => medir(estado, foto(f), 1), SIN_TENDENCIA);
}

/** La primera medición necesita ver subir las vueltas. */
const base: Vuelta[] = [{ vueltas: 3 }, { vueltas: 4, adelante: 1000, atras: 2000 }];
const cambios = (t: Tendencia) => [t.adelante?.cambio ?? null, t.atras?.cambio ?? null];

describe('Tendencia', () => {
  it('compara las dos últimas mediciones de cada lado', () => {
    expect(cambios(correr(...base))).toEqual([null, null]);
    expect(cambios(correr(...base, { vueltas: 5, adelante: 600, atras: 2500 }))).toEqual([-400, 500]);
  });

  it('entre vueltas conserva la última tendencia', () => {
    const conCambio = [...base, { vueltas: 5, adelante: 600 }];
    expect(cambios(correr(...conCambio, { vueltas: 5, adelante: 900 }))).toEqual([-400, 0]);
  });

  it.each([
    ['falta el intervalo', { adelante: null }],
    ['el seguido está en boxes', { cambios: [{}, { estado: 'boxes' as const }] }],
    ['el de adelante está en boxes', { cambios: [{ estado: 'boxes' as const }] }],
    ['el de adelante tiene dato viejo', { cambios: [{ viejo: true }] }],
    ['no es carrera', { tipo: 0 }],
  ])('no mide si %s', (_, mala: Vuelta) => {
    const estado = correr(...base, { vueltas: 5, ...mala }, { vueltas: 6, adelante: 500 });
    expect(estado.adelante?.cambio ?? null).toBeNull();
  });

  it('descarta el lado cuyo vecino cambia, también si vuelve', () => {
    const otro = { vueltas: 4, cambios: [{ i: 8, piloto: 'Dario' }] };
    const estado = correr(...base, otro, { vueltas: 5, adelante: 600, atras: 2500 });
    expect(cambios(estado)).toEqual([null, 500]);
  });

  it('descarta todo si las vueltas bajan o suben de a más de una', () => {
    expect(cambios(correr(...base, { vueltas: 6, adelante: 500 }))).toEqual([null, null]);
    expect(cambios(correr(...base, { vueltas: 1 }, { vueltas: 2 }))).toEqual([null, null]);
  });

  it('descarta todo al cambiar de seguido', () => {
    const otro = medir(correr(...base), foto({ vueltas: 5 }), 2);
    expect(cambios(otro)).toEqual([null, null]);
  });

  it('dice si se acerca o se aleja, de cada lado', () => {
    expect(describir('adelante', -400)).toBe('se acerca 0.4 s por vuelta');
    expect(describir('adelante', 1250)).toBe('se aleja 1.3 s por vuelta');
    expect(describir('atras', -400)).toBe('se le acerca 0.4 s por vuelta');
    expect(describir('atras', 400)).toBe('se le aleja 0.4 s por vuelta');
    expect(describir('adelante', null)).toBe('—');
  });

  it('con menos de 100 ms no hay cambios', () => {
    expect(describir('adelante', 99)).toBe('sin cambios');
    expect(describir('atras', -99)).toBe('sin cambios');
    expect(describir('adelante', 100)).toBe('se aleja 0.1 s por vuelta');
  });
});
