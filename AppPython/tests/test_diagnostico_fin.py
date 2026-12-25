# -*- coding: utf-8 -*-
"""Diagnostico de fin de sesion (T-152): que anota en el log y cuando."""
import os
import struct
import sys
import unittest
from unittest import mock

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, 'fake_ac'))
sys.path.insert(0, os.path.join(os.path.dirname(AQUI), 'apps', 'python', 'LiveTiming'))

import ac  # noqa: E402
import LiveTiming  # noqa: E402
from lt import lector  # noqa: E402


def graficos(status=2, session=2, restante=60000.0, vueltas=5, bandera=0):
    b = bytearray(lector.TAM_GRAFICOS)
    struct.pack_into('<ii', b, 4, status, session)
    struct.pack_into('<f', b, 152, restante)
    struct.pack_into('<i', b, 172, vueltas)
    struct.pack_into('<i', b, 268, bandera)
    return b


def estaticos(por_tiempo=0, extra=0):
    b = bytearray(lector.TAM_ESTATICOS)
    struct.pack_into('<ii', b, 596, por_tiempo, extra)
    return b


class DiagnosticoFinTest(unittest.TestCase):

    def setUp(self):
        ac.configurar(n_autos=2, silencioso=True)
        self.log = []
        parche = mock.patch.object(lector, 'log', self.log.append)
        parche.start()
        self.addCleanup(parche.stop)
        self.lector = lector.Lector()
        # Mutables: la app las abre una sola vez.
        self.memorias = {'acpmf_graphics': graficos(), 'acpmf_static': estaticos()}
        self.lector._abrir_memoria = lambda nombre, tam: self.memorias[nombre]

    def paso(self, ts):
        """Un tick; devuelve lo que se anoto en ese tick."""
        del self.log[:]
        self.lector.diagnostico_fin(ts, self.lector.leer_autos())
        return list(self.log)

    def de_autos(self, lineas):
        return [x for x in lineas if 'FIN auto' in x]

    def de_sesion(self, lineas):
        return [x for x in lineas if 'FIN sesion' in x]

    def test_anotaElEstadoInicialYNoRepiteSinCambios(self):
        primero = self.paso(500)
        self.assertEqual(len(self.de_autos(primero)), 2)
        self.assertEqual(len(self.de_sesion(primero)), 1)
        self.assertEqual(self.paso(1000), [])

    def test_anotaTerminoVueltasYConectadoConSuPosicion(self):
        self.paso(500)
        for clave, valor in (('termino', 1), ('vueltas', 3), ('conectado', False)):
            ac._sim['autos'][1][clave] = valor
            lineas = self.de_autos(self.paso(1000))
            self.assertTrue([x for x in lineas if 'auto 1' in x], clave)
        self.assertIn('ts=1000', lineas[-1])
        self.assertIn('RaceFinished=1', lineas[-1])
        self.assertIn('posVivo=', lineas[-1])

    def test_anotaCuandoSeBorraLaMejor(self):
        ac._sim['autos'][0]['mejor'] = 90000
        self.paso(500)
        ac._sim['autos'][0]['mejor'] = 0
        self.assertEqual(len(self.de_autos(self.paso(1000))), 1)

    def test_losCambiosDePosicionSoloDesdeQueAlguienTermino(self):
        self.paso(500)
        ac._sim['autos'][1]['dist'] = 0.0
        self.assertEqual(self.paso(1000), [])
        ac._sim['autos'][1]['termino'] = 1
        self.paso(1500)
        ac._sim['autos'][1]['dist'] = -50.0
        self.assertEqual(len(self.de_autos(self.paso(2000))), 2)

    def test_laBanderaACuadrosTambienActivaLasPosiciones(self):
        self.memorias['acpmf_graphics'][:] = graficos(bandera=5)
        self.paso(500)
        ac._sim['autos'][1]['dist'] = 0.0
        self.assertEqual(len(self.de_autos(self.paso(1000))), 2)

    def test_laSesionSeAnotaCada10SegundosYAlCambiar(self):
        linea = self.de_sesion(self.paso(500))[0]
        for parte in ('status=2', 'session=2', 'sessionTimeLeft=60000.0', 'numberOfLaps=5', 'flag=0',
                      'isTimedRace=0', 'hasExtraLap=0'):
            self.assertIn(parte, linea)
        self.memorias['acpmf_graphics'][:] = graficos(restante=50000.0)
        self.assertEqual(self.paso(10499), [])
        self.assertEqual(len(self.de_sesion(self.paso(10500))), 1)
        self.memorias['acpmf_graphics'][:] = graficos(session=1)
        self.assertEqual(len(self.de_sesion(self.paso(11000))), 1)

    def test_sinMemoriaCompartidaSigueConLosAutos(self):
        self.lector._abrir_memoria = lector.Lector._abrir_memoria.__get__(self.lector)
        with mock.patch.dict(sys.modules, {'mmap': None}):
            lineas = self.paso(500)
            self.assertEqual(len(self.de_autos(lineas)), 2)
            self.assertIn('session=None', self.de_sesion(lineas)[0])
            self.assertEqual(self.paso(1000), [])

    def test_sinRaceFinishedAnotaNone(self):
        del self.lector.cs['RaceFinished']
        self.assertIn('RaceFinished=None', self.de_autos(self.paso(500))[0])

    def test_soloCorreConDiagnosticoYSuErrorNoCortaElEnvio(self):
        for diagnostico, llamadas in ((0, 0), (1, 1)):
            falso = mock.Mock()
            falso.leer_autos.return_value = []
            falso.leer_sesion.return_value = {'pista': '', 'layout': '', 'tipo': 2, 'servidor': '', 'autos': []}
            falso.diagnostico_fin.side_effect = RuntimeError('fallo')
            emisor = mock.Mock()
            cfg = mock.Mock(diagnostico=diagnostico, intervalo=0.5)
            with mock.patch.multiple(LiveTiming, _cfg=cfg, _lector=falso, _emisor=emisor, _ventana=None, _t0=0.0,
                                     _acum=0.0, _errores={}, _firma_sesion=None, _ultima_sesion=None,
                                     _diag_hechos=LiveTiming.VOLCADOS_DIAG):
                LiveTiming.acUpdate(1.0)
            self.assertEqual(falso.diagnostico_fin.call_count, llamadas)
            self.assertEqual([c[0][0] for c in emisor.enviar.call_args_list], ['sesion', 'timing'])


if __name__ == '__main__':
    unittest.main()
