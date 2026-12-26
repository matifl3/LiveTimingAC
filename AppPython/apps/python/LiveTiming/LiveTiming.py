# -*- coding: utf-8 -*-
"""LiveTiming para Assetto Corsa: lee todos los autos y los manda por UDP.

Python 3.3 embebido en AC: sin f-strings, sin type hints, solo stdlib.
"""
import sys
import os
import time

APP_NOMBRE = 'LiveTiming'
APP_DIR = os.path.dirname(os.path.abspath(__file__))
STDLIB_DIR = os.path.join(APP_DIR, 'stdlib64')

# stdlib64 primero: ahi va _socket.pyd de Python 3.3 x64. Solo sirve en 3.3 (el
# Python de AC); en otra version (pruebas en la PC) se usa el _socket propio.
_rutas = [APP_DIR]
if sys.version_info[:2] == (3, 3):
    _rutas.insert(0, STDLIB_DIR)
for _p in _rutas:
    if _p not in sys.path:
        sys.path.insert(0, _p)

from lt import lector
from lt import config as lt_config
from lt.emisor import Emisor
from lt.ventana import Ventana

try:
    _reloj = time.monotonic
except AttributeError:
    _reloj = time.time

# Las pruebas fuera del juego pueden pisar valores de config.ini con este dict.
CONFIG_OVERRIDES = None

HEARTBEAT_SESION = 5.0  # s: reenvio de "sesion" aunque no cambie (UDP puede perderlo)
TIMEOUT_ACK = 5.0       # s sin ack -> "Sin conexion"
INTERVALO_DIAG = 15.0   # s entre volcados de valores reales (modo diagnostico)
VOLCADOS_DIAG = 3

_cfg = None
_lector = None
_emisor = None
_ventana = None
_acum = 0.0
_t0 = None
_firma_sesion = None
_ultima_sesion = None
_autos = 0
_diag_hechos = 0
_diag_proximo = 0.0
_errores = {}


def _log_excepcion(donde, e):
    n = _errores.get(donde, 0) + 1
    _errores[donde] = n
    if n == 1 or n % 500 == 0:
        detalle = repr(e)
        try:
            import traceback
            detalle = traceback.format_exc()
        except Exception:
            pass
        lector.log('Excepcion en {0} (vez {1}): {2}'.format(donde, n, detalle))


def _diag_entorno():
    lector.log('DIAG python {0}'.format(sys.version))
    lector.log('DIAG app_dir {0}'.format(APP_DIR))
    lector.log('DIAG stdlib64 existe={0} contenido={1}'.format(
        os.path.isdir(STDLIB_DIR), os.listdir(STDLIB_DIR) if os.path.isdir(STDLIB_DIR) else []))
    for nombre in ('socket', '_socket', 'mmap', 'struct', 'json', 'traceback'):
        try:
            m = __import__(nombre)
            lector.log('DIAG import {0}: OK ({1})'.format(nombre, getattr(m, '__file__', 'builtin')))
        except Exception as e:
            lector.log('DIAG import {0}: FALLA {1!r}'.format(nombre, e))


# ------------------------------------------------------------------ ciclo de AC

def acMain(ac_version):
    global _cfg, _lector, _emisor, _ventana, _t0, _diag_proximo
    try:
        lector.log('Iniciando (AC {0})'.format(ac_version))
        _t0 = _reloj()
        _cfg = lt_config.cargar(APP_DIR, CONFIG_OVERRIDES, log=lector.log)
        lt_config.escribir_link(APP_DIR, _cfg.link, lector.log)
        lector.log('Link de la sala: ' + _cfg.link)
        _lector = lector.Lector()
        if _cfg.diagnostico:
            _diag_entorno()
            _lector.diagnostico_api()
            _diag_proximo = 3.0  # primer volcado de valores a los 3 s (autos ya cargados)
        _emisor = Emisor(_cfg.host, _cfg.port, _cfg.sala, lt_config.aleatorio_hex(4),
                         _cfg.max_bytes, lector.log)
        _emisor.abrir()
    except Exception as e:
        _log_excepcion('acMain', e)
    try:
        _ventana = Ventana(_lector or lector.Lector(), APP_NOMBRE, _cfg.link if _cfg else '?',
                           bool(_cfg and _cfg.link_temporal))
    except Exception as e:
        _log_excepcion('ventana', e)
    return APP_NOMBRE


