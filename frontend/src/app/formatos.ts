import { TEXTOS } from './textos';

/** `m:ss.mmm`; los minutos crecen sin tope. null y 0 son sin dato (RF-9). */
export function formatearTiempo(ms: number | null): string {
  if (!ms) {
    return TEXTOS.sinDato;
  }
  const minutos = Math.floor(ms / 60_000);
  const segundos = ((ms % 60_000) / 1000).toFixed(3).padStart(6, '0');
  return `${minutos}:${segundos}`;
}
