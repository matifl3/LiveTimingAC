/** La foto de una sala que existe, como la mandan REST y STOMP (RC). Los tiempos van en ms; null es sin dato. */
export interface EstadoSala {
  codigo: string;
  estado: 'activa' | 'sin_datos' | 'finalizada';
  /** null con la sala activa; si no, los ms desde el último paquete aceptado. */
  sinDatosMs: number | null;
  pista: string | null;
  layout: string | null;
  /** -1 desconocido, 0 práctica, 1 qualy, 2 carrera. */
  tipo: number;
  /** Cuántas veces se borró el plantel: si cambia, las vueltas ya no son las mismas. */
  reinicios: number;
  /** En carrera, si la sala vio la largada; si no, las ganadas y paradas se cuentan desde que la recibe. */
  largadaVista: boolean;
  autos: AutoEstado[];
}

/** Una fila de la tabla (RC). */
export interface AutoEstado {
  i: number;
  posicion: number;
  piloto: string;
  auto: string | null;
  vueltas: number | null;
  ultima: number | null;
  mejor: number | null;
  gapLider: number | null;
  intervalo: number | null;
  vueltasDoblado: number | null;
  estado: 'en_pista' | 'boxes' | 'desconectado';
  viejo: boolean;
  mejorGlobal: boolean;
  mejorPersonal: boolean;
  /** El ritmo en ms (RB-22); null sin ninguna vuelta que cuente. */
  ritmo: number | null;
  /** Cambia cuando cambian las vueltas guardadas del auto. */
  versionVueltas: number;
  /** Ganadas (negativo, perdidas); null fuera de carrera, igual que los tres de las paradas. */
  cambioPosicion: number | null;
  paradas: number | null;
  /** El tiempo en boxes de la última parada, corriendo si sigue en ella. */
  boxesMs: number | null;
  vueltasDesdeParada: number | null;
  /** En km/h. */
  velocidadMaxima: number | null;
  incidente: boolean;
  /** Dónde está en la vuelta, de 0 a 1. */
  spline: number | null;
}

/** De una sala que no existe solo llega el estado. */
export type RespuestaSala = EstadoSala | { estado: 'inactiva' };
