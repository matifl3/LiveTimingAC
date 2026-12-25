# -*- coding: utf-8 -*-
"""Modulo `ac` FALSO: simula una carrera para correr la app fuera del juego.

Implementa solo las funciones que el lector espera (cuyos nombres reales todavia hay
que confirmar con el modo diagnostico) y las de interfaz que usa la ventana.
El tiempo lo avanza quien lo use, llamando a avanzar(dt).
"""
import math
import random
import sys

from acsys import CS

LARGO_PISTA = 5793.0  # metros

_PILOTOS = ['Lucia Ferraro', 'Tomas Ibarra', 'Marco Bellini', 'Ana Duarte', 'Kenji Mori',
            'Sofia Castro', 'Lars Holm', 'Diego Paredes', 'Elena Rusu', 'Joao Pires',
            'Martina Sosa', 'Felix Brandt', 'Nora Lindqvist', 'Iker Etxeberria', 'Hugo Lemaire',
            'Valentina Rossi', 'Pablo Medina', 'Greta Vogel', 'Rafael Nunez', 'Chloe Martin',
            'Bruno Acosta', 'Ines Correia', 'Oskar Nowak', 'Camila Rios', 'Dario Conti',
            'Mia Hansen', 'Gael Fontaine', 'Julia Weber', 'Nicolas Paz', 'Emma Novak']
_AUTOS = ['ks_ferrari_488_gt3', 'ks_audi_r8_lms', 'ks_mercedes_amg_gt3', 'ks_lamborghini_huracan_gt3',
          'ks_porsche_911_gt3_r_2016', 'ks_nissan_gtr_gt3', 'ks_mclaren_650_gt3', 'bmw_z4_gt3']

_sim = {
    'autos': [],
    'pista': 'ks_monza',
    'layout': '',
    'servidor': 'Servidor de prueba',
    'reloj': 0.0,
    'silencioso': False,
}
_ui = {'siguiente': 1, 'textos': {}, 'mostrar_ui': True}


def configurar(n_autos=20, pista='ks_monza', layout='', servidor='Servidor de prueba',
               desconectados=0, semilla=1, silencioso=False, mostrar_ui=False, largada=0):
    rnd = random.Random(semilla)
    _sim['pista'] = pista
    _sim['layout'] = layout
    _sim['servidor'] = servidor
    _sim['reloj'] = 0.0
    _sim['largada'] = largada
    _sim['silencioso'] = silencioso
    _ui['mostrar_ui'] = mostrar_ui
    autos = []
    for i in range(n_autos):
        desconectado = i >= n_autos - desconectados
        autos.append({
            'piloto': '' if desconectado else _PILOTOS[i % len(_PILOTOS)],
            'auto': _AUTOS[i % len(_AUTOS)],
            'conectado': not desconectado,
            'ritmo': 1.0 - rnd.random() * 0.035,   # factor de velocidad
            'dist': -(i + 1) * 9.0,                # metros recorridos (grilla escalonada)
            'vueltas': 0,
            'inicio_vuelta': 0.0,
            'ultima': 0,
            'mejor': 0,
            'termino': 0,
            'vel': 0.0,
            'pit_vuelta': rnd.randint(3, 8),
            'pit_hecho': False,
            'rnd': random.Random(semilla * 100 + i),
            'detencion': 0.0,                     # segundos parado en su box
        })
    if largada:
        for i in (1, 3):
            if i < len(autos):
                autos[i]['pit_vuelta'] = 1        # paran pronto, para verlo
    _sim['autos'] = autos


def _spline(a):
    return (a['dist'] / LARGO_PISTA) % 1.0


def _en_pitlane(a):
    s = _spline(a)
    if _sim['largada']:
        # Entra antes de la linea y sale despues: la salida desde la grilla no cae en el pit lane.
        return (s > 0.96 and a['vueltas'] == a['pit_vuelta']) or (s < 0.04 and a['vueltas'] == a['pit_vuelta'] + 1)
    return a['vueltas'] == a['pit_vuelta'] and not a['pit_hecho'] and (s > 0.96 or s < 0.04)


def _vel_objetivo(a):
    """km/h segun la zona de la pista: rectas rapidas, curvas lentas."""
    s = _spline(a)
    base = 180.0 + 120.0 * (0.5 + 0.5 * math.cos(s * 2 * math.pi * 5))
    if _en_pitlane(a):
        return 60.0
    return base * a['ritmo']


def _frenado(a, k, dt):
    """Con largada: la parada en boxes y el tercer auto, que queda detenido 30 s en la pista."""
    if _en_pitlane(a) and _spline(a) > 0.98 and a['detencion'] < 6.0:
        a['detencion'] += dt
        return True
    carrera = _sim['reloj'] - _sim['largada']
    return k == 2 and 20.0 <= carrera < 50.0


