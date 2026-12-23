import { formatearTiempo } from './formatos';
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
