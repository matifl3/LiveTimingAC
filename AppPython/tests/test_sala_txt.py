# -*- coding: utf-8 -*-
"""AP-2: la clave vive en sala.txt, fuera de la carpeta de la app."""
import io
import os
import shutil
import sys
import tempfile
import unittest
from unittest import mock

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(AQUI), 'apps', 'python', 'LiveTiming'))

from lt import config as lt_config  # noqa: E402
from lt import ventana  # noqa: E402
from test_link import LectorFalso  # noqa: E402

CLAVE = '0123456789abcdef0123456789abcdef'
OTRA = 'fedcba9876543210fedcba9876543210'


class SalaTxtTest(unittest.TestCase):

    def setUp(self):
        # Carpetas temporales: nunca la de la app ni el %APPDATA% real.
        raiz = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, raiz)
        self.app = os.path.join(raiz, 'app')
        os.mkdir(self.app)
        self.appdata = os.path.join(raiz, 'appdata')
        self.ini = os.path.join(self.app, 'config.ini')
        self.archivo = os.path.join(self.appdata, 'LiveTiming', 'sala.txt')
        self.log = []

    def escribir(self, ruta, texto):
        with io.open(ruta, 'w', encoding='utf-8') as f:
            f.write(texto)

    def leer(self, ruta):
        with io.open(ruta, encoding='utf-8') as f:
            return f.read()

    def cargar(self):
        """Como en el juego: la ruta de sala.txt sale de %APPDATA%."""
        with mock.patch.dict(os.environ, {'APPDATA': self.appdata}):
            return lt_config.cargar(self.app, log=self.log.append)

    def test_laClaveSobreviveAPisarConfigIni(self):
        original = '# comentario\nhost=127.0.0.1\nsala=\n'
        self.escribir(self.ini, original)
        primera = self.cargar()

        self.escribir(self.ini, original)  # una reinstalacion
        segunda = self.cargar()

        self.assertEqual(segunda.sala, primera.sala)
        self.assertEqual(segunda.link, primera.link)
        self.assertEqual(self.leer(self.archivo), primera.sala + '\n')
        self.assertEqual(self.leer(self.ini), original)
        self.assertFalse(primera.link_temporal)

    def test_migraLaClaveDeConfigIni(self):
        self.escribir(self.ini, 'host=127.0.0.1\nsala={0}\n'.format(CLAVE))

        c = self.cargar()

        self.assertEqual(c.sala, CLAVE)
        self.assertEqual(self.leer(self.archivo), CLAVE + '\n')
        self.assertEqual(self.leer(self.ini), 'host=127.0.0.1\nsala=\n')
        self.assertFalse(c.link_temporal)

    def test_mandaSalaTxtSobreConfigIni(self):
        os.makedirs(os.path.dirname(self.archivo))
        self.escribir(self.archivo, u'\ufeff  ' + CLAVE + '  \n')
        self.escribir(self.ini, 'sala={0}\n'.format(OTRA))

        self.assertEqual(self.cargar().sala, CLAVE)
        self.assertEqual(self.log, [])
        self.assertEqual(self.leer(self.ini), 'sala={0}\n'.format(OTRA))

    def test_regeneraUnSalaTxtInvalido(self):
        os.makedirs(os.path.dirname(self.archivo))
        for invalido in ('', 'cualquier cosa\n', CLAVE.upper()):
            self.log = []
            self.escribir(self.archivo, invalido)

            c = self.cargar()

            self.assertEqual(self.leer(self.archivo), c.sala + '\n')
            self.assertRegex(c.sala, r'\A[0-9a-f]{32}\Z')
            self.assertIn('no es valida', ' | '.join(self.log))
            self.assertNotIn(c.sala, ' | '.join(self.log))

    def test_siNoPuedeEscribirAvisaLinkTemporal(self):
        self.escribir(self.appdata, 'un archivo donde deberia ir la carpeta')

        c = self.cargar()

        self.assertTrue(c.link_temporal)
        self.assertRegex(c.sala, r'\A[0-9a-f]{32}\Z')
        lector = LectorFalso()
        ventana.Ventana(lector, 'LiveTiming', c.link, c.link_temporal)
        self.assertIn('link temporal', [e[0] for e in lector.etiquetas])
        self.assertEqual(len(set(e[2] for e in lector.etiquetas)), len(lector.etiquetas))
        self.assertLess(max(e[2] for e in lector.etiquetas), lector.tamano[1])

    def test_sinAppdataAvisaLinkTemporal(self):
        with mock.patch.dict(os.environ, {}, clear=True):
            self.assertTrue(lt_config.cargar(self.app).link_temporal)

    def test_siNoPuedeMigrarConservaLaClaveDeConfigIni(self):
        self.escribir(self.appdata, 'un archivo donde deberia ir la carpeta')
        self.escribir(self.ini, 'sala={0}\n'.format(CLAVE))

        c = self.cargar()

        self.assertEqual(c.sala, CLAVE)
        self.assertTrue(c.link_temporal)
        self.assertEqual(self.leer(self.ini), 'sala={0}\n'.format(CLAVE))

    def test_unaRutaBloqueadaEsUnArchivoQueNoExiste(self):
        # Linux da NotADirectoryError donde Windows da FileNotFoundError.
        self.escribir(self.ini, 'sala={0}\n'.format(CLAVE))
        abrir = open

        def bloqueada(ruta, *args, **kwargs):
            if ruta.startswith(self.archivo):
                raise NotADirectoryError(20, 'no es una carpeta')
            return abrir(ruta, *args, **kwargs)

        with mock.patch.object(lt_config, 'open', bloqueada, create=True):
            c = self.cargar()

        self.assertEqual(c.sala, CLAVE)
        self.assertTrue(c.link_temporal)

    def test_noPisaUnArchivoIlegible(self):
        os.makedirs(os.path.dirname(self.archivo))
        self.escribir(self.archivo, CLAVE + '\n')
        abrir = open

        def sin_permiso(ruta, *args, **kwargs):
            if ruta == self.archivo:
                raise PermissionError(13, 'sin permiso')
            return abrir(ruta, *args, **kwargs)

        with mock.patch.object(lt_config, 'open', sin_permiso, create=True):
            c = self.cargar()

        self.assertTrue(c.link_temporal)
        self.assertNotEqual(c.sala, CLAVE)
        self.assertEqual(self.leer(self.archivo), CLAVE + '\n')

    def test_sinAvisoLaVentanaNoDiceLinkTemporal(self):
        lector = LectorFalso()
        ventana.Ventana(lector, 'LiveTiming', 'https://ejemplo.test/s/x', False)

        self.assertNotIn('link temporal', [e[0] for e in lector.etiquetas])


if __name__ == '__main__':
    unittest.main()
