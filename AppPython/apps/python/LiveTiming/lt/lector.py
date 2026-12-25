# -*- coding: utf-8 -*-
"""Puente con Assetto Corsa: UNICO modulo que importa `ac` y `acsys`.

Los nombres de funciones del modulo `ac` NO estan verificados: se resuelven con
getattr al iniciar y lo que falta queda registrado en el log (modo diagnostico).
Si una funcion no existe, el campo correspondiente se manda como null.
"""
import ac
import acsys

PREFIJO = '[LiveTiming] '

# clave interna -> nombres candidatos en el modulo ac (se usa el primero que exista)
FUNCIONES = (
    ('cantidad', ('getCarsCount',)),
    ('posicion', ('getCarLeaderboardPosition',)),              # 1-based, cambia al cruzar la linea
    ('posicion_vivo', ('getCarRealTimeLeaderboardPosition',)),  # 0-based, orden en pista en vivo
    ('estado', ('getCarState',)),
    ('en_pitlane', ('isCarInPitline', 'isCarInPitlane')),
    ('en_box', ('isCarInPit',)),
    ('conectado', ('isConnected',)),
    ('piloto', ('getDriverName',)),
    ('auto', ('getCarName',)),
    ('pista', ('getTrackName',)),
    ('layout', ('getTrackConfiguration',)),
    ('servidor', ('getServerName',)),
)

# Atributos de acsys.CS que se usan con ac.getCarState
CAMPOS_CS = ('LapCount', 'NormalizedSplinePosition', 'WorldPosition', 'SpeedKMH',
             'LapTime', 'LastLap', 'BestLap', 'RaceFinished')

# Solo para el diagnostico: se llaman si existen, para comparar valores
EXTRAS_DIAG_POR_AUTO = ('isCarInPitlane', 'isAIControlled')
EXTRAS_DIAG_GENERALES = (('getFocusedCar', ()), ('getTrackLength', (0,)))

# Solo para el diagnostico de fin de sesion. Bytes que se leen de cada memoria compartida:
# SPageFileGraphic hasta flag y SPageFileStatic hasta hasExtraLap (wchar de 2 bytes, alineacion de 4).
TAM_GRAFICOS = 272
TAM_ESTATICOS = 604
INTERVALO_DIAG_FIN = 10000  # ms entre lineas de la sesion si nada cambia
BANDERA_A_CUADROS = 5


def log(msg):
    try:
        ac.log(PREFIJO + str(msg))
    except Exception:
        pass


def consola(msg):
    try:
        ac.console(PREFIJO + str(msg))
    except Exception:
        pass


# ---------------------------------------------------------------- conversiones

def _int(v):
    if v is None:
        return None
    try:
        return int(v)
    except Exception:
        return None


def _redondear(v, dec):
    if v is None:
        return None
    try:
        f = float(v)
    except Exception:
        return None
    if f != f or f in (float('inf'), float('-inf')):
        return None
    return round(f, dec)


def _mas_uno(v):
    return None if v is None else v + 1


def _bool(v):
    if v is None:
        return None
    return bool(v)


def _texto(v):
    if v is None:
        return ''
    if isinstance(v, bytes):
        try:
            return v.decode('utf-8', 'replace')
        except Exception:
            return ''
    return str(v)


def _xz(pos):
    """WorldPosition se espera como (x, y, z). Devuelve (x, z) o (None, None)."""
    try:
        return _redondear(pos[0], 1), _redondear(pos[2], 1)
    except Exception:
        return None, None


# ---------------------------------------------------------------- lector

