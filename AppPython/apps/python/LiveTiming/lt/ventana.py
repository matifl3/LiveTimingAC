# -*- coding: utf-8 -*-
"""Ventana de estado de la app. No importa `ac`: dibuja a traves del lector."""

ANCHO = 460
ALTO = 140

VERDE = (0.3, 1.0, 0.4)
ROJO = (1.0, 0.35, 0.3)
GRIS = (0.8, 0.8, 0.8)


class Ventana(object):

    def __init__(self, lector, nombre, link, link_temporal=False):
        self.lector = lector
        self.app = lector.nueva_app(nombre, ANCHO, ALTO)
        self.estado = lector.nueva_etiqueta(self.app, 'Iniciando...', 10, 30, 16)
        self.paquetes = lector.nueva_etiqueta(self.app, 'Paquetes: 0', 10, 55)
        self.autos = lector.nueva_etiqueta(self.app, 'Autos: 0', 10, 75)
        self.link = lector.nueva_etiqueta(self.app, link, 10, 95, 14)
        if link_temporal:
            aviso = lector.nueva_etiqueta(self.app, 'link temporal', 10, 115, 14)
            lector.poner_color(aviso, ROJO[0], ROJO[1], ROJO[2], 1.0)
        self._ultimo = {}

    def _poner(self, control, texto, color=None):
        """Solo toca la UI si algo cambio."""
        if self._ultimo.get(control) == (texto, color):
            return
        self._ultimo[control] = (texto, color)
        self.lector.poner_texto(control, texto)
        if color is not None:
            self.lector.poner_color(control, color[0], color[1], color[2], 1.0)

    def actualizar(self, conectado, detalle, enviados, acks, autos):
        if conectado:
            self._poner(self.estado, 'Conectado', VERDE)
        else:
            self._poner(self.estado, 'Sin conexión' +(' (' + detalle + ')' if detalle else ''), ROJO)
        self._poner(self.paquetes, 'Paquetes: {0}  (acks {1})'.format(enviados, acks), GRIS)
        self._poner(self.autos, 'Autos: {0}'.format(autos), GRIS)
