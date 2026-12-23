# -*- coding: utf-8 -*-
"""AP-3: solo cuentan los acks del backend al que se envia.

Sockets en loopback con puerto 0 (C11); se espera con select, sin sleep.
"""
import os
import select
import socket
import sys
import unittest

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(AQUI), 'apps', 'python', 'LiveTiming'))

from lt.emisor import Emisor  # noqa: E402


class SocketLleno(object):
    """Socket cuyo envio no entra en el buffer: el datagrama no sale."""

    def sendto(self, data, destino):
        raise BlockingIOError()


class AcksTest(unittest.TestCase):

    def setUp(self):
        self.backend = self.abrir_socket('127.0.0.1', 0)
        self.puerto = self.backend.getsockname()[1]
        self.log = []
        self.emisor = Emisor('127.0.0.1', self.puerto, 'a' * 32, 'bbbbbbbb', log=self.log.append)
        self.assertTrue(self.emisor.abrir())
        self.addCleanup(self.emisor.cerrar)
        self.log[:] = []
        for _ in range(3):  # seq 1 a 3 enviados
            self.assertEqual(self.emisor.enviar('timing', {'ts': 0}, []), 1)

    def abrir_socket(self, ip, puerto):
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.bind((ip, puerto))
        self.addCleanup(s.close)
        return s

    def recibir(self, datos, desde=None):
        """Manda datagramas a la app y devuelve cuantos acks acepto."""
        destino = ('127.0.0.1', self.emisor.sock.getsockname()[1])
        for d in datos:
            (desde or self.backend).sendto(d, destino)
        self.assertTrue(select.select([self.emisor.sock], [], [], 2)[0], 'no llego nada')
        return self.emisor.leer_acks()

    def descartado(self, dato, desde=None):
        antes = self.emisor.acks_descartados
        self.assertEqual(self.recibir([dato], desde), 0, dato)
        self.assertEqual(self.emisor.acks_descartados, antes + 1, dato)
        self.assertIsNone(self.emisor.segundos_sin_ack(), dato)

    def test_aceptaUnAckValido(self):
        self.assertEqual(self.recibir([b'{"t":"ack","seq":2}']), 1)
        # Los campos extra se ignoran (el PIN de V2).
        self.assertEqual(self.recibir([b' { "seq": 3, "pin": "123456", "t": "ack" } ']), 1)

        self.assertEqual(self.emisor.acks, 2)
        self.assertEqual(self.emisor.acks_descartados, 0)
        self.assertIsNotNone(self.emisor.segundos_sin_ack())

    def test_descartaOtroPuerto(self):
        self.descartado(b'{"t":"ack","seq":2}', self.abrir_socket('127.0.0.1', 0))

    def test_descartaOtraIp(self):
        self.descartado(b'{"t":"ack","seq":2}', self.abrir_socket('127.0.0.2', self.puerto))

    def test_descartaJsonInvalido(self):
        for dato in (b'"ack"', b'["ack"]', b'{"t":"ack","seq":2', b'{"t":"ack","seq":2}x', b'\xff"ack"',
                     b'{"t":"ack"}', b'{"t":"ack","seq":"2"}', b'{"t":"ack","seq":2.0}', b'{"t":"ack","seq":true}'):
            self.descartado(dato)

    def test_descartaOtroTipo(self):
        for dato in (b'{"t":"timing","seq":2}', b'{"seq":2,"nota":"ack"}'):
            self.descartado(dato)

    def test_descartaSeqNoEnviadoORepetido(self):
        for seq in (0, -1, 4):
            self.descartado('{{"t":"ack","seq":{0}}}'.format(seq).encode('ascii'))

        real, self.emisor.sock = self.emisor.sock, SocketLleno()
        self.emisor.enviar('timing', {'ts': 0}, [])  # seq 4: no sale
        self.emisor.sock = real
        self.descartado(b'{"t":"ack","seq":4}')

        self.assertEqual(self.recibir([b'{"t":"ack","seq":2}']), 1)
        self.assertEqual(self.recibir([b'{"t":"ack","seq":2}']), 0, 'repetido')
        self.assertEqual(self.recibir([b'{"t":"ack","seq":1}']), 0, 'atrasado')
        self.assertEqual(self.recibir([b'{"t":"ack","seq":3}']), 1)

    def test_sigueLeyendoTrasUnDatagramaGrande(self):
        grande = b'{"t":"ack","seq":1,"relleno":"' + b'x' * 3000 + b'"}'

        self.assertEqual(self.recibir([grande, b'{"t":"ack","seq":2}']), 1)

        self.assertEqual(self.emisor.acks_descartados, 1)

    def test_elLimiteEsDe2048Bytes(self):
        def ack(seq, largo):
            base = '{{"t":"ack","seq":{0},"relleno":""}}'.format(seq)
            return base.replace('""', '"' + 'x' * (largo - len(base)) + '"').encode('ascii')

        self.descartado(ack(1, 2049))
        self.assertEqual(self.recibir([ack(2, 2048)]), 1)

    def test_logueaElPrimeroYCada500(self):
        for _ in range(10):
            self.recibir([b'basura'] * 50)
            while self.emisor.acks_descartados % 50:
                self.emisor.leer_acks()

        self.assertEqual(self.emisor.acks_descartados, 500)
        self.assertEqual(len(self.log), 2, self.log)
        self.assertIn('vez 1', self.log[0])
        self.assertIn('vez 500', self.log[1])


if __name__ == '__main__':
    unittest.main()
