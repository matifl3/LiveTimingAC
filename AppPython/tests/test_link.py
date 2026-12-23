# -*- coding: utf-8 -*-
"""AP-5: codigo del link de 16 caracteres, completo en su propia linea de la ventana.

Uso (desde AppPython/): python -m unittest discover -s tests
"""
import io
import os
import shutil
import sys
import tempfile
import unittest

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(AQUI), 'apps', 'python', 'LiveTiming'))

from lt import config as lt_config  # noqa: E402
from lt import ventana  # noqa: E402

CLAVE = '0123456789abcdef0123456789abcdef'
CODIGO = '0123456789abcdef'


class LectorFalso(object):
    """Anota las etiquetas que crea la ventana: [texto, x, y]."""

    def __init__(self):
        self.etiquetas = []

    def nueva_app(self, nombre, ancho, alto):
        self.tamano = (ancho, alto)

    def nueva_etiqueta(self, app, texto, x, y, tam=None):
        self.etiquetas.append([texto, x, y])
        return len(self.etiquetas) - 1

    def poner_color(self, control, r, g, b, a=1.0):
        pass


class LinkTest(unittest.TestCase):

    def setUp(self):
        # Carpeta temporal: cargar() escribe en config.ini.
        self.carpeta = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.carpeta)

    def cargar(self, link_base):
        archivo = os.path.join(self.carpeta, 'sala.txt')
        return lt_config.cargar(self.carpeta, {'sala': CLAVE, 'link_base': link_base, 'archivo_sala': archivo})

    def test_elLinkTiene16Caracteres(self):
        c = self.cargar('https://ejemplo.test/s/')
        lt_config.escribir_link(self.carpeta, c.link)

        self.assertEqual(c.codigo, CODIGO)
        self.assertEqual(c.link, 'https://ejemplo.test/s/' + CODIGO)
        with io.open(os.path.join(self.carpeta, 'link.txt'), encoding='utf-8') as f:
            self.assertEqual(f.read(), c.link + '\n')

    def test_completaLaBarraDeLinkBase(self):
        self.assertEqual(self.cargar('https://ejemplo.test/s').link, 'https://ejemplo.test/s/' + CODIGO)

    def test_linkBaseVacioUsaElValorPorDefecto(self):
        self.assertEqual(self.cargar('').link, lt_config.DEFAULTS['link_base'] + CODIGO)

    def test_elLinkVaSoloEnSuLineaDeUnaVentanaMasAncha(self):
        lector = LectorFalso()
        link = 'https://un-dominio-bastante-largo.test/s/' + CODIGO

        ventana.Ventana(lector, 'LiveTiming', link)

        ancho, alto = lector.tamano
        self.assertGreaterEqual(ancho, 460)
        con_link = [e for e in lector.etiquetas if link in e[0]]
        self.assertEqual([e[0] for e in con_link], [link])
        y = con_link[0][2]
        self.assertEqual(len([e for e in lector.etiquetas if e[2] == y]), 1)
        self.assertLess(y, alto)


if __name__ == '__main__':
    unittest.main()