def acUpdate(deltaT):
    global _acum
    try:
        _acum += deltaT
        if _cfg is None or _acum < _cfg.intervalo:
            return
        _acum = 0.0
        _tick()
    except Exception as e:
        _log_excepcion('acUpdate', e)


def acShutdown():
    try:
        if _emisor is not None:
            lector.log('Cerrando: enviados={0} acks={1}'.format(_emisor.enviados, _emisor.acks))
            _emisor.cerrar()
        if _lector is not None:
            _lector.cerrar()
    except Exception as e:
        _log_excepcion('acShutdown', e)


# ------------------------------------------------------------------ trabajo cada intervalo

def _tick():
    ahora = _reloj() - _t0
    if _emisor is not None:
        _emisor.reintentar()
        _emisor.leer_acks()
        _quizas_enviar_sesion(ahora)
        ts = int(ahora * 1000)
        autos = _lector.leer_autos()
        _emisor.enviar('timing', {'ts': ts}, autos)
    _actualizar_ventana()
    _quizas_diagnostico(ahora)
    if _cfg.diagnostico and _emisor is not None:
        _lector.diagnostico_fin(ts, autos)


def _quizas_enviar_sesion(ahora):
    """Manda "sesion" si cambio algo (pista, layout, tipo, autos o sus pilotos) o cada 5 s."""
    global _firma_sesion, _ultima_sesion, _autos
    s = _lector.leer_sesion()
    _autos = len(s['autos'])
    firma = (s['pista'], s['layout'], s['tipo'],
             tuple((a['piloto'], a['auto']) for a in s['autos']))
    cambio = firma != _firma_sesion
    if cambio or _ultima_sesion is None or ahora - _ultima_sesion >= HEARTBEAT_SESION:
        if cambio and _firma_sesion is not None:
            lector.log('Cambio de sesion: pista={0} layout={1} tipo={2} autos={3}'.format(
                s['pista'], s['layout'], s['tipo'], _autos))
        campos = dict(s)
        del campos['autos']
        _emisor.enviar('sesion', campos, s['autos'])
        _firma_sesion = firma
        _ultima_sesion = ahora


def _estado_conexion():
    """(conectado, detalle corto para la ventana)."""
    if _emisor is None or _emisor.sock is None:
        return False, (_emisor and _emisor.causa) or 'UDP no disponible'
    sin_ack = _emisor.segundos_sin_ack()
    if sin_ack is None:
        return False, 'esperando ack'
    if sin_ack > TIMEOUT_ACK:
        return False, 'sin ack hace {0} s'.format(int(sin_ack))
    return True, ''


def _actualizar_ventana():
    if _ventana is None:
        return
    conectado, detalle = _estado_conexion()
    enviados = _emisor.enviados if _emisor else 0
    acks = _emisor.acks if _emisor else 0
    _ventana.actualizar(conectado, detalle, enviados, acks, _autos)


def _quizas_diagnostico(ahora):
    global _diag_hechos, _diag_proximo
    if not _cfg.diagnostico or _diag_hechos >= VOLCADOS_DIAG or ahora < _diag_proximo:
        return
    _diag_hechos += 1
    _diag_proximo = ahora + INTERVALO_DIAG
    _lector.diagnostico_autos()
    if _emisor is not None:
        lector.log('DIAG emisor: enviados={0} errores={1} descartados={2} max_tam={3} acks={4} error={5}'.format(
            _emisor.enviados, _emisor.errores, _emisor.descartados, _emisor.max_tam,
            _emisor.acks, _emisor.error))
