# -*- coding: utf-8 -*-
"""acsys FALSO para pruebas fuera del juego. Los valores numericos son inventados:
solo importa que el lector los use a traves de getattr(acsys.CS, ...)."""


class CS(object):
    SpeedMS = 0
    SpeedMPH = 1
    SpeedKMH = 2
    LapTime = 10
    LastLap = 11
    BestLap = 12
    LapCount = 13
    NormalizedSplinePosition = 20
    WorldPosition = 21
    RaceFinished = 22
