/** A quién se sigue y quiénes son sus vecinos en la tabla (rama 13). Funciones puras. */
import { AutoEstado } from './estado-sala';

/** El lugar que se sigue. `piloto` es null hasta ver a alguien en ese lugar. */
export interface Seguido {
  i: number;
  piloto: string | null;
}

/** Un auto vecino y su intervalo en ms con el seguido. */
export interface Vecino {
  fila: AutoEstado;
  intervalo: number | null;
}

/** El lugar de `?piloto=N`; null si no está o no es un lugar válido (RF-6). */
export function leerLugar(valor: string | string[] | undefined): number | null {
  const texto = Array.isArray(valor) ? valor[0] : valor;
  return texto !== undefined && /^(0|[1-9][0-9]*)$/.test(texto) ? Number(texto) : null;
}

/** `perdido` es el nombre que se dejó de seguir porque en su lugar hay otro (RF-8). */
export function actualizarSeguido(
  seguido: Seguido | null,
  lugar: number | null,
  filas: AutoEstado[],
): { seguido: Seguido | null; perdido: string | null } {
  if (lugar === null) {
    return { seguido: null, perdido: null };
  }
  const actual = seguido?.i === lugar ? seguido : { i: lugar, piloto: null };
  const nombre = filas.find((fila) => fila.i === lugar)?.piloto;
  // Sin nadie en el lugar, o sin nombre, se espera (RF-5).
  if (!nombre) {
    return { seguido: actual, perdido: null };
  }
  if (actual.piloto === null) {
    return { seguido: { i: lugar, piloto: nombre }, perdido: null };
  }
  return actual.piloto === nombre
    ? { seguido: actual, perdido: null }
    : { seguido: null, perdido: actual.piloto };
}

/** Los conectados de arriba y abajo. El intervalo del de atrás es el suyo con el seguido. */
export function vecinos(filas: AutoEstado[], i: number): { adelante?: Vecino; atras?: Vecino } {
  const conectados = filas
    .filter((fila) => fila.estado !== 'desconectado')
    .sort((a, b) => a.posicion - b.posicion);
  const indice = conectados.findIndex((fila) => fila.i === i);
  if (indice < 0) {
    return {};
  }
  const adelante = conectados[indice - 1];
  const atras = conectados[indice + 1];
  return {
    ...(adelante && { adelante: { fila: adelante, intervalo: conectados[indice].intervalo } }),
    ...(atras && { atras: { fila: atras, intervalo: atras.intervalo } }),
  };
}
