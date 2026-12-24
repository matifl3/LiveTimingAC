# -*- coding: utf-8 -*-
"""Lo que se versiona, y por lo tanto viaja en el zip, no lleva claves ni links."""
import io
import os
import sys
import unittest

AQUI = os.path.dirname(os.path.abspath(__file__))
APP = os.path.join(os.path.dirname(AQUI), 'apps', 'python', 'LiveTiming')
REPO = os.path.dirname(os.path.dirname(AQUI))
sys.path.insert(0, APP)

from lt import config as lt_config  # noqa: E402


class DistribucionTest(unittest.TestCase):

    def test_configIniNoTraeSala(self):
        self.assertNotIn('sala', lt_config.leer_ini(os.path.join(APP, 'config.ini')))

    def test_linkTxtNoSeVersiona(self):
        with io.open(os.path.join(REPO, '.gitignore'), encoding='utf-8') as f:
            self.assertIn('link.txt', f.read().split())

    def test_laCiCorreLosTestsDeLaApp(self):
        with io.open(os.path.join(REPO, '.github', 'workflows', 'ci.yml'), encoding='utf-8') as f:
            self.assertIn('run: python -m unittest discover -s tests', f.read())


if __name__ == '__main__':
    unittest.main()
