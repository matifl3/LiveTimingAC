/** Si el seguido se acerca o se aleja de sus vecinos, medido una vez por vuelta (rama 13). */
import { AutoEstado, EstadoSala } from './estado-sala';
import { vecinos } from './seguimiento';
import { TEXTOS } from './textos';

export type Lado = 'adelante' | 'atras';

interface Medicion {
  i: number;
  piloto: string;
  /** El intervalo de la última vuelta; null si la medición no fue válida. */
  anterior: number | null;
  /** Diferencia en ms con la vuelta previa; null sin dos mediciones válidas. */
  cambio: number | null;
}

export interface Tendencia {
  seguido: string | null;
  vueltas: number | null;
  adelante?: Medicion;
  atras?: Medicion;
}

export const SIN_TENDENCIA: Tendencia = { seguido: null, vueltas: null };

const CARRERA = 2;
const sirve = (fila: AutoEstado) => fila.estado !== 'boxes' && !fila.viejo;

/** Con cada foto: mide cuando las vueltas del seguido suben en 1 (RF-12, RF-14, RF-15). */
export function medir(estado: Tendencia, sala: EstadoSala, i: number): Tendencia {
  const fila = sala.autos.find((auto) => auto.i === i);
  if (sala.tipo !== CARRERA || !fila || fila.vueltas === null) {
    return SIN_TENDENCIA;
  }
  const seguido = `${i}:${fila.piloto}`;
  const anterior = estado.seguido === seguido ? estado : SIN_TENDENCIA;
  const subio = anterior.vueltas !== null && fila.vueltas === anterior.vueltas + 1;
  if (!subio && fila.vueltas !== anterior.vueltas) {
    return { seguido, vueltas: fila.vueltas };
  }
  const actuales = vecinos(sala.autos, i);
  const lado = (nombre: Lado): Medicion | undefined => {
    const vecino = actuales[nombre];
    if (!vecino) {
      return undefined;
    }
    const { i, piloto } = vecino.fila;
    const previa = anterior[nombre];
    const misma = previa && previa.i === i && previa.piloto === piloto ? previa : undefined;
    if (!subio) {
      return misma;
    }
    const valida = vecino.intervalo !== null && sirve(fila) && sirve(vecino.fila);
    const medido = valida ? vecino.intervalo : null;
    const antes = misma?.anterior ?? null;
    const cambio = medido !== null && antes !== null ? medido - antes : null;
    return { i, piloto, anterior: medido, cambio };
  };
  return { seguido, vueltas: fila.vueltas, adelante: lado('adelante'), atras: lado('atras') };
}

/** El texto de la tendencia (RF-12, RF-13). */
export function describir(lado: Lado, cambio: number | null): string {
  if (cambio === null) {
    return TEXTOS.sinDato;
  }
  if (Math.abs(cambio) < 100) {
    return TEXTOS.tendencia.sinCambios;
  }
  const verbos = TEXTOS.tendencia[lado];
  const segundos = (Math.round(Math.abs(cambio) / 100) / 10).toFixed(1);
  return TEXTOS.tendencia.porVuelta(cambio < 0 ? verbos.acerca : verbos.aleja, segundos);
}
