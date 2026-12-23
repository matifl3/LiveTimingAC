# Tareas: Frontend Angular de la sala

**Rama:** `feature/frontend-sala`  
**Depende de:** [07](../07-publicacion-rest-stomp/), [08](../08-limites-y-diagnostico/)  
**Tareas:** T-81 a T-98, con T-83b, T-89b, T-89c y T-98b  
**Cubre:** RF: RF-3, RF-4, RF-5, RF-6, RF-7, RF-8, RF-9 · otros: RC, RB-18 (mensaje «sala llena»), RNF-4, C13  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [x] **T-81** Crear la app Angular en `frontend/` (LTS vigente, TypeScript, standalone, sin SSR) y agregar solo `@stomp/stompjs`.
  *Cubre:* C1, RNF-7. *Hecho cuando:* `ng test --watch=false` pasa y `dependencies` no tiene más que Angular, RxJS, `@stomp/stompjs` y lo que genera `ng new`; en `devDependencies`, solo lo que genera `ng new` (C1).
- [x] **T-82** Archivo `textos` con todos los textos de la interfaz en español.
  *Cubre:* RF-9, C13. *Hecho cuando:* ningún componente tiene texto visible escrito en su plantilla.
- [x] **T-83** Interfaces TypeScript de `EstadoSala` y `AutoEstado`, iguales a RC.
  *Cubre:* RC. *Hecho cuando:* compila y los nombres de los campos coinciden con la spec.
- [x] **T-83b** Ruta `/s/{código}` y pantalla «link inválido».
  *Cubre:* RF-2, RC. *Hecho cuando:* los tests cubren un código válido, la raíz, un largo incorrecto y mayúsculas, sin pedidos en los tres últimos.
- [x] **T-84** `formatos`: tiempo como `m:ss.mmm` y `—` para `null`.
  *Cubre:* RF-9. *Hecho cuando:* los tests cubren 83456 → `1:23.456`, 723456 → `12:03.456`, `null` → `—` y 0 → `—`.
- [x] **T-85** `formatos`: gap con un decimal (`+1.2`) y `+N vueltas`.
  *Cubre:* RF-9, RF-3. *Hecho cuando:* los tests cubren 1234 ms → `+1.2`, 83400 ms → `+83.4`, 0 → `+0.0`, `null` → `—`, 1 vuelta → `+1 vuelta` y 2 → `+2 vueltas`.
- [x] **T-86** `servicio-sala`: pedir la foto inicial por REST y guardarla en un *signal*.
  *Cubre:* RF-8, RC. *Hecho cuando:* los tests con REST simulado dejan el estado cargado; con 400 queda «link inválido», con 429 en la primera carga «cargando» y con 5xx «sin conexión».
- [x] **T-87** `servicio-sala`: suscribirse a STOMP y reemplazar la foto con cada mensaje.
  *Cubre:* RF-5, RC. *Hecho cuando:* un test con STOMP simulado actualiza el *signal* con tres mensajes, no se suscribe con la sala inactiva y cierra la conexión al recibir `inactiva`.
- [x] **T-88** `servicio-sala`: con la sala inactiva reintentar cada 3 s y, pasado un minuto, cada 10 s.
  *Cubre:* RF-8. *Hecho cuando:* un test con reloj simulado cuenta los reintentos a los 3 s y a los 70 s, y el minuto vuelve a empezar tras salir del estado.
- [x] **T-89** `servicio-sala`: reconectar solo al perder la conexión y repetir REST y suscripción.
  *Cubre:* RF-5, RNF-4. *Hecho cuando:* un test corta la conexión simulada, ve «sin conexión» con la tabla conservada y verifica un nuevo pedido REST y una nueva suscripción.
- [x] **T-89b** `servicio-sala`: heartbeats STOMP de 10 s desde un Web Worker.
  *Cubre:* RB-18. *Hecho cuando:* un test comprueba 10000 ms de entrada y de salida y la estrategia de Worker.
- [x] **T-89c** `servicio-sala`: refrescar por REST cada 10 s con la sala abierta y al volver a la pestaña.
  *Cubre:* RF-5, RC. *Hecho cuando:* los tests ven el pedido a los 10 s y al volver a ser visible, y que se descarta la respuesta si llegó un mensaje STOMP después del pedido.
- [x] **T-90** `servicio-sala`: mostrar «sala llena», sin tabla, cuando la suscripción se rechaza con `sala_llena`, y reintentar cada 10 s.
  *Cubre:* RB-18. *Hecho cuando:* un test con el rechazo simulado y reloj simulado deja el estado «sala llena», reintenta a los 10 s sin reconexión automática, mantiene el mensaje mientras reintenta y sale al llegar una foto o a los 2 s sin `ERROR`.
- [x] **T-91** `pantalla-sala`: cabecera con pista, layout, tipo, estado y «sin datos hace N s».
  *Cubre:* RF-4, RF-5. *Hecho cuando:* los tests cubren los estados `activa`, `sin_datos` (con 4900 ms → «hace 4 s») y `finalizada`, los cuatro textos de tipo y `pista` `null`.
- [x] **T-92** `pantalla-sala`: tabla con las columnas de RF-3, en el orden de `posicion`.
  *Cubre:* RF-3, RF-6. *Hecho cuando:* un test comprueba columnas y filas para tres autos, «sin pilotos todavía» con `autos` vacío y `—` con `vueltas` `null`.
- [x] **T-93** Desconectados atenuados al final y marcado de `viejo`.
  *Cubre:* RF-3, RF-5. *Hecho cuando:* los tests comprueban la clase de atenuado en la fila `desconectado` y la de dato viejo en una fila `viejo` de una sala `activa`, pero no en `sin_datos`.
- [x] **T-94** `marcas-vuelta`: violeta para `mejorGlobal` y verde para `mejorPersonal`, con un marcador además del color.
  *Cubre:* RF-7. *Hecho cuando:* los tests comprueban color y marcador (`◆` violeta, `▲` verde) y el contraste es de 4,5:1 o más.
- [x] **T-95** Mensaje «sala no activa, esperando datos» con la sala inactiva.
  *Cubre:* RF-8. *Hecho cuando:* un test con estado `inactiva` muestra el texto y no la tabla.
- [x] **T-96** Que el nombre de piloto y de auto se muestre siempre como texto.
  *Cubre:* RC, RNF-9. *Hecho cuando:* un test con `<b>x</b>` como piloto muestra esas letras tal cual y no negrita.
- [x] **T-97** Diseño que se adapta al celular: dos líneas por auto en menos de 600 px y nombres cortados con `…`.
  *Cubre:* RF-9. *Hecho cuando:* en DevTools a 360 px, con nombres de 64 caracteres, se ven todos los datos y no hay scroll horizontal.
- [x] **T-98** Prueba manual de punta a punta con el proxy de desarrollo.
  *Cubre:* RF-1 a RF-9. *Hecho cuando:* con backend (`livetiming.origen-publico=http://localhost:4200`), `correr_app.py` y `ng serve` con `proxy.conf.json`, la URL `/s/` más los primeros 16 caracteres de la clave muestra 20 autos, DevTools cuenta unos 2 mensajes STOMP por segundo y al cortar el simulador pasa a «sin datos». Se prueba en Chrome y Edge; Firefox y Safari quedan sin verificar.
- [x] **T-98b** Sumar `ng test --watch=false` a la CI.
  *Cubre:* C12. *Hecho cuando:* el PR de la rama muestra el job del frontend en verde.
