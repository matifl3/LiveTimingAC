# Spec: Mejoras de la app de Python

**Rama:** `feature/app-python-mejoras`  
**Depende de:** [07](../07-publicacion-rest-stomp/)  
**Tareas:** T-99 a T-104, con T-99b y T-103b  
**Cubre:** RF: RF-2 · otros: AP-1, AP-2, AP-3, AP-5, AP-6, C6, C9, C14  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Aplicar las mejoras pendientes de la app de AC (AP-1, AP-2, AP-3, AP-5 y AP-6) sin cambiar el formato de los paquetes. AP-4 queda en la rama 11.

## Entra en esta rama

- Código del link de 16 caracteres, visible completo en la ventana.
- Validación de la clave de sala al arrancar.
- Clave en `%APPDATA%\LiveTiming\sala.txt`, con migración desde `config.ini`.
- Validación de los acks.
- Reintento del socket dentro del tick, con un tope de intentos.
- Tests automáticos de la app con `unittest` (librería estándar) y su paso en la CI.
- `link.txt` en `.gitignore`.
- README y comentarios de `config.ini` actualizados, y prueba en el juego real.

## No entra en esta rama

- Cambios en el protocolo UDP (C6).
- Lectura del PIN y del tiempo restante: V2.
- Entregar con `diagnostico=0` y el host real: rama 11 (AP-4).
- Reconectar tras una caída de red o un cambio de IP del backend con el socket ya abierto.
- Que `listener.py` devuelva error con paquetes inválidos (T-113): queda como pendiente en `MEMORY.md`.

## Funcionalidades del MVP que cubre

- **RF-2:** Link estable por piloto, armado con el código de la sala (16 caracteres).

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Mejoras pendientes de la app

- **AP-1:** Reintentar abrir el socket si falla al arrancar. Reintentos a los 5, 10, 20 y 40 s, dentro del tick; después no se intenta más. La ventana muestra la causa («no resuelve el host», «red no disponible» o «falta _socket.pyd», que no se reintenta).
- **AP-2:** Guardar la clave en `%APPDATA%\LiveTiming\sala.txt`. Migra la de `config.ini`; si no se puede leer o escribir, clave de la sesión y aviso «link temporal».
- **AP-3:** Aceptar solo acks de la IP y el puerto de destino, con JSON de objeto, `t` igual a `ack` y `seq` entero, ya enviado y mayor que el último aceptado. Los descartados se cuentan y se loguea el primero y cada 500.
- **AP-5:** Alargar el código del link a 16 caracteres, visible completo en la ventana.
- **AP-6:** Validar la clave al arrancar: 32 caracteres `0-9a-f` en minúscula; si no, generar otra y avisarlo en el log.

### Partes de la app que se tocan

| Área | Qué hace |
| --- | --- |
| Red | Socket UDP no bloqueante. El DNS se resuelve al abrir el socket y, una vez logrado, no se repite. |
| Sala y link | Clave aleatoria de 128 bits en `%APPDATA%\LiveTiming\sala.txt`. Arma el link con el código de la sala y lo escribe en `link.txt`. |
| Conexión | Marca Conectado si recibió un `ack` en los últimos 5 s. Un paquete que el backend rechaza (límites, tipo no soportado, código duplicado) no recibe ack: el piloto ve Sin conexión con el motivo «esperando ack». |
| Ventana | Estado, paquetes, acks, cantidad de autos y el link en su propia línea. |
| Compatibilidad | Python 3.3 de AC: sin f-strings ni librerías externas, con `_socket.pyd` x64 en `stdlib64/`. |

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas.
- [ ] Pasa `cd AppPython && python -m unittest discover -s tests`, y la CI lo corre.
- [ ] Pasa `cd AppPython && python tests/check_py33.py`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).
