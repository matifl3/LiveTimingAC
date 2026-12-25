/** Todos los textos de la interfaz (RF-9, C13). */
export const TEXTOS = {
  sinDato: '—',

  linkInvalido: 'link inválido',
  cargando: 'cargando',
  sinConexion: 'sin conexión, reintentando',
  salaLlena: 'sala llena',
  salaInactiva: 'sala no activa, esperando datos',
  sinPilotos: 'sin pilotos todavía',

  activa: 'Activa',
  finalizada: 'Finalizada',
  sinDatos: (segundos: number) => `sin datos hace ${segundos} s`,

  tipos: { [-1]: '—', 0: 'Práctica', 1: 'Qualy', 2: 'Carrera' } as Record<number, string>,

  columnas: {
    posicion: 'Pos',
    piloto: 'Piloto',
    auto: 'Auto',
    vueltas: 'Vueltas',
    ultima: 'Última',
    mejor: 'Mejor',
    ritmo: 'Ritmo',
    gapLider: 'Gap',
    intervalo: 'Intervalo',
    estado: 'Estado',
  },
  panel: {
    cerrar: 'Cerrar',
    mediana: 'Mediana',
    boxes: 'Boxes',
    marcaBoxes: 'B',
    noCuenta: 'no cuenta',
    sinVueltas: 'sin vueltas todavía',
    comparar: 'Comparar con',
    nadie: 'nadie',
  },
  grafico: {
    titulo: 'Gráfico de ritmo',
    sinVueltas: 'sin vueltas para graficar',
    punto: (piloto: string, vuelta: number, tiempo: string) => `${piloto}, vuelta ${vuelta}: ${tiempo}`,
  },
  descarga: {
    csv: 'Descargar CSV',
    json: 'Descargar JSON',
    seBorran: 'Las vueltas se borran al cambiar de sesión',
    fallo: 'la descarga falló, probá de nuevo',
  },
  /** Lo que se escribe dentro de los archivos que se descargan. */
  archivo: {
    pista: 'Pista',
    layout: 'Layout',
    tipo: 'Tipo',
    descarga: 'Descarga',
    columnas: ['Piloto', 'Auto', 'Vuelta', 'Tiempo (ms)', 'Boxes', 'Cuenta'],
    si: 'sí',
    no: 'no',
    prefijo: 'vueltas',
    sinPista: 'sala',
    sinTipo: 'sesion',
  },
  seguimiento: {
    seguir: 'Seguir',
    dejar: 'Dejar de seguir',
    marca: '★',
  },
  tendencia: {
    sinCambios: 'sin cambios',
    adelante: { acerca: 'se acerca', aleja: 'se aleja' },
    atras: { acerca: 'se le acerca', aleja: 'se le aleja' },
    porVuelta: (verbo: string, segundos: string) => `${verbo} ${segundos} s por vuelta`,
  },
  eventos: {
    mejorSala: (piloto: string, tiempo: string) => `${piloto}: mejor vuelta de la sala ${tiempo}`,
    mejorPersonal: (piloto: string, tiempo: string) => `${piloto}: mejor personal ${tiempo}`,
    boxes: (piloto: string) => `${piloto} entró a boxes`,
    posicion: (piloto: string, antes: number, ahora: number) => `${piloto}: de ${antes}.º a ${ahora}.º`,
    desconectado: (piloto: string) => `${piloto} se desconectó`,
  },
  estadosAuto: { en_pista: 'En pista', boxes: 'Boxes', desconectado: 'Desconectado' },
  vueltasDoblado: (vueltas: number) => `+${vueltas} ${vueltas === 1 ? 'vuelta' : 'vueltas'}`,
};
