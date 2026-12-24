import { TEXTOS } from './textos';
import { VueltasSala } from './vueltas-sala';

const conDos = (n: number) => String(n).padStart(2, '0');

const dia = (hoy: Date) => `${hoy.getFullYear()}-${conDos(hoy.getMonth() + 1)}-${conDos(hoy.getDate())}`;

/** `AAAA-MM-DDThh:mm:ss±hh:mm`, en la hora del navegador. */
function fechaConZona(hoy: Date): string {
  // getTimezoneOffset es positivo al oeste de Greenwich: el signo va al revés.
  const desfase = -hoy.getTimezoneOffset();
  const zona = `${desfase < 0 ? '-' : '+'}${conDos(Math.floor(Math.abs(desfase) / 60))}:${conDos(Math.abs(desfase) % 60)}`;
  return `${dia(hoy)}T${conDos(hoy.getHours())}:${conDos(hoy.getMinutes())}:${conDos(hoy.getSeconds())}${zona}`;
}

const tipoDe = (sala: VueltasSala) => (sala.tipo < 0 ? null : TEXTOS.tipos[sala.tipo]);

/** Una fila por vuelta, por piloto (y por auto si el nombre se repite) y número (RF-22). */
function filas(sala: VueltasSala) {
  return sala.autos
    .filter((auto) => auto.piloto)
    .sort((a, b) => a.piloto.localeCompare(b.piloto, 'es') || a.i - b.i)
    .flatMap(({ piloto, auto, vueltas }) =>
      [...vueltas]
        .sort((a, b) => a.numero - b.numero)
        .map(({ numero, tiempo, boxes, cuenta }) => ({ piloto, auto, numero, tiempo, boxes, cuenta })),
    );
}

/** Un texto como celda del CSV: escapado, y con un tabulador delante si Excel lo tomaría por fórmula. */
export function celda(texto: string): string {
  const formula = /^\s*[=+\-@]/.test(texto);
  const valor = formula ? `\t${texto}` : texto;
  return formula || /[;"\r\n]/.test(valor) ? `"${valor.replaceAll('"', '""')}"` : valor;
}

/** Con BOM para que Excel lea bien los acentos (RF-23). */
export function armarCsv(sala: VueltasSala, hoy: Date): string {
  const { archivo } = TEXTOS;
  const siNo = (valor: boolean) => (valor ? archivo.si : archivo.no);
  const lineas = [
    [archivo.pista, celda(sala.pista ?? '')],
    [archivo.layout, celda(sala.layout ?? '')],
    [archivo.tipo, tipoDe(sala) ?? ''],
    [archivo.descarga, fechaConZona(hoy)],
    [],
    archivo.columnas,
    ...filas(sala).map((f) => [
      celda(f.piloto),
      celda(f.auto ?? ''),
      f.numero,
      f.tiempo ?? '',
      siNo(f.boxes),
      siNo(f.cuenta),
    ]),
  ];
  return '\uFEFF' + lineas.map((linea) => linea.join(';') + '\r\n').join('');
}

export function armarJson(sala: VueltasSala, hoy: Date): string {
  const cabecera = {
    pista: sala.pista,
    layout: sala.layout,
    tipo: tipoDe(sala),
    descarga: fechaConZona(hoy),
  };
  return JSON.stringify({ ...cabecera, vueltas: filas(sala) }, null, 2);
}

/** `vueltas_<pista>_<tipo>_<AAAA-MM-DD_hhmm>.<extensión>`. */
export function nombreArchivo(sala: VueltasSala, hoy: Date, extension: 'csv' | 'json'): string {
  const { archivo } = TEXTOS;
  const partes = [
    archivo.prefijo,
    sala.pista || archivo.sinPista,
    tipoDe(sala)?.toLowerCase() ?? archivo.sinTipo,
    dia(hoy),
    conDos(hoy.getHours()) + conDos(hoy.getMinutes()),
  ];
  // Los que Windows no admite en un nombre de archivo.
  return `${partes.join('_').replace(/[<>:"/\\|?*\x00-\x1f]/g, '-')}.${extension}`;
}
