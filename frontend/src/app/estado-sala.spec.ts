import { AutoEstado, EstadoSala, RespuestaSala } from './estado-sala';

/** RC: los nombres son los del «Contrato hacia el navegador». Un campo de más o de menos no compila. */
describe('Contrato de EstadoSala', () => {
  const auto: Required<AutoEstado> = {
    i: 0,
    posicion: 1,
    piloto: 'Piloto',
    auto: null,
    vueltas: null,
    ultima: null,
    mejor: null,
    gapLider: null,
    intervalo: null,
    vueltasDoblado: null,
    estado: 'en_pista',
    viejo: false,
    mejorGlobal: false,
    mejorPersonal: false,
    ritmo: null,
    versionVueltas: 0,
    cambioPosicion: null,
    paradas: null,
    boxesMs: null,
    vueltasDesdeParada: null,
    velocidadMaxima: null,
    incidente: false,
    spline: null,
  };
  const sala: Required<EstadoSala> = {
    codigo: '0123456789abcdef',
    estado: 'activa',
    sinDatosMs: null,
    pista: null,
    layout: null,
    tipo: -1,
    reinicios: 0,
    largadaVista: false,
    anterior: 0,
    autos: [auto],
  };

  it('tiene los campos de la sala', () => {
    expect(Object.keys(sala)).toEqual([
      'codigo',
      'estado',
      'sinDatosMs',
      'pista',
      'layout',
      'tipo',
      'reinicios',
      'largadaVista',
      'anterior',
      'autos',
    ]);
  });

  it('tiene los campos de cada auto', () => {
    expect(Object.keys(auto)).toEqual(
      'i posicion piloto auto vueltas ultima mejor gapLider intervalo vueltasDoblado estado viejo mejorGlobal mejorPersonal ritmo versionVueltas cambioPosicion paradas boxesMs vueltasDesdeParada velocidadMaxima incidente spline'.split(
        ' ',
      ),
    );
  });

  it('una sala inactiva trae solo el estado', () => {
    const inactiva: RespuestaSala = { estado: 'inactiva' };

    expect(Object.keys(inactiva)).toEqual(['estado']);
  });
});
