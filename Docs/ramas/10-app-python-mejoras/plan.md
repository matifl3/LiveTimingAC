# Plan: Mejoras de la app de Python

**Rama:** `feature/app-python-mejoras`  
**Depende de:** [07](../07-publicacion-rest-stomp/)  
**Tareas:** T-99 a T-104, con T-99b y T-103b  
**Cubre:** RF: RF-2 · otros: AP-1, AP-2, AP-3, AP-5, AP-6, C6, C9, C14  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

| Cambio | Módulo | Cubre |
| --- | --- | --- |
| Reintentar abrir el socket, con tope de intentos y causa visible | `lt/emisor.py`, `LiveTiming.py`, `lt/ventana.py` | AP-1 |
| Clave en `%APPDATA%\LiveTiming\sala.txt`, migración y «link temporal» | `lt/config.py`, `lt/ventana.py` | AP-2, RF-2 |
| Validar el origen, el formato y el `seq` de los acks | `lt/emisor.py` | AP-3 |
| Validar la clave al arrancar | `lt/config.py` | AP-6 |
| Código del link de 16 caracteres, en su propia línea de la ventana | `lt/config.py`, `lt/ventana.py` | AP-5, RF-2 |

## Modelo de datos

Sin modelo de datos nuevo. La clave pasa de `config.ini` a `%APPDATA%\LiveTiming\sala.txt`: una línea con 32 caracteres. Los tests y `correr_app.py` cambian la ruta con `CONFIG_OVERRIDES['archivo_sala']`, para no tocar la clave real.

## Decisiones justificadas

| # | Decisión | Por qué | Alternativa descartada | Cubre |
| --- | --- | --- | --- | --- |
| D17 | **La app de Python hace el reintento del socket dentro del tick,** sin hilos, a los 5, 10, 20 y 40 s, y después para. | No agrega concurrencia dentro del juego. El DNS bloquea, así que el tope deja las trabas al arranque de la sesión. | Un hilo de reconexión, o reintentar sin fin cada 60 s. | AP-1, C14 |
| D21 | **La clave vive en `%APPDATA%\LiveTiming\`.** | Sobrevive a cualquier reinstalación y no entra en un zip de la carpeta de la app. | Un archivo dentro de la carpeta de la app: se pierde si se borra la carpeta y puede viajar en el zip. | AP-2, RF-2 |
| D22 | **Tests de la app con `unittest`,** con resolutor y reloj falsos y sockets en el puerto 0. | Es librería estándar (C1) y cumple C9, C10 y C11. | Comprobaciones a mano con `listener.py`: no son repetibles. | C9, C11 |

## Estrategia de tests

- `python tests/check_py33.py` debe salir con 0 después de cada cambio.
- Tests en `AppPython/tests/test_*.py`: `python -m unittest discover -s tests`, con Python moderno. Sin DNS ni red reales, sin `sleep`, y sin escribir en el `%APPDATA%` ni en el `config.ini` reales.
- La app real contra el listener con el `ac` falso.

### Reglas y sus tests (C9)

| Mejora | Tests |
| --- | --- |
| AP-1 | `reintentaALos5102040SegundosYPara`, `alResolverEmpiezaAEnviar`, `muestraLaCausaEnLaVentana`, `sinSocketPydNoReintenta` |
| AP-2 | `laClaveSobreviveAPisarConfigIni`, `migraLaClaveDeConfigIni`, `siNoPuedeEscribirAvisaLinkTemporal`, `noPisaUnArchivoIlegible` |
| AP-3 | `aceptaUnAckValido`, `descartaOtroPuerto`, `descartaOtraIp`, `descartaJsonInvalido`, `descartaOtroTipo`, `descartaSeqNoEnviadoORepetido`, `sigueLeyendoTrasUnDatagramaGrande` |
| AP-5 | `elLinkTiene16Caracteres`, `completaLaBarraDeLinkBase` |
| AP-6 | `regeneraUnaClaveInvalida`, `toleraBomYEspacios` |

### Verificación manual

- T-104: prueba dentro de AC contra el backend local, 10 minutos: conectar y abrir el link, apagar y prender el backend, reinstalar, y arrancar con un host que no resuelve. Se confirma en `py_log.txt` que `json` se importa.

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.
