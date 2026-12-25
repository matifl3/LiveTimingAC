# -*- coding: utf-8 -*-
"""Corre la app REAL (LiveTiming.py) con el `ac` falso, fuera del juego.

Sirve como emisor simulado: genera una carrera de N autos y la manda por UDP
exactamente como lo haria dentro de AC.

Uso:
    python tests/correr_app.py                       # 20 autos, 30 s, a 127.0.0.1:9600
    python tests/correr_app.py --segundos 0          # sin limite (Ctrl+C para cortar)
    python tests/correr_app.py --autos 30 --velocidad 4 --tipo 2
"""
import argparse
import os
import sys
import tempfile
import time

AQUI = os.path.dirname(os.path.abspath(__file__))
APP = os.path.join(os.path.dirname(AQUI), 'apps', 'python', 'LiveTiming')
sys.path.insert(0, os.path.join(AQUI, 'fake_ac'))

import ac  # noqa: E402  (el falso)


def crear_memoria_compartida(tipo):
    """Simula la memoria acpmf_graphics de AC (solo Windows): status=2 (LIVE), session=tipo."""
    try:
        import mmap
        m = mmap.mmap(0, 2048, 'acpmf_graphics')
        m[0:12] = (1).to_bytes(4, 'little', signed=True) + (2).to_bytes(4, 'little', signed=True) + \
            int(tipo).to_bytes(4, 'little', signed=True)
        return m
    except Exception as e:
        print('Sin memoria compartida simulada ({0!r}); tipo saldra -1'.format(e))
        return None


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--autos', type=int, default=20)
    p.add_argument('--desconectados', type=int, default=0)
    p.add_argument('--segundos', type=float, default=30, help='0 = sin limite')
    p.add_argument('--velocidad', type=float, default=1.0, help='multiplicador del tiempo simulado')
    p.add_argument('--tipo', type=int, default=2, help='0 practica, 1 qualy, 2 carrera')
    p.add_argument('--shm-congelada', type=float, default=0,
                   help='segundos iniciales en que packetId no avanza (datos viejos, tipo=-1)')
    p.add_argument('--host', default=None)
    p.add_argument('--port', type=int, default=None)
    p.add_argument('--diagnostico', type=int, default=None)
    p.add_argument('--silencioso', action='store_true', help='no imprimir ac.log ni la ventana')
    p.add_argument('--cambio', type=float, default=0,
                   help='a los N s simula un cambio de sesion (layout nuevo y un piloto que entra)')
    p.add_argument('--largada', type=float, default=0,
                   help='segundos simulados de grilla detenida; suma paradas en boxes y un auto que se queda')
    p.add_argument('--archivo-sala',
                   default=os.path.join(tempfile.gettempdir(), 'LiveTiming-simulador', 'sala.txt'),
                   help='donde guardar la clave; por defecto uno temporal, para no tocar el %%APPDATA%% real')
    a = p.parse_args()

    ac.configurar(n_autos=a.autos, desconectados=a.desconectados, silencioso=a.silencioso,
                  largada=a.largada)
    memoria = crear_memoria_compartida(a.tipo)
    paquete = 1

    sys.path.insert(0, APP)
    import LiveTiming
    # Sin 'sala', el simulador tampoco migra ni vacia la del config.ini.
    ov = {'archivo_sala': a.archivo_sala, 'sala': ''}
    if a.host:
        ov['host'] = a.host
    if a.port:
        ov['port'] = a.port
    if a.diagnostico is not None:
        ov['diagnostico'] = a.diagnostico
    LiveTiming.CONFIG_OVERRIDES = ov

    print('acMain ->', LiveTiming.acMain('fake'))
    fps = 60.0
    cambio_hecho = False
    proxima_ventana = 1.0
    inicio = time.time()
    anterior = inicio
    try:
        while not a.segundos or time.time() - inicio < a.segundos:
            time.sleep(1.0 / fps)
            ahora = time.time()
            dt = ahora - anterior
            anterior = ahora
            ac.avanzar(dt * a.velocidad)
            if memoria is not None and ahora - inicio >= a.shm_congelada:
                paquete += 1  # como AC: packetId avanza en cada frame
                memoria[0:4] = paquete.to_bytes(4, 'little', signed=True)
            LiveTiming.acUpdate(dt)
            t = ahora - inicio
            if a.cambio and not cambio_hecho and t >= a.cambio:
                cambio_hecho = True
                print('>>> simulando cambio de sesion')
                ac.cambiar_sesion(layout='junior', piloto=(a.autos - 1, 'Piloto Nuevo'))
            if not a.silencioso and t >= proxima_ventana:
                proxima_ventana = t + 5
                print('[ventana {0:4.0f}s] {1}'.format(t, ' | '.join(ac.textos_ventana())))
    except KeyboardInterrupt:
        pass
    LiveTiming.acShutdown()


if __name__ == '__main__':
    main()
