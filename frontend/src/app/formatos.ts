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

/** Las posiciones ganadas (`↑2`) o perdidas (`↓1`); vacío si no cambió o no hay dato. */
export function formatearCambio(cambio: number | null): string {
  return cambio ? `${cambio > 0 ? '↑' : '↓'}${Math.abs(cambio)}` : '';
}

/** Segundos con un decimal (`+1.2`). Un auto doblado muestra las vueltas en lugar del tiempo (RF-9, RF-3). */
export function formatearGap(ms: number | null, vueltasDoblado: number | null = null): string {
  if (vueltasDoblado !== null) {
    return TEXTOS.vueltasDoblado(vueltasDoblado);
  }
  // Se redondea en décimas enteras: (1250 / 1000).toFixed(1) daría 1.3, pero 1150 daría 1.1.
  return ms === null ? TEXTOS.sinDato : `+${(Math.round(ms / 100) / 10).toFixed(1)}`;
}
