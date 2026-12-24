# -*- coding: utf-8 -*-
"""Los puntos de entrada de AC (LiveTiming.py), con el ac falso."""
import io
import os
import shutil
import sys
import tempfile
import unittest
from unittest import mock

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, 'fake_ac'))
sys.path.insert(0, os.path.join(os.path.dirname(AQUI), 'apps', 'python', 'LiveTiming'))

import LiveTiming  # noqa: E402
from test_reintento import LectorDeApp  # noqa: E402


class LectorDeArranque(LectorDeApp):

    def cerrar(self):
        pass


class Config(object):
    intervalo = 0.5


class AppTest(unittest.TestCase):

    def setUp(self):
        # acMain deja link.txt y lee config.ini en la carpeta de la app: se usa una temporal.
        self.carpeta = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.carpeta)

    def test_laVentanaDelArranqueAvisaLinkTemporal(self):
        bloqueo = os.path.join(self.carpeta, 'bloqueo')
        with io.open(bloqueo, 'w', encoding='utf-8') as f:
            f.write(u'un archivo donde deberia ir la carpeta')
        lector = LectorDeArranque()
        overrides = {'archivo_sala': os.path.join(bloqueo, 'sala.txt')}

        with mock.patch.multiple(LiveTiming, APP_DIR=self.carpeta, CONFIG_OVERRIDES=overrides, _cfg=None,
                                 _lector=None, _emisor=None, _ventana=None, _t0=None):
            with mock.patch.object(LiveTiming.lector, 'Lector', return_value=lector):
                LiveTiming.acMain('prueba')
            LiveTiming.acShutdown()

        self.assertIn('link temporal', [e[0] for e in lector.etiquetas])

    def test_unErrorEnElTickNoLlegaAlJuego(self):
        log = []
        with mock.patch.multiple(LiveTiming, _cfg=Config(), _acum=0.0, _errores={}):
            with mock.patch.object(LiveTiming, '_tick', side_effect=RuntimeError('algo se rompio')):
                with mock.patch.object(LiveTiming.lector, 'log', log.append):
                    LiveTiming.acUpdate(0.6)

        self.assertEqual(len(log), 1, log)
        self.assertIn('algo se rompio', log[0])


if __name__ == '__main__':
    unittest.main()
