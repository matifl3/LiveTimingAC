import { formatearCambio, formatearGap, formatearTiempo } from './formatos';
import { TEXTOS } from './textos';

describe('formateaTiempos', () => {
  it.each([
    [83456, '1:23.456'],
    [723456, '12:03.456'],
    [59999, '0:59.999'],
    [60000, '1:00.000'],
    [5, '0:00.005'],
  ])('%i ms es %s', (ms, texto) => {
    expect(formatearTiempo(ms)).toBe(texto);
  });

  it.each([null, 0])('%s es sin dato', (ms) => {
    expect(formatearTiempo(ms)).toBe(TEXTOS.sinDato);
  });
});

describe('formateaGaps', () => {
  it.each([
    [1234, '+1.2'],
    [1250, '+1.3'],
    [83400, '+83.4'],
    [0, '+0.0'],
  ])('%i ms es %s', (ms, texto) => {
    expect(formatearGap(ms)).toBe(texto);
  });

  it('sin dato', () => {
    expect(formatearGap(null)).toBe(TEXTOS.sinDato);
  });

  it.each([
    [1, '+1 vuelta'],
    [2, '+2 vueltas'],
  ])('doblado %i es %s, en lugar del tiempo', (vueltas, texto) => {
    expect(formatearGap(null, vueltas)).toBe(texto);
  });
});

describe('formatearCambio', () => {
  it.each([
    [2, '↑2'],
    [-1, '↓1'],
    [0, ''],
    [null, ''],
  ])('%s es «%s»', (cambio, texto) => {
    expect(formatearCambio(cambio)).toBe(texto);
  });
});
