# -*- coding: utf-8 -*-
"""Arma los paquetes JSON, los manda por UDP (no bloqueante) y lee acks.

No importa `ac`: se puede probar fuera del juego. El socket se importa recien en
abrir(), asi un fallo de stdlib64 no impide que la app cargue.
"""
import collections
import errno
import time

try:
    _reloj = time.monotonic
except AttributeError:
    _reloj = time.time


MAX_ACK = 2048           # bytes; un datagrama mas grande no es un ack
_DEMASIADO_GRANDE = 10040  # WSAEMSGSIZE: en Windows recvfrom falla en vez de truncar


ESPERAS_REINTENTO = (5.0, 10.0, 20.0, 40.0)  # s desde el fallo anterior; despues no se intenta mas
# Motivos que muestra la ventana cuando el socket no esta abierto.
SIN_HOST = 'no resuelve el host'
SIN_RED = 'red no disponible'
SIN_SOCKET = 'falta _socket.pyd'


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
        self.causa = None
        self.reloj = _reloj
        self._fallos = 0
        self._proximo = None     # cuando reintentar; None si no hay reintento pendiente
        self.seq = 0

        self.enviados = 0
        self.bytes_enviados = 0
        self.descartados = 0      # buffer lleno (no bloqueamos)
        self.errores = 0
        self.max_tam = 0
        self.acks = 0
        self.ultimo_ack = None    # reloj monotono
        self.ultimo_ack_seq = 0
        self.acks_descartados = 0
        # seq de los ultimos datagramas que salieron y todavia no se confirmaron (mas de un minuto).
        self._sin_confirmar = collections.deque(maxlen=1000)

    # -------------------------------------------------- socket

    def abrir(self):
        """Resuelve el DNS y crea el socket no bloqueante. Devuelve True/False.

        Si falla, deja en `causa` el texto de la ventana y programa el siguiente reintento. La
        resolucion DNS bloquea el juego: por eso los reintentos tienen tope (ver ESPERAS_REINTENTO).
        """
        try:
            import socket
        except Exception as e:
            # Sin el modulo no hay nada que reintentar.
            self._proximo = None
            self._fallo(SIN_SOCKET, 'socket no disponible (ver stdlib64/README.txt): {0!r}'.format(e))
            return False
        causa = SIN_HOST
        s = None
        try:
            # Hosts siempre como bytes: con str, Python 3.3 los codifica con 'idna', que
            # necesita unicodedata (no viene en el Python de AC -> LookupError 'idna').
            host = self.host.encode('ascii') if isinstance(self.host, str) else self.host
            info = socket.getaddrinfo(host, self.port, socket.AF_INET, socket.SOCK_DGRAM)
            ip = info[0][4][0]
            if isinstance(ip, str):
                ip = ip.encode('ascii')
            causa = SIN_RED
            s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            s.setblocking(False)
            s.bind((b'0.0.0.0', 0))
        except Exception as e:
            if s is not None:
                s.close()
            # Los segundos se cuentan desde que fallo, no desde que empezo el intento.
            self._proximo = None
            if self._fallos < len(ESPERAS_REINTENTO):
                self._proximo = self.reloj() + ESPERAS_REINTENTO[self._fallos]
                self._fallos += 1
            self._fallo(causa, 'No se pudo abrir UDP hacia {0}:{1}: {2!r}'.format(self.host, self.port, e))
            return False
        self.destino = (ip, info[0][4][1])
        self.sock = s
        self.error = None
        self.causa = None
        self._proximo = None
        self.log('UDP listo -> {0}:{1} (socket: {2})'.format(
            self.destino[0].decode('ascii'), self.destino[1], getattr(socket, '__file__', '?')))
        return True

    def reintentar(self):
        """Se llama en cada tick: vuelve a abrir el socket cuando toca."""
        if self.sock is None and self._proximo is not None and self.reloj() >= self._proximo:
            self.abrir()

    def _fallo(self, causa, detalle):
        """El log anota la primera falla y los cambios de causa, no cada intento."""
        self.error = detalle
        if causa != self.causa:
            self.log(detalle)
        self.causa = causa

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
            self._sin_confirmar.append(paquete['seq'])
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
        """Vacia el buffer de entrada sin bloquear y devuelve cuantos acks validos habia."""
        if self.sock is None:
            return 0
        n = 0
        for _ in range(maximo):
            try:
                # Un byte de mas: fuera de Windows recvfrom trunca sin avisar.
                data, origen = self.sock.recvfrom(MAX_ACK + 1)
            except ConnectionResetError:
                # Windows: ICMP "puerto inalcanzable" de un envio anterior. Seguimos.
                continue
            except OSError as e:
                if _DEMASIADO_GRANDE in (e.errno, getattr(e, 'winerror', None)) or e.errno == errno.EMSGSIZE:
                    self._descartar_ack('datagrama demasiado grande')
                    continue
                break  # BlockingIOError (no hay mas datos) u otro error: cortar sin bloquear.
            except Exception:
                break
            motivo = self._revisar_ack(data, origen)
            if motivo:
                self._descartar_ack(motivo)
                continue
            n += 1
            self.acks += 1
            self.ultimo_ack = _reloj()
        return n

    def _revisar_ack(self, data, origen):
        """None si es un ack del backend para un seq nuestro; si no, el motivo del descarte."""
        if origen[0] != self.destino[0].decode('ascii') or origen[1] != self.destino[1]:
            return 'llego de {0}:{1}'.format(origen[0], origen[1])
        if len(data) > MAX_ACK:
            return 'datagrama demasiado grande'
        try:
            import json
            ack = json.loads(data.decode('utf-8'))
            tipo, seq = ack['t'], ack['seq']
        except Exception as e:
            return 'no es un ack en JSON ({0!r})'.format(e)[:200]
        if tipo != 'ack' or type(seq) is not int:
            return 't no es "ack" o seq no es entero'
        if seq <= self.ultimo_ack_seq or seq not in self._sin_confirmar:
            return 'seq no enviado o ya confirmado'
        self.ultimo_ack_seq = seq
        return None

    def _descartar_ack(self, motivo):
        self.acks_descartados += 1
        if self.acks_descartados == 1 or self.acks_descartados % 500 == 0:
            self.log('Ack descartado (vez {0}): {1}'.format(self.acks_descartados, motivo))

    def segundos_sin_ack(self):
        if self.ultimo_ack is None:
            return None
        return _reloj() - self.ultimo_ack
