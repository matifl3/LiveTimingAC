# -*- coding: utf-8 -*-
"""Arma los paquetes JSON, los manda por UDP (no bloqueante) y lee acks.

No importa `ac`: se puede probar fuera del juego. El socket se importa recien en
abrir(), asi un fallo de stdlib64 no impide que la app cargue.
"""
import time

try:
    _reloj = time.monotonic
except AttributeError:
    _reloj = time.time


# ---------------------------------------------------------------- JSON compacto
# Encoder propio (no dependemos de que AC traiga el modulo json). Solo ASCII.

class Crudo(object):
    """Texto JSON ya armado que se inserta tal cual."""
    def __init__(self, texto):
        self.texto = texto


_PRIMERAS = ('t', 'i')


def _cadena(s):
    if all(' ' <= ch <= '~' and ch not in '"\\' for ch in s):
        return '"' + s + '"'
    out = ['"']
    for ch in s:
        o = ord(ch)
        if ch == '"':
            out.append('\\"')
        elif ch == '\\':
            out.append('\\\\')
        elif 0x20 <= o < 0x7f:
            out.append(ch)
        elif o < 0x10000:
            out.append('\\u{0:04x}'.format(o))
        else:
            o -= 0x10000
            out.append('\\u{0:04x}\\u{1:04x}'.format(0xD800 + (o >> 10), 0xDC00 + (o & 0x3FF)))
    out.append('"')
    return ''.join(out)


def a_json(v):
    if v is None:
        return 'null'
    if v is True:
        return 'true'
    if v is False:
        return 'false'
    if isinstance(v, Crudo):
        return v.texto
    if isinstance(v, int):
        return str(v)
    if isinstance(v, float):
        if v != v or v in (float('inf'), float('-inf')):
            return 'null'
        return repr(v)
    if isinstance(v, str):
        return _cadena(v)
    if isinstance(v, bytes):
        return _cadena(v.decode('utf-8', 'replace'))
    if isinstance(v, dict):
        claves = [k for k in _PRIMERAS if k in v] + [k for k in v if k not in _PRIMERAS]
        return '{' + ','.join(_cadena(str(k)) + ':' + a_json(v[k]) for k in claves) + '}'
    if isinstance(v, (list, tuple)):
        return '[' + ','.join(a_json(x) for x in v) + ']'
    return _cadena(str(v))


# ---------------------------------------------------------------- emisor UDP

