# -*- coding: utf-8 -*-
"""AP-1: si el socket no se puede abrir, se reintenta dentro del tick, con tope.

Resolutor y reloj falsos, y sockets en loopback con puerto 0 (C11).
"""
import os
import select
import socket
import sys
import unittest
from unittest import mock

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, 'fake_ac'))
sys.path.insert(0, os.path.join(os.path.dirname(AQUI), 'apps', 'python', 'LiveTiming'))

import LiveTiming  # noqa: E402
from lt import ventana  # noqa: E402
from lt.emisor import Emisor  # noqa: E402
from test_link import LectorFalso  # noqa: E402

RESOLVER = socket.getaddrinfo


class LectorDeApp(LectorFalso):
    """Ademas de la ventana, entrega una sesion sin autos."""

    def poner_texto(self, control, texto):
        self.etiquetas[control][0] = texto

    def leer_sesion(self):
        return {'pista': 'monza', 'layout': '', 'tipo': 2, 'servidor': '', 'autos': []}

    def leer_autos(self):
        return []


class Config(object):
    diagnostico = False


class ReintentoTest(unittest.TestCase):

    def setUp(self):
        self.ahora = 100.0
        self.intentos = []  # cuando se intento resolver, contado desde el arranque
        self.falla = True
        self.log = []
        self.backend = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.backend.bind(('127.0.0.1', 0))
        self.addCleanup(self.backend.close)
        self.emisor = Emisor('backend.test', self.backend.getsockname()[1], 'a' * 32, 'bbbbbbbb',
                             log=self.log.append)
        self.emisor.reloj = lambda: self.ahora
        self.addCleanup(self.emisor.cerrar)
        parche = mock.patch('socket.getaddrinfo', self.resolver)
        parche.start()
        self.addCleanup(parche.stop)

    def resolver(self, host, port, *args):
        self.intentos.append(self.ahora - 100.0)
        if self.falla:
            raise socket.gaierror(11001, 'no existe')
        return RESOLVER(b'127.0.0.1', port, *args)

    def correr(self, segundos, paso=0.5):
        for _ in range(int(segundos / paso)):
            self.ahora += paso
            self.emisor.reintentar()

    def test_reintentaALos5102040SegundosYPara(self):
        self.emisor.abrir()

        self.correr(600)

        self.assertEqual(self.intentos, [0, 5, 15, 35, 75])
        self.assertEqual(len(self.log), 1, self.log)

    def test_alResolverEmpiezaAEnviar(self):
        lector = LectorDeApp()
        with mock.patch.multiple(LiveTiming, _emisor=self.emisor, _lector=lector, _cfg=Config(),
                                 _ventana=None, _t0=0.0, _firma_sesion=None, _ultima_sesion=None):
            self.emisor.abrir()
            self.assertEqual(self.emisor.enviados, 0)

            for segundo in range(1, 21):
                self.ahora = 100.0 + segundo
                self.falla = segundo < 10
                LiveTiming._tick()

        self.assertEqual(self.intentos, [0, 5, 15])
        self.assertIsNotNone(self.emisor.sock)
        self.assertGreater(self.emisor.enviados, 0)
        self.assertTrue(select.select([self.backend], [], [], 2)[0], 'no llego nada')
        self.assertIn('UDP listo', self.log[-1])
        self.assertIsNone(self.emisor.causa)

    def test_muestraLaCausaEnLaVentana(self):
        lector = LectorDeApp()
        estado = lambda: lector.etiquetas[0][0]
        app = ventana.Ventana(lector, 'LiveTiming', 'https://ejemplo.test/s/x')
        with mock.patch.multiple(LiveTiming, _emisor=self.emisor, _ventana=app):
            self.emisor.abrir()
            LiveTiming._actualizar_ventana()
            self.assertEqual(estado(), u'Sin conexión (no resuelve el host)')

            self.falla = False
            with mock.patch('socket.socket', side_effect=OSError(10050, 'red caida')):
                self.correr(5)
            LiveTiming._actualizar_ventana()
            self.assertEqual(estado(), u'Sin conexión (red no disponible)')

        # El log anota la primera falla y el cambio de causa, con el detalle.
        self.assertEqual(len(self.log), 2, self.log)
        self.assertIn('no existe', self.log[0])
        self.assertIn('red caida', self.log[1])

    def test_sinSocketPydNoReintenta(self):
        with mock.patch.dict(sys.modules, {'socket': None}):
            self.assertFalse(self.emisor.abrir())
            self.correr(600)

        self.correr(600)

        self.assertEqual(self.emisor.causa, 'falta _socket.pyd')
        self.assertEqual(self.intentos, [])
        self.assertIsNone(self.emisor.sock)
        self.assertEqual(len(self.log), 1, self.log)


if __name__ == '__main__':
    unittest.main()
