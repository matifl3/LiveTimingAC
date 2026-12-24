/** Las vueltas guardadas de una sala, como las manda `/vueltas` (RB-23). Los tiempos van en ms; null es sin dato. */
export interface VueltasSala {
  codigo: string;
  pista: string | null;
  layout: string | null;
  /** -1 desconocido, 0 práctica, 1 qualy, 2 carrera. */
  tipo: number;
  autos: VueltasAuto[];
}

export interface VueltasAuto {
  i: number;
  piloto: string;
  auto: string | null;
  /** La misma que `versionVueltas` en la foto. */
  version: number;
  /** La mediana de referencia (RB-22). */
  mediana: number | null;
  vueltas: Vuelta[];
}

export interface Vuelta {
  numero: number;
  tiempo: number | null;
  boxes: boolean;
  /** Si entra en el ritmo. */
  cuenta: boolean;
}

/** De una sala que no existe solo llega el estado. */
export type RespuestaVueltas = VueltasSala | { estado: 'inactiva' };
