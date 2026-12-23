# -*- coding: utf-8 -*-
"""Lee config.ini (clave=valor) y genera/persiste la clave de sala.

Compatible con Python 3.3 (sin f-strings, sin type hints).
"""
import os
import binascii
import time

NOMBRE_INI = 'config.ini'

DEFAULTS = {
    'host': '127.0.0.1',
    'port': '9600',
    'send_interval': '0.5',
    'max_bytes': '1200',
    'diagnostico': '0',
    'link_base': 'http://localhost:4200/s/',
    'sala': '',
}

LARGO_CODIGO = 16  # caracteres de la sala que van en el link corto


def leer_ini(ruta):
    """Devuelve un dict con las claves del archivo. Ignora lineas vacias y comentarios."""
    datos = {}
    if not os.path.isfile(ruta):
        return datos
    with open(ruta, 'r', encoding='utf-8-sig') as f:
        for linea in f:
            linea = linea.strip()
            if not linea or linea.startswith('#') or linea.startswith(';') or '=' not in linea:
                continue
            clave, valor = linea.split('=', 1)
            datos[clave.strip().lower()] = valor.strip()
    return datos


def aleatorio_hex(nbytes):
    """nbytes aleatorios en hexadecimal (2*nbytes caracteres)."""
    try:
        return binascii.hexlify(os.urandom(nbytes)).decode('ascii')
    except Exception:
        # Respaldo muy poco probable: os.urandom deberia existir siempre en Windows.
        semilla = '{0:x}{1:x}{2:x}'.format(int(time.time() * 1000000), id(object()), os.getpid())
        return (semilla * nbytes)[:nbytes * 2]


def clave_valida(clave):
    """32 caracteres 0-9a-f en minuscula: lo que acepta el backend."""
    return len(clave) == 32 and all(ch in '0123456789abcdef' for ch in clave)


def _persistir_sala(ruta, sala):
    """Escribe sala=... en config.ini, reemplazando la linea existente o agregandola."""
    lineas = []
    if os.path.isfile(ruta):
        with open(ruta, 'r', encoding='utf-8-sig') as f:
            lineas = f.read().splitlines()
    reemplazada = False
    for k, linea in enumerate(lineas):
        s = linea.strip()
        if s and not s.startswith('#') and '=' in s and s.split('=', 1)[0].strip().lower() == 'sala':
            lineas[k] = 'sala=' + sala
            reemplazada = True
            break
    if not reemplazada:
        lineas.append('sala=' + sala)
    tmp = ruta + '.tmp'
    with open(tmp, 'w', encoding='utf-8') as f:
        f.write('\n'.join(lineas) + '\n')
    os.replace(tmp, ruta)


def _a_int(texto, defecto, minimo, maximo):
    try:
        v = int(float(texto))
    except Exception:
        v = defecto
    return max(minimo, min(maximo, v))


def _a_float(texto, defecto, minimo, maximo):
    try:
        v = float(texto)
    except Exception:
        v = defecto
    return max(minimo, min(maximo, v))


class Config(object):
    pass


def cargar(app_dir, overrides=None, log=None):
    """Carga la configuracion. Si no hay sala, la genera y la guarda en config.ini."""
    ruta = os.path.join(app_dir, NOMBRE_INI)
    datos = dict(DEFAULTS)
    datos.update(leer_ini(ruta))
    if overrides:
        for k, v in overrides.items():
            datos[k] = str(v)

    c = Config()
    c.ruta = ruta
    c.host = datos['host'] or DEFAULTS['host']
    c.port = _a_int(datos['port'], 9600, 1, 65535)
    c.intervalo = _a_float(datos['send_interval'], 0.5, 0.1, 10.0)
    c.max_bytes = _a_int(datos['max_bytes'], 1200, 400, 1450)
    c.diagnostico = datos['diagnostico'].strip().lower() in ('1', 'si', 'true', 'yes', 'on')
    c.sala = datos['sala'].strip()

    if not clave_valida(c.sala):
        if c.sala and log:
            log('La clave de sala no es valida (32 caracteres 0-9a-f en minuscula); genero otra y el link cambia')
        c.sala = aleatorio_hex(16)  # 32 caracteres hex = 128 bits
        try:
            _persistir_sala(ruta, c.sala)
            if log:
                log('Clave de sala nueva generada y guardada en config.ini')
        except Exception as e:
            if log:
                log('No pude guardar la sala en config.ini ({0}); se usa solo en esta sesion'.format(e))

    c.codigo = c.sala[:LARGO_CODIGO]
    base = datos['link_base'] or DEFAULTS['link_base']
    if not base.endswith('/'):
        base += '/'
    c.link = base + c.codigo
    return c


def escribir_link(app_dir, link, log=None):
    """Deja el link de la sala en link.txt (para copiarlo facil)."""
    try:
        with open(os.path.join(app_dir, 'link.txt'), 'w', encoding='utf-8') as f:
            f.write(link + '\n')
    except Exception as e:
        if log:
            log('No pude escribir link.txt: {0!r}'.format(e))
