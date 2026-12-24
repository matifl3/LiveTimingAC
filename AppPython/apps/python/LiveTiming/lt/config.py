# -*- coding: utf-8 -*-
"""Lee config.ini (clave=valor) y genera/persiste la clave de sala en %APPDATA%.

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


def ruta_sala_por_defecto():
    """%APPDATA%\\LiveTiming\\sala.txt: fuera de la carpeta de la app, una reinstalacion no lo toca."""
    base = os.environ.get('APPDATA')
    return os.path.join(base, 'LiveTiming', 'sala.txt') if base else None


def _escribir(ruta, texto):
    """Reemplaza el archivo de una sola vez, para no dejarlo a medias."""
    tmp = ruta + '.tmp'
    with open(tmp, 'w', encoding='utf-8') as f:
        f.write(texto)
    os.replace(tmp, ruta)


def _vaciar_sala_ini(ruta):
    """Deja sala= vacio en config.ini despues de copiar la clave a sala.txt."""
    with open(ruta, 'r', encoding='utf-8-sig') as f:
        lineas = f.read().splitlines()
    for k, linea in enumerate(lineas):
        s = linea.strip()
        if s and not s.startswith('#') and '=' in s and s.split('=', 1)[0].strip().lower() == 'sala':
            lineas[k] = 'sala='
    _escribir(ruta, '\n'.join(lineas) + '\n')


def _guardar_sala(archivo, sala, log):
    """True si la clave quedo escrita en sala.txt."""
    try:
        if not archivo:
            raise OSError('no esta definida la variable APPDATA')
        carpeta = os.path.dirname(archivo)
        if not os.path.isdir(carpeta):
            os.makedirs(carpeta)
        _escribir(archivo, sala + '\n')
        return True
    except Exception as e:
        log('No pude guardar la clave en sala.txt ({0!r}); el link es temporal'.format(e))
        return False


def _obtener_sala(archivo, ruta_ini, sala_ini, log):
    """(clave, es_temporal). Manda sala.txt; config.ini solo sirve para migrar la clave vieja."""
    texto = None
    try:
        if archivo:
            with open(archivo, 'r', encoding='utf-8-sig', errors='replace') as f:
                texto = f.read().strip()
    except (FileNotFoundError, NotADirectoryError):
        pass  # no existe: Linux da el segundo si algo ocupa el lugar de la carpeta
    except Exception as e:
        # No se pisa: puede tener la clave de siempre.
        log('No pude leer sala.txt ({0!r}); el link es temporal'.format(e))
        return aleatorio_hex(16), True

    if texto is not None and clave_valida(texto):
        return texto, False

    migrar = texto is None and clave_valida(sala_ini)
    sala = sala_ini if migrar else aleatorio_hex(16)  # 32 caracteres hex = 128 bits
    if texto is not None or (sala_ini and not migrar):
        log('La clave de sala no es valida (32 caracteres 0-9a-f en minuscula); genero otra y el link cambia')

    if not _guardar_sala(archivo, sala, log):
        return sala, True
    if migrar:
        log('Clave de sala pasada de config.ini a sala.txt')
        try:
            if leer_ini(ruta_ini).get('sala'):
                _vaciar_sala_ini(ruta_ini)
        except Exception as e:
            log('No pude vaciar sala= en config.ini ({0!r})'.format(e))
    else:
        log('Clave de sala nueva guardada en sala.txt')
    return sala, False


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
    """Carga la configuracion y la clave de sala."""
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
    # 'archivo_sala' cambia donde vive la clave. Lo usan las pruebas, por overrides, para no tocar el
    # %APPDATA% real; escrito en config.ini tambien se toma, pero no es una opcion documentada.
    archivo = datos.get('archivo_sala') or ruta_sala_por_defecto()
    c.sala, c.link_temporal = _obtener_sala(archivo, ruta, datos['sala'].strip(), log or (lambda m: None))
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
