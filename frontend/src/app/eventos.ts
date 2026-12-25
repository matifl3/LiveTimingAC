/** El feed: lo que cambia entre dos estados de la sala (rama 13). Funciones puras. */
import { AutoEstado } from './estado-sala';
import { formatearTiempo } from './formatos';
import { Seguido } from './seguimiento';
import { TEXTOS } from './textos';

export interface Evento {
  id: number;
  /** Hora del navegador, en ms. */
  hora: number;
  i: number;
  piloto: string;
  texto: string;
}

/** Con qué se compara cada auto. */
interface Base {
  piloto: string;
  mejor: number | null;
  estado: AutoEstado['estado'];
  /** La última posición anotada. */
  registrada: number;
  candidata: { posicion: number; desde: number } | null;
}

export interface Registro {
  base: Map<number, Base> | null;
  /** La menor `mejor` vista en la sala; null sin ninguna. */
  minimo: number | null;
  porPiloto: Map<string, Evento[]>;
  siguiente: number;
}

export const SIN_EVENTOS: Registro = { base: null, minimo: null, porPiloto: new Map(), siguiente: 0 };

const ESPERA_MS = 3_000;
const TOPE = 50;

const inicial = (fila: AutoEstado): Base => ({
  piloto: fila.piloto,
  mejor: fila.mejor,
  estado: fila.estado,
  registrada: fila.posicion,
  candidata: null,
});

/** Compara las filas con la base y anota lo que cambió (RF-18, RF-19, RF-21). */
export function detectar(registro: Registro, filas: AutoEstado[], ahora: number): Registro {
  const porPiloto = new Map(registro.porPiloto);
  let siguiente = registro.siguiente;
  const anotar = ({ i, piloto }: AutoEstado, texto: string) => {
    const clave = `${i}:${piloto}`;
    const evento = { id: siguiente++, hora: ahora, i, piloto, texto };
    porPiloto.set(clave, [...(porPiloto.get(clave) ?? []), evento].slice(-TOPE));
  };
  const { eventos } = TEXTOS;

  const conTiempo = filas.flatMap((f) => (f.mejor === null ? [] : [f.mejor]));
  const menor = Math.min(...conTiempo);
  const base = new Map<number, Base>();
  for (const fila of filas) {
    const antes = registro.base?.get(fila.i);
    if (!antes || antes.piloto !== fila.piloto) {
      base.set(fila.i, inicial(fila));
      continue;
    }
    const { mejor, estado, posicion } = fila;
    if (mejor === menor && (registro.minimo === null || mejor < registro.minimo)) {
      anotar(fila, eventos.mejorSala(fila.piloto, formatearTiempo(mejor)));
    } else if (mejor !== null && antes.mejor !== null && mejor < antes.mejor) {
      anotar(fila, eventos.mejorPersonal(fila.piloto, formatearTiempo(mejor)));
    }
    if (antes.estado === 'en_pista' && estado === 'boxes') {
      anotar(fila, eventos.boxes(fila.piloto));
    }
    if (antes.estado !== 'desconectado' && estado === 'desconectado') {
      anotar(fila, eventos.desconectado(fila.piloto));
    }
    let { registrada, candidata } = antes;
    if (estado === 'desconectado') {
      // Pasa al final de la tabla: eso no es un cambio de posición.
      registrada = posicion;
      candidata = null;
    } else if (posicion === registrada) {
      candidata = null;
    } else if (candidata?.posicion !== posicion) {
      candidata = { posicion, desde: ahora };
    } else if (ahora - candidata.desde >= ESPERA_MS) {
      anotar(fila, eventos.posicion(fila.piloto, registrada, posicion));
      registrada = posicion;
      candidata = null;
    }
    base.set(fila.i, { piloto: fila.piloto, mejor, estado, registrada, candidata });
  }

  // Sin ningún tiempo en la sala se volvió a largar: el récord anterior ya no vale.
  const minimo = conTiempo.length ? Math.min(menor, registro.minimo ?? menor) : null;
  return { base, minimo, porPiloto, siguiente };
}

/** Cuándo vence la espera más próxima; null sin ningún cambio de posición pendiente. */
export function proximoVencimiento(registro: Registro): number | null {
  const desde = [...(registro.base?.values() ?? [])].flatMap((b) =>
    b.candidata ? [b.candidata.desde] : [],
  );
  return desde.length ? Math.min(...desde) + ESPERA_MS : null;
}

/** Conserva los eventos y olvida con qué comparar, tras un corte (RF-24). */
export function sinBase(registro: Registro): Registro {
  return { ...registro, base: null, minimo: null };
}

/** Del más nuevo al más viejo, todos o solo los del seguido (RF-20, RF-23). */
export function visibles(registro: Registro, solo: Seguido | null): Evento[] {
  const listas = solo
    ? [registro.porPiloto.get(`${solo.i}:${solo.piloto}`) ?? []]
    : [...registro.porPiloto.values()];
  return listas
    .flat()
    .sort((a, b) => b.id - a.id)
    .slice(0, TOPE);
}
