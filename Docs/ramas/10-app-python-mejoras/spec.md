# Spec: Mejoras de la app de Python

**Rama:** `feature/app-python-mejoras`  
**Depende de:** [07](../07-publicacion-rest-stomp/)  
**Tareas:** T-99 a T-104  
**Cubre:** RF: RF-2 · otros: AP-1, AP-2, AP-3, AP-5, C6, C14  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Objetivo

Aplicar las cinco mejoras pendientes de la app de AC sin cambiar el formato de los paquetes.

## Entra en esta rama

- Código del link de 16 caracteres.
- Clave en un archivo aparte.
- Validación de los acks.
- Reintento del socket dentro del tick.
- README actualizado y prueba en el juego real.

## No entra en esta rama

- Cambios en el protocolo UDP (C6).
- Lectura del PIN y del tiempo restante: V2.
- Entregar con `diagnostico=0` y el host real: rama 11 (AP-4).

## Funcionalidades del MVP que cubre

- **RF-2:** Link estable por piloto, armado con el código de la sala (16 caracteres).

## Requisitos de la spec general que se implementan

Texto tomado de la spec general. Si difiere de ella, manda la spec general.

### Mejoras pendientes de la app

- **AP-1:** Reintentar abrir el socket si falla el DNS o la red al arrancar; hoy se intenta una sola vez.
- **AP-2:** Guardar la clave en un archivo aparte de `config.ini`, para que un zip de reinstalación no la pise.
- **AP-3:** Validar que los acks vengan del backend: misma IP y puerto configurados, formato JSON con `t` igual a `ack`, y `seq` que la app ya haya enviado. Cualquier otro se descarta.
- **AP-4:** Entregar con `diagnostico=0` y el host real.
- **AP-5:** Alargar el código del link a 16 caracteres.

### Partes de la app que se tocan

| Área | Qué hace |
| --- | --- |
| Red | Socket UDP no bloqueante, DNS resuelto una sola vez, JSON armado con un codificador propio ASCII. Cuenta lo descartado si el envío falla. |
| Sala y link | Genera una clave aleatoria de 128 bits la primera vez y la guarda. Arma el link con el código de la sala y lo escribe en `link.txt`. |
| Conexión | Marca Conectado si recibió un `ack` en los últimos 5 s. Un paquete que el backend rechaza (límites, tipo no soportado, código duplicado) no recibe ack: el piloto ve Sin conexión con el motivo «esperando ack». |
| Ventana | Panel de 300x125 con estado, paquetes, acks, cantidad de autos y link. |
| Compatibilidad | Python 3.3 de AC: sin f-strings ni librerías externas, con `_socket.pyd` x64 en `stdlib64/`. |

## Criterios de aceptación

- [ ] Todas las tareas de `tasks.md` están tildadas (T-99 a T-104).
- [ ] Pasa `cd AppPython && python tests/check_py33.py`.
- [ ] Cada regla de esta rama tiene su test con el nombre de la matriz del plan (C9).
- [ ] No hay nada fuera de la lista «Entra en esta rama» (C3).
- [ ] La rama entra a `developer` por pull request (C15).