class Emisor(object):

    def __init__(self, host, port, sala, emisor_id, max_bytes=1200, log=None):
        self.host = host
        self.port = port
        self.sala = sala
        self.emisor_id = emisor_id
        self.max_bytes = max_bytes
        self.log = log or (lambda m: None)

        self.sock = None
        self.destino = None
        self.error = None
        self.seq = 0

        self.enviados = 0
        self.bytes_enviados = 0
        self.descartados = 0      # buffer lleno (no bloqueamos)
        self.errores = 0
        self.max_tam = 0
        self.acks = 0
        self.ultimo_ack = None    # reloj monotono
        self.ultimo_ack_seq = None

    # -------------------------------------------------- socket

    def abrir(self):
        """Resuelve DNS una sola vez y crea el socket no bloqueante. Devuelve True/False."""
        try:
            import socket
        except Exception as e:
            self.error = 'socket no disponible (ver stdlib64/README.txt): {0!r}'.format(e)
            self.log(self.error)
            return False
        try:
            # Hosts siempre como bytes: con str, Python 3.3 los codifica con 'idna', que
            # necesita unicodedata (no viene en el Python de AC -> LookupError 'idna').
            host = self.host.encode('ascii') if isinstance(self.host, str) else self.host
            info = socket.getaddrinfo(host, self.port, socket.AF_INET, socket.SOCK_DGRAM)
            ip = info[0][4][0]
            if isinstance(ip, str):
                ip = ip.encode('ascii')
            self.destino = (ip, info[0][4][1])
            s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            s.setblocking(False)
            s.bind((b'0.0.0.0', 0))
            self.sock = s
            self.error = None
            self.log('UDP listo -> {0}:{1} (socket: {2})'.format(
                self.destino[0].decode('ascii'), self.destino[1], getattr(socket, '__file__', '?')))
            return True
        except Exception as e:
            self.error = 'No se pudo abrir UDP hacia {0}:{1}: {2!r}'.format(self.host, self.port, e)
            self.log(self.error)
            self.sock = None
            return False

    def cerrar(self):
        if self.sock is not None:
            try:
                self.sock.close()
            except Exception:
                pass
            self.sock = None

    # -------------------------------------------------- envio

    def _siguiente_seq(self):
        self.seq += 1
        return self.seq

    def _mandar(self, paquete):
        data = a_json(paquete).encode('ascii')
        if len(data) > self.max_tam:
            self.max_tam = len(data)
        if self.sock is None:
            return False
        try:
            self.sock.sendto(data, self.destino)
            self.enviados += 1
            self.bytes_enviados += len(data)
            return True
        except BlockingIOError:
            self.descartados += 1
        except Exception as e:
            self.errores += 1
            if self.errores == 1 or self.errores % 500 == 0:
                self.log('Error enviando (vez {0}): {1!r}'.format(self.errores, e))
        return False

    def armar(self, tipo, campos, autos):
        """Devuelve la lista de paquetes (dicts) para un envio, partida segun max_bytes.

        Si hace falta partir, cada paquete lleva "parte" (desde 0) y "partes" (total).
        Cada datagrama tiene su propio "seq".
        """
        base = {'t': tipo, 'sala': self.sala, 'emisor': self.emisor_id}
        base.update(campos)

        piezas = [a_json(a) for a in autos]
        prueba = dict(base)
        prueba.update({'seq': 9999999999, 'parte': 99, 'partes': 99, 'autos': []})
        fijo = len(a_json(prueba))

        grupos = []
        actual = []
        tam = fijo
        for p in piezas:
            extra = len(p) + (1 if actual else 0)
            if actual and tam + extra > self.max_bytes:
                grupos.append(actual)
                actual = []
                tam = fijo
                extra = len(p)
            actual.append(p)
            tam += extra
        grupos.append(actual)

        paquetes = []
        n = len(grupos)
        for k, g in enumerate(grupos):
            d = dict(base)
            d['seq'] = self._siguiente_seq()
            if n > 1:
                d['parte'] = k
                d['partes'] = n
            d['autos'] = Crudo('[' + ','.join(g) + ']')
            paquetes.append(d)
        return paquetes

    def enviar(self, tipo, campos, autos):
        """Arma y manda. Devuelve la cantidad de datagramas enviados."""
        ok = 0
        for p in self.armar(tipo, campos, autos):
            if self._mandar(p):
                ok += 1
        return ok

    # -------------------------------------------------- acks

    def leer_acks(self, maximo=64):
        """Vacia el buffer de entrada sin bloquear. Cualquier datagrama con "t":"ack" cuenta."""
        if self.sock is None:
            return 0
        n = 0
        for _ in range(maximo):
            try:
                data, _origen = self.sock.recvfrom(2048)
            except ConnectionResetError:
                # Windows: ICMP "puerto inalcanzable" de un envio anterior. Seguimos.
                continue
            except Exception:
                # BlockingIOError (no hay mas datos) u otro error: cortar sin bloquear.
                break
            if b'"ack"' in data:
                n += 1
                self.acks += 1
                self.ultimo_ack = _reloj()
                self.ultimo_ack_seq = _seq_de(data)
        return n

    def segundos_sin_ack(self):
        if self.ultimo_ack is None:
            return None
        return _reloj() - self.ultimo_ack


def _seq_de(data):
    """Extrae "seq":N de un ack sin depender del modulo json."""
    try:
        txt = data.decode('ascii', 'replace')
        k = txt.find('"seq"')
        if k < 0:
            return None
        k = txt.find(':', k) + 1
        fin = k
        while fin < len(txt) and (txt[fin].isdigit() or txt[fin] in ' -'):
            fin += 1
        return int(txt[k:fin].strip())
    except Exception:
        return None