class Lector(object):

    def __init__(self):
        self.fn = {}
        self.nombre_fn = {}
        self.faltan = []
        for clave, nombres in FUNCIONES:
            for n in nombres:
                f = getattr(ac, n, None)
                if callable(f):
                    self.fn[clave] = f
                    self.nombre_fn[clave] = n
                    break
            else:
                self.faltan.append('ac.' + '/'.join(nombres))

        self.cs = {}
        cs = getattr(acsys, 'CS', None)
        for n in CAMPOS_CS:
            v = getattr(cs, n, None) if cs is not None else None
            if v is None:
                self.faltan.append('acsys.CS.' + n)
            else:
                self.cs[n] = v

        self._errores = {}
        self._shm = None
        self._shm_error = None
        self._shm_intentado = False
        self._shm_packet_visto = None
        self._shm_vivo = False

        self._fin_memorias = None   # (graficos, estaticos), abiertas en el primer diagnostico_fin
        self._fin_autos = {}        # i -> lo ultimo anotado
        self._fin_sesion = None
        self._fin_sesion_ts = None
        self._fin_alguien = False   # si ya termino alguno: desde ahi se anotan las posiciones

    # -------------------------------------------------- llamadas protegidas

    def _error(self, clave, e):
        n = self._errores.get(clave, 0) + 1
        self._errores[clave] = n
        if n == 1 or n % 1000 == 0:
            log('Error leyendo {0} (vez {1}): {2!r}'.format(clave, n, e))

    def _llamar(self, clave, *args):
        f = self.fn.get(clave)
        if f is None:
            return None
        try:
            return f(*args)
        except Exception as e:
            self._error(clave, e)
            return None

    def _estado(self, i, campo):
        f = self.fn.get('estado')
        c = self.cs.get(campo)
        if f is None or c is None:
            return None
        try:
            return f(i, c)
        except Exception as e:
            self._error('CS.' + campo, e)
            return None

    # -------------------------------------------------- datos

    def cantidad_autos(self):
        n = _int(self._llamar('cantidad'))
        return n if n and n > 0 else 0

    def leer_auto(self, i):
        pl = self._llamar('en_pitlane', i)
        bx = self._llamar('en_box', i)
        if pl is None and bx is None:
            boxes = None
        else:
            boxes = bool(pl) or bool(bx)
        x, z = _xz(self._estado(i, 'WorldPosition'))
        return {
            'i': i,
            'pos': _int(self._llamar('posicion', i)),
            'posVivo': _mas_uno(_int(self._llamar('posicion_vivo', i))),
            'vueltas': _int(self._estado(i, 'LapCount')),
            'spline': _redondear(self._estado(i, 'NormalizedSplinePosition'), 4),
            'x': x,
            'z': z,
            'vel': _redondear(self._estado(i, 'SpeedKMH'), 1),
            'actual': _int(self._estado(i, 'LapTime')),
            'ultima': _int(self._estado(i, 'LastLap')),
            'mejor': _int(self._estado(i, 'BestLap')),
            'boxes': boxes,
            'conectado': _bool(self._llamar('conectado', i)),
        }

    def leer_autos(self):
        autos = []
        for i in range(self.cantidad_autos()):
            try:
                autos.append(self.leer_auto(i))
            except Exception as e:
                self._error('auto', e)
        return autos

    def leer_sesion(self):
        autos = []
        for i in range(self.cantidad_autos()):
            autos.append({
                'i': i,
                'piloto': _texto(self._llamar('piloto', i)),
                'auto': _texto(self._llamar('auto', i)),
                'equipo': '',  # no se conoce funcion de ac para el equipo
            })
        return {
            'pista': _texto(self._llamar('pista', 0)),
            'layout': _texto(self._llamar('layout', 0)),
            'tipo': self.tipo_sesion(),
            'servidor': _texto(self._llamar('servidor')),
            'autos': autos,
        }

    # -------------------------------------------------- memoria compartida (tipo de sesion)
    # El modulo ac no tiene (que se sepa) el tipo de sesion. AC lo publica en la memoria
    # compartida "acpmf_graphics" (struct SPageFileGraphic):
    #   int packetId (offset 0), int status (4), int session (8)
    #   status: 0 OFF, 1 REPLAY, 2 LIVE, 3 PAUSE
    #   session: -1 UNKNOWN, 0 PRACTICE, 1 QUALIFY, 2 RACE, 3 HOTLAP, 4 TIME_ATTACK, 5 DRIFT, 6 DRAG
    # Solo se leen esos 12 bytes con mmap (sin ctypes).

    def _abrir_shm(self):
        if self._shm_intentado:
            return
        self._shm_intentado = True
        try:
            import mmap
            self._shm = mmap.mmap(0, 16, 'acpmf_graphics')
        except Exception as e:
            self._shm = None
            self._shm_error = repr(e)
            log('Memoria compartida no disponible: ' + self._shm_error)

    def leer_graficos(self):
        """Devuelve (packetId, status, session) o None."""
        self._abrir_shm()
        if self._shm is None:
            return None
        try:
            b = self._shm[0:12]
            return tuple(int.from_bytes(b[k:k + 4], 'little', signed=True) for k in (0, 4, 8))
        except Exception as e:
            self._error('shm', e)
            return None

    def tipo_sesion(self):
        """Tipo de sesion o -1 si no es confiable.

        Al conectarse, la memoria puede traer datos viejos de la sesion anterior
        (visto online: packetId=1 con session=2 en una practica). Por eso el dato
        recien se acepta cuando packetId cambio entre dos lecturas (AC la esta
        actualizando). Una vez validado, queda validado.
        """
        g = self.leer_graficos()
        if g is None or g[1] == 0:  # sin memoria o AC_OFF
            return -1
        if not self._shm_vivo:
            if self._shm_packet_visto is not None and g[0] != self._shm_packet_visto:
                self._shm_vivo = True
                log('Memoria compartida activa (packetId {0} -> {1}), tipo={2}'.format(
                    self._shm_packet_visto, g[0], g[2]))
            else:
                self._shm_packet_visto = g[0]
                return -1
        return g[2]

    def cerrar(self):
        if self._shm is not None:
            try:
                self._shm.close()
            except Exception:
                pass
            self._shm = None
        for m in self._fin_memorias or ():
            try:
                m.close()
            except Exception:
                pass
        self._fin_memorias = None

    # -------------------------------------------------- diagnostico

    def diagnostico_api(self):
        log('DIAG dir(ac) = ' + str(dir(ac)))
        log('DIAG dir(acsys) = ' + str(dir(acsys)))
        log('DIAG dir(acsys.CS) = ' + str(dir(getattr(acsys, 'CS', None))))
        for clave in sorted(self.nombre_fn):
            log('DIAG OK    {0} -> ac.{1}'.format(clave, self.nombre_fn[clave]))
        for c in sorted(self.cs):
            log('DIAG OK    acsys.CS.{0} = {1!r}'.format(c, self.cs[c]))
        for f in self.faltan:
            log('DIAG FALTA ' + f)
        self._abrir_shm()
        log('DIAG memoria compartida acpmf_graphics: ' +
            ('abierta' if self._shm is not None else 'NO (' + str(self._shm_error) + ')'))

    def diagnostico_autos(self, max_autos=2):
        n = self._llamar('cantidad')
        log('DIAG ---- valores reales ----')
        log('DIAG getCarsCount() = {0!r}'.format(n))
        for clave, args in (('pista', (0,)), ('layout', (0,)), ('servidor', ())):
            log('DIAG {0}{1} = {2!r}'.format(self.nombre_fn.get(clave, clave), args, self._llamar(clave, *args)))
        for nombre, args in EXTRAS_DIAG_GENERALES:
            f = getattr(ac, nombre, None)
            if callable(f):
                try:
                    log('DIAG {0}{1} = {2!r}'.format(nombre, args, f(*args)))
                except Exception as e:
                    log('DIAG {0}{1} -> error {2!r}'.format(nombre, args, e))
        g = self.leer_graficos()
        log('DIAG shm graficos (packetId, status, session) = {0!r} -> tipo={1}'.format(g, self.tipo_sesion()))

        ids = list(range(min(_int(n) or 0, max_autos)))
        foco = getattr(ac, 'getFocusedCar', None)
        if callable(foco):
            try:
                fi = int(foco())
                if fi not in ids and 0 <= fi < (_int(n) or 0):
                    ids.append(fi)
            except Exception:
                pass
        for i in ids:
            log('DIAG auto {0}:'.format(i))
            for clave in ('posicion', 'posicion_vivo', 'en_pitlane', 'en_box', 'conectado', 'piloto', 'auto'):
                if clave in self.fn:
                    log('DIAG   ac.{0}({1}) = {2!r}'.format(self.nombre_fn[clave], i, self._llamar(clave, i)))
            for nombre in EXTRAS_DIAG_POR_AUTO:
                f = getattr(ac, nombre, None)
                if callable(f):
                    try:
                        log('DIAG   ac.{0}({1}) = {2!r}'.format(nombre, i, f(i)))
                    except Exception as e:
                        log('DIAG   ac.{0}({1}) -> error {2!r}'.format(nombre, i, e))
            for campo in CAMPOS_CS:
                if campo in self.cs:
                    log('DIAG   getCarState({0}, CS.{1}) = {2!r}'.format(i, campo, self._estado(i, campo)))
            log('DIAG   normalizado = {0!r}'.format(self.leer_auto(i)))

    # Fin de sesion: como avisa AC que un auto termino y cuanto falta. Es para decidir la rama 15.
    # Usa sus propias memorias mapeadas, para no tocar la del tipo de sesion.

    def _abrir_memoria(self, nombre, tam):
        try:
            import mmap
            return mmap.mmap(0, tam, nombre)
        except Exception as e:
            log('DIAG FIN memoria {0} no disponible: {1!r}'.format(nombre, e))
            return None

    def _entero_en(self, memoria, pos):
        if memoria is None:
            return None
        return int.from_bytes(memoria[pos:pos + 4], 'little', signed=True)

    def _flotante_en(self, memoria, pos):
        if memoria is None:
            return None
        try:
            import struct
            return struct.unpack('<f', memoria[pos:pos + 4])[0]
        except Exception as e:
            self._error('struct', e)
            return 'bits {0}'.format(self._entero_en(memoria, pos))

    def diagnostico_fin(self, ts, autos):
        """Anota los cambios que importan al terminar una sesion. Se llama en cada tick, solo con diagnostico=1."""
        if self._fin_memorias is None:
            self._fin_memorias = (self._abrir_memoria('acpmf_graphics', TAM_GRAFICOS),
                                  self._abrir_memoria('acpmf_static', TAM_ESTATICOS))
        graficos, estaticos = self._fin_memorias
        sesion = (self._entero_en(graficos, 4), self._entero_en(graficos, 8), self._entero_en(graficos, 172),
                  self._entero_en(graficos, 268), self._entero_en(estaticos, 596), self._entero_en(estaticos, 600))
        if sesion != self._fin_sesion or ts - self._fin_sesion_ts >= INTERVALO_DIAG_FIN:
            self._fin_sesion = sesion
            self._fin_sesion_ts = ts
            log('DIAG FIN sesion ts={0} status={1} session={2} numberOfLaps={3} flag={4} isTimedRace={5} '
                'hasExtraLap={6} sessionTimeLeft={7!r}'.format(
                    ts, sesion[0], sesion[1], sesion[2], sesion[3], sesion[4], sesion[5],
                    self._flotante_en(graficos, 152)))

        terminos = [self._estado(a['i'], 'RaceFinished') for a in autos]
        if sesion[3] == BANDERA_A_CUADROS or any(terminos):
            self._fin_alguien = True
        for a, termino in zip(autos, terminos):
            # La mejor en 0 muestra cuando el juego borra los tiempos al cambiar de sesion.
            visto = (termino, a['vueltas'], a['conectado'], bool(a['mejor']))
            if self._fin_alguien:
                visto += (a['pos'], a['posVivo'], a['boxes'])
            if visto == self._fin_autos.get(a['i']):
                continue
            self._fin_autos[a['i']] = visto
            log('DIAG FIN auto {0} ts={1} RaceFinished={2!r} vueltas={3} pos={4} posVivo={5} conectado={6} '
                'boxes={7} spline={8} ultima={9} mejor={10} piloto={11!r}'.format(
                    a['i'], ts, termino, a['vueltas'], a['pos'], a['posVivo'], a['conectado'], a['boxes'],
                    a['spline'], a['ultima'], a['mejor'], self._llamar('piloto', a['i'])))

    # -------------------------------------------------- interfaz (ventana)

    def nueva_app(self, nombre, ancho, alto):
        app = ac.newApp(nombre)
        ac.setSize(app, ancho, alto)
        return app

    def nueva_etiqueta(self, app, texto, x, y, tam=None):
        et = ac.addLabel(app, texto)
        ac.setPosition(et, x, y)
        if tam:
            ac.setFontSize(et, tam)
        return et

    def poner_texto(self, control, texto):
        ac.setText(control, texto)

    def poner_color(self, control, r, g, b, a=1.0):
        ac.setFontColor(control, r, g, b, a)
