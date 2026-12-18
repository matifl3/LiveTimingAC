# -*- coding: utf-8 -*-
"""Listener UDP de prueba: imprime los paquetes de LiveTiming y responde un ack.

Uso:
    python tests/listener.py                 # escucha en 0.0.0.0:9600
    python tests/listener.py --puerto 9700
    python tests/listener.py --completo      # imprime el JSON completo
    python tests/listener.py --sin-ack       # no responde (para probar "Sin conexion")
"""
import argparse
import json
import socket
import sys
import time


STATS = {'paquetes': 0, 'bytes': 0, 'perdidos': 0, 'invalidos': 0, 'grandes': 0, 'max': 0}


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--host', default='0.0.0.0')
    p.add_argument('--puerto', type=int, default=9600)
    p.add_argument('--completo', action='store_true')
    p.add_argument('--sin-ack', action='store_true')
    p.add_argument('--segundos', type=float, default=0, help='0 = sin limite')
    a = p.parse_args()

    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    s.bind((a.host, a.puerto))
    s.settimeout(0.5)
    try:
        # Buffer grande: el de Windows por defecto es chico y se llena mientras se imprime.
        s.setsockopt(socket.SOL_SOCKET, socket.SO_RCVBUF, 4 * 1024 * 1024)
    except OSError:
        pass
    print('Escuchando UDP en {0}:{1} (ack={2})'.format(a.host, a.puerto, not a.sin_ack))
    sys.stdout.flush()

    ultimo_seq = {}
    pilotos_vistos = {}
    stats = STATS
    inicio = time.time()
    while not a.segundos or time.time() - inicio < a.segundos:
        try:
            data, origen = s.recvfrom(65535)
        except socket.timeout:
            continue
        except ConnectionResetError:
            continue
        stats['paquetes'] += 1
        stats['bytes'] += len(data)
        stats['max'] = max(stats['max'], len(data))
        if len(data) > 1200:
            stats['grandes'] += 1
        try:
            d = json.loads(data.decode('ascii'))
        except Exception as e:
            stats['invalidos'] += 1
            print('!! JSON invalido de {0} ({1} bytes): {2}'.format(origen, len(data), e))
            continue

        emisor = d.get('emisor')
        seq = d.get('seq')
        if emisor in ultimo_seq and isinstance(seq, int) and seq != ultimo_seq[emisor] + 1:
            stats['perdidos'] += max(0, seq - ultimo_seq[emisor] - 1)
            print('!! salto de seq {0} -> {1}'.format(ultimo_seq[emisor], seq))
        ultimo_seq[emisor] = seq

        parte = ''
        if 'partes' in d:
            parte = ' parte {0}/{1}'.format(d['parte'] + 1, d['partes'])
        cab = '{0} {1:<6} seq={2:<6} {3:>4}B sala={4}.. emisor={5}{6}'.format(
            time.strftime('%H:%M:%S'), d.get('t'), seq, len(data), str(d.get('sala'))[:8], emisor, parte)

        autos = d.get('autos') or []
        if d.get('t') == 'sesion':
            print('{0} | pista={1!r} layout={2!r} tipo={3} servidor={4!r} autos={5}'.format(
                cab, d.get('pista'), d.get('layout'), d.get('tipo'), d.get('servidor'), len(autos)))
            # La lista de pilotos solo se imprime si cambio (imprimir es lento en la consola
            # de Windows y mientras tanto el socket no se lee).
            lista = [(x.get('i'), x.get('piloto'), x.get('auto')) for x in autos]
            if a.completo or pilotos_vistos.get((emisor, d.get('parte'))) != lista:
                pilotos_vistos[(emisor, d.get('parte'))] = lista
                for i, piloto, auto in lista:
                    print('      #{0:<2} {1:<22} {2}'.format(i, piloto, auto))
        elif d.get('t') == 'timing':
            clave = 'posVivo' if any(x.get('posVivo') is not None for x in autos) else 'pos'
            top = sorted([x for x in autos if x.get(clave) is not None], key=lambda x: x[clave])[:3]
            res = ' '.join('P{0}:#{1}({2}v {3:.3f} {4}km/h)'.format(
                x[clave], x['i'], x.get('vueltas'), x.get('spline') or 0, x.get('vel')) for x in top)
            boxes = [x['i'] for x in autos if x.get('boxes')]
            if boxes:
                res += '  BOXES:' + ','.join('#{0}'.format(i) for i in boxes)
            print('{0} | ts={1} autos={2} {3}'.format(cab, d.get('ts'), len(autos), res))
        else:
            print(cab)
        if a.completo:
            print('      ' + data.decode('ascii'))
        sys.stdout.flush()

        if not a.sin_ack:
            ack = json.dumps({'t': 'ack', 'seq': seq}, separators=(',', ':')).encode('ascii')
            s.sendto(ack, origen)



if __name__ == '__main__':
    try:
        main()
    except KeyboardInterrupt:
        pass
    print('Resumen: {0}'.format(STATS))