def avanzar(dt):
    _sim['reloj'] += dt
    # Antes de largar la grilla esta detenida.
    if _sim['reloj'] < _sim['largada']:
        return
    for k, a in enumerate(_sim['autos']):
        if _sim['largada'] and _frenado(a, k, dt):
            a['vel'] = 0.0
            continue
        if not a['conectado']:
            a['vel'] = 0.0
            continue
        objetivo = _vel_objetivo(a) * (0.98 + a['rnd'].random() * 0.04)
        a['vel'] += (objetivo - a['vel']) * min(1.0, dt * 2.0)
        antes = int(math.floor(a['dist'] / LARGO_PISTA))
        a['dist'] += a['vel'] / 3.6 * dt
        despues = int(math.floor(a['dist'] / LARGO_PISTA))
        if despues > antes and a['dist'] > 0:
            if a['vueltas'] == a['pit_vuelta']:
                a['pit_hecho'] = True
            ms = int((_sim['reloj'] - a['inicio_vuelta']) * 1000)
            a['vueltas'] += 1
            a['inicio_vuelta'] = _sim['reloj']
            if a['vueltas'] > 1:  # la primera "vuelta" es la salida desde la grilla
                a['ultima'] = ms
                if a['mejor'] == 0 or ms < a['mejor']:
                    a['mejor'] = ms


def _xyz(a):
    t = _spline(a) * 2 * math.pi
    x = 900.0 * math.cos(t) + 180.0 * math.cos(2 * t)
    z = 520.0 * math.sin(t) - 120.0 * math.sin(3 * t)
    return (x, 4.2, z)


def _orden():
    activos = [k for k, a in enumerate(_sim['autos']) if a['conectado']]
    return sorted(activos, key=lambda k: -_sim['autos'][k]['dist'])


# ------------------------------------------------------------ API de datos

def getCarsCount():
    return len(_sim['autos'])


def getCarLeaderboardPosition(car):
    orden = _orden()
    return orden.index(car) + 1 if car in orden else len(_sim['autos'])


def getCarRealTimeLeaderboardPosition(car):
    orden = _orden()
    return orden.index(car) if car in orden else len(_sim['autos']) - 1


def getCarState(car, campo):
    a = _sim['autos'][car]
    if campo == CS.SpeedKMH:
        return a['vel']
    if campo == CS.SpeedMS:
        return a['vel'] / 3.6
    if campo == CS.LapCount:
        return a['vueltas']
    if campo == CS.NormalizedSplinePosition:
        return _spline(a)
    if campo == CS.WorldPosition:
        return _xyz(a)
    if campo == CS.LapTime:
        return int((_sim['reloj'] - a['inicio_vuelta']) * 1000)
    if campo == CS.LastLap:
        return a['ultima']
    if campo == CS.BestLap:
        return a['mejor']
    if campo == CS.RaceFinished:
        return a['termino']
    raise ValueError('campo no simulado: {0!r}'.format(campo))


def isCarInPitline(car):
    return 1 if _en_pitlane(_sim['autos'][car]) else 0


def isCarInPit(car):
    return 0


def isConnected(car):
    return 1 if _sim['autos'][car]['conectado'] else 0


def getDriverName(car):
    return _sim['autos'][car]['piloto']


def getCarName(car):
    return _sim['autos'][car]['auto']


def getTrackName(car):
    return _sim['pista']


def getTrackConfiguration(car):
    return _sim['layout']


def getServerName():
    return _sim['servidor']


def getFocusedCar():
    return 0


def getTrackLength(car):
    return LARGO_PISTA


# ------------------------------------------------------------ log e interfaz

def log(msg):
    if not _sim['silencioso']:
        sys.stdout.write('[ac.log] ' + str(msg) + '\n')
        sys.stdout.flush()


def console(msg):
    log('(consola) ' + str(msg))


def _nuevo_id():
    _ui['siguiente'] += 1
    return _ui['siguiente']


def newApp(nombre):
    return _nuevo_id()


def addLabel(app, texto):
    k = _nuevo_id()
    _ui['textos'][k] = texto
    return k


def setText(control, texto):
    if _ui['textos'].get(control) != texto:
        _ui['textos'][control] = texto
        if _ui['mostrar_ui']:
            sys.stdout.write('[ventana] ' + str(texto) + '\n')
            sys.stdout.flush()


def cambiar_sesion(pista=None, layout=None, piloto=None):
    """Para probar la deteccion de cambios: piloto=(indice, nombre) simula alguien que entra."""
    if pista is not None:
        _sim['pista'] = pista
    if layout is not None:
        _sim['layout'] = layout
    if piloto is not None:
        a = _sim['autos'][piloto[0]]
        a['piloto'] = piloto[1]
        a['conectado'] = True


def textos_ventana():
    return [_ui['textos'][k] for k in sorted(_ui['textos'])]


def setSize(control, w, h):
    pass


def setPosition(control, x, y):
    pass


def setFontSize(control, tam):
    pass


def setFontColor(control, r, g, b, a):
    pass


def setTitle(control, titulo):
    pass


def setBackgroundOpacity(control, op):
    pass


def drawBorder(control, valor):
    pass


def setIconPosition(control, x, y):
    pass
