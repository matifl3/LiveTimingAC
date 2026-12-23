# -*- coding: utf-8 -*-
"""AP-6: la clave de sala se valida al arrancar."""
import io
import os
import shutil
import sys
import tempfile
import unittest

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(AQUI), 'apps', 'python', 'LiveTiming'))

from lt import config as lt_config  # noqa: E402

CLAVE = '0123456789abcdef0123456789abcdef'


class ClaveTest(unittest.TestCase):

    def setUp(self):
        # Carpeta temporal: cargar() escribe en config.ini.
        self.carpeta = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.carpeta)
        self.ini = os.path.join(self.carpeta, 'config.ini')
        self.log = []

    def escribir_ini(self, texto, encoding='utf-8'):
        with io.open(self.ini, 'w', encoding=encoding) as f:
            f.write(texto)

    def cargar(self):
        return lt_config.cargar(self.carpeta, log=self.log.append)

    def test_regeneraUnaClaveInvalida(self):
        invalidas = [CLAVE[:-1], CLAVE + '0', CLAVE.upper(), 'g' + CLAVE[1:], CLAVE[:16] + ' ' + CLAVE[17:]]
        for invalida in invalidas:
            self.log = []
            self.escribir_ini('sala={0}\n'.format(invalida))

            clave = self.cargar().sala

            self.assertRegex(clave, r'\A[0-9a-f]{32}\Z', invalida)
            self.assertEqual(lt_config.leer_ini(self.ini)['sala'], clave, invalida)
            avisos = ' | '.join(self.log)
            self.assertIn('no es valida', avisos, invalida)
            # Ni la clave vieja ni la nueva van al log (C8).
            self.assertNotIn(invalida, avisos)
            self.assertNotIn(clave, avisos)

    def test_conservaUnaClaveValidaSinAvisar(self):
        self.escribir_ini('sala={0}\n'.format(CLAVE))

        self.assertEqual(self.cargar().sala, CLAVE)
        self.assertEqual(self.log, [])

    def test_sinClaveGeneraUnaSinAvisarQueEraInvalida(self):
        self.escribir_ini('sala=\n')

        self.assertRegex(self.cargar().sala, r'\A[0-9a-f]{32}\Z')
        self.assertNotIn('no es valida', ' | '.join(self.log))

    def test_toleraBomYEspacios(self):
        self.escribir_ini('  sala =  {0}  \n'.format(CLAVE), encoding='utf-8-sig')

        self.assertEqual(self.cargar().sala, CLAVE)
        self.assertEqual(self.log, [])


if __name__ == '__main__':
    unittest.main()
