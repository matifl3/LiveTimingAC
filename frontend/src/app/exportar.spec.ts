import { armarCsv, armarJson, celda, nombreArchivo } from './exportar';
import { VueltasAuto, VueltasSala } from './vueltas-sala';

const corredor = (cambios: Partial<VueltasAuto> = {}): VueltasAuto => ({
  i: 0,
  piloto: 'Ana',
  auto: 'tcr',
  version: 1,
  mediana: 90000,
  vueltas: [{ numero: 1, tiempo: 90000, boxes: false, cuenta: true }],
  ...cambios,
});

const sala = (cambios: Partial<VueltasSala> = {}): VueltasSala => ({
  codigo: '0123456789abcdef',
  pista: 'monza',
  layout: 'gp',
  tipo: 0,
  autos: [corredor()],
  ...cambios,
});

/** Hora local fija, con la zona puesta a mano para que el test no dependa de la máquina. */
function fecha(desfase = 180): Date {
  const hoy = new Date(2026, 11, 24, 9, 5, 7);
  hoy.getTimezoneOffset = () => desfase;
  return hoy;
}

const lineas = (csv: string) => csv.slice(1).split('\r\n');

describe('exportar', () => {
  it('el CSV empieza con BOM, separa con punto y coma y termina las líneas con CRLF', () => {
    const csv = armarCsv(sala(), fecha());

    expect(csv.startsWith('\uFEFF')).toBe(true);
    expect(lineas(csv)).toEqual([
      'Pista;monza',
      'Layout;gp',
      'Tipo;Práctica',
      'Descarga;2026-12-24T09:05:07-03:00',
      '',
      'Piloto;Auto;Vuelta;Tiempo (ms);Boxes;Cuenta',
      'Ana;tcr;1;90000;no;sí',
      '',
    ]);
  });

  it('escribe la zona horaria a cada lado de Greenwich', () => {
    expect(lineas(armarCsv(sala(), fecha(-330)))[3]).toBe('Descarga;2026-12-24T09:05:07+05:30');
    expect(lineas(armarCsv(sala(), fecha(0)))[3]).toBe('Descarga;2026-12-24T09:05:07+00:00');
  });

  it('un dato que falta queda vacío en CSV y null en JSON', () => {
    const sinDatos = sala({
      pista: null,
      layout: null,
      tipo: -1,
      autos: [corredor({ auto: null, vueltas: [{ numero: 1, tiempo: null, boxes: true, cuenta: false }] })],
    });

    const csv = lineas(armarCsv(sinDatos, fecha()));
    expect([csv[0], csv[1], csv[2], csv[6]]).toEqual(['Pista;', 'Layout;', 'Tipo;', 'Ana;;1;;sí;no']);
    expect(JSON.parse(armarJson(sinDatos, fecha()))).toEqual({
      pista: null,
      layout: null,
      tipo: null,
      descarga: '2026-12-24T09:05:07-03:00',
      vueltas: [{ piloto: 'Ana', auto: null, numero: 1, tiempo: null, boxes: true, cuenta: false }],
    });
  });

  it('ordena por piloto, por auto si el nombre se repite y por número de vuelta', () => {
    const vueltas = (...numeros: number[]) =>
      numeros.map((numero) => ({ numero, tiempo: 90000, boxes: false, cuenta: true }));
    const autos = [
      corredor({ i: 2, piloto: 'Beto', auto: 'b', vueltas: vueltas(1) }),
      corredor({ i: 1, piloto: 'Ana', auto: 'segundo', vueltas: vueltas(1) }),
      corredor({ i: 0, piloto: 'Ana', auto: 'primero', vueltas: vueltas(2, 1) }),
      corredor({ i: 3, piloto: 'Álvaro', auto: 'c', vueltas: vueltas(1) }),
    ];

    const filas = JSON.parse(armarJson(sala({ autos }), fecha())).vueltas;

    expect(filas.map((f: { piloto: string; auto: string; numero: number }) => `${f.piloto} ${f.auto} ${f.numero}`))
      .toEqual(['Álvaro c 1', 'Ana primero 1', 'Ana primero 2', 'Ana segundo 1', 'Beto b 1']);
  });

  it('un auto sin nombre de piloto no se exporta', () => {
    const csv = armarCsv(sala({ autos: [corredor({ piloto: '' })] }), fecha());

    expect(lineas(csv).length).toBe(7);
  });

  it('sin vueltas deja la cabecera y los títulos', () => {
    const vacia = sala({ autos: [] });

    expect(lineas(armarCsv(vacia, fecha())).slice(5)).toEqual([
      'Piloto;Auto;Vuelta;Tiempo (ms);Boxes;Cuenta',
      '',
    ]);
    expect(JSON.parse(armarJson(vacia, fecha())).vueltas).toEqual([]);
  });

  it.each([
    ['Álvaro Núñez', 'Álvaro Núñez'],
    ['a;b', '"a;b"'],
    ['el "rayo"', '"el ""rayo"""'],
    ['dos\nlíneas', '"dos\nlíneas"'],
    ['=1+1', '"\t=1+1"'],
    ['+54', '"\t+54"'],
    ['-x', '"\t-x"'],
    ['@SUM(A1)', '"\t@SUM(A1)"'],
    ['   =1', '"\t   =1"'],
    ['=a"b', '"\t=a""b"'],
    ['Jean-Paul', 'Jean-Paul'],
  ])('escribe la celda %j', (texto, esperada) => {
    expect(celda(texto)).toBe(esperada);
  });

  it('protege de fórmulas también la pista, el layout y el auto', () => {
    const csv = armarCsv(sala({ pista: '=p', layout: '@l', autos: [corredor({ auto: '+a' })] }), fecha());

    expect(lineas(csv)[0]).toBe('Pista;"\t=p"');
    expect(lineas(csv)[1]).toBe('Layout;"\t@l"');
    expect(lineas(csv)[6]).toBe('Ana;"\t+a";1;90000;no;sí');
  });

  it('arma el nombre con la pista, el tipo y la fecha, sin caracteres que Windows rechace', () => {
    expect(nombreArchivo(sala(), fecha(), 'csv')).toBe('vueltas_monza_práctica_2026-12-24_0905.csv');
    expect(nombreArchivo(sala({ pista: 'a/b:c*?', tipo: 2 }), fecha(), 'json')).toBe(
      'vueltas_a-b-c--_carrera_2026-12-24_0905.json',
    );
    expect(nombreArchivo(sala({ pista: null, tipo: -1 }), fecha(), 'csv')).toBe(
      'vueltas_sala_sesion_2026-12-24_0905.csv',
    );
  });
});
