stdlib64 - modulo de socket para el Python 3.3 embebido en Assetto Corsa
========================================================================

AC trae Python 3.3.5 de 64 bits con la libreria estandar en
<AC>\system\x64\python33.zip (incluye socket.py), pero NO trae la extension en C
_socket.pyd. LiveTiming.py agrega esta carpeta al principio de sys.path.

Que va aca (verificado con el log de AC):

    _socket.pyd   Python 3.3, 64 bits (importa python33.dll y msvcr100.dll)

socket.py NO hace falta: AC lo carga desde python33.zip.

Como conseguirlo:
  a) Copiarlo de otra app de AC que ya lo traiga en su version de 64 bits
     (p. ej. apps\python\RealPenalty\utilities\Lib64\_socket.pyd).
     Ojo: la carpeta "Lib" (sin 64) de esas apps suele ser de 32 bits y no sirve.
  b) Sacarlo del instalador oficial sin instalar:
         https://www.python.org/ftp/python/3.3.5/python-3.3.5.amd64.msi
         msiexec /a python-3.3.5.amd64.msi /qb TARGETDIR=C:\py33
     y copiar C:\py33\DLLs\_socket.pyd.

Como confirmar que anda: con diagnostico=1 en config.ini, en
Documentos\Assetto Corsa\logs\py_log.txt aparece
    [LiveTiming] DIAG import _socket: OK (...\stdlib64\_socket.pyd)
    [LiveTiming] UDP listo -> 127.0.0.1:9600
