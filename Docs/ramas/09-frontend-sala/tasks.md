# Tareas: Frontend Angular de la sala

**Rama:** `feature/frontend-sala`  
**Depende de:** [07](../07-publicacion-rest-stomp/)  
**Tareas:** T-81 a T-98  
**Cubre:** RF: RF-3, RF-4, RF-5, RF-6, RF-7, RF-8, RF-9 · otros: RC, RB-18 (mensaje «sala llena»), RNF-4, C13  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [ ] **T-81** Crear la app Angular en `frontend/` (LTS vigente, TypeScript, standalone, sin SSR) y agregar solo `@stomp/stompjs`.
  *Cubre:* C1, RNF-7. *Hecho cuando:* `ng test --watch=false` pasa y `package.json` no tiene otras dependencias que Angular, RxJS y `@stomp/stompjs`.
- [ ] **T-82** Archivo `textos` con todos los textos de la interfaz en español.
  *Cubre:* RF-9, C13. *Hecho cuando:* ningún componente tiene texto visible escrito en su plantilla.
- [ ] **T-83** Interfaces TypeScript de `EstadoSala` y `AutoEstado`, iguales a RC.
  *Cubre:* RC. *Hecho cuando:* compila y los nombres de los campos coinciden con la spec.
- [ ] **T-84** `formatos`: tiempo como `m:ss.mmm` y `—` para `null`.
  *Cubre:* RF-9. *Hecho cuando:* los tests cubren 83456 → `1:23.456`, `null` → `—` y 0 → `—`.
- [ ] **T-85** `formatos`: gap con un decimal (`+1.2`) y `+N vueltas`.
  *Cubre:* RF-9, RF-3. *Hecho cuando:* los tests cubren 1234 ms → `+1.2`, `null` → `—` y 2 vueltas → `+2 vueltas`.
- [ ] **T-86** `servicio-sala`: pedir la foto inicial por REST y guardarla en un *signal*.
  *Cubre:* RF-8, RC. *Hecho cuando:* un test con REST simulado deja el estado cargado.
- [ ] **T-87** `servicio-sala`: suscribirse a STOMP y reemplazar la foto con cada mensaje.
  *Cubre:* RF-5, RC. *Hecho cuando:* un test con STOMP simulado actualiza el *signal* con tres mensajes.
- [ ] **T-88** `servicio-sala`: con la sala inactiva reintentar cada 3 s y, pasado un minuto, cada 10 s.
  *Cubre:* RF-8. *Hecho cuando:* un test con reloj simulado cuenta los reintentos a los 3 s y a los 70 s.
- [ ] **T-89** `servicio-sala`: reconectar solo al perder la conexión y repetir REST y suscripción.
  *Cubre:* RF-5, RNF-4. *Hecho cuando:* un test corta la conexión simulada y verifica un nuevo pedido REST y una nueva suscripción.
- [ ] **T-90** `servicio-sala`: mostrar «sala llena», sin tabla, cuando la suscripción se rechaza con `sala_llena`, y reintentar cada 10 s.
  *Cubre:* RB-18. *Hecho cuando:* un test con el rechazo simulado y reloj simulado deja el estado «sala llena», reintenta a los 10 s y sale del estado cuando el reintento se acepta.
- [ ] **T-91** `pantalla-sala`: cabecera con pista, layout, tipo, estado y «sin datos hace N s».
  *Cubre:* RF-4, RF-5. *Hecho cuando:* los tests cubren los estados `activa`, `sin_datos` y `finalizada`.
- [ ] **T-92** `pantalla-sala`: tabla con las columnas de RF-3, en el orden de `posicion`.
  *Cubre:* RF-3, RF-6. *Hecho cuando:* un test comprueba columnas y filas para tres autos.
- [ ] **T-93** Desconectados atenuados al final y marcado de `viejo`.
  *Cubre:* RF-3, RF-5. *Hecho cuando:* un test comprueba la clase de atenuado en la fila con estado `desconectado`.
- [ ] **T-94** `marcas-vuelta`: violeta para `mejorGlobal` y verde para `mejorPersonal`, con un marcador además del color.
  *Cubre:* RF-7. *Hecho cuando:* los tests comprueban color y marcador en los dos casos.
- [ ] **T-95** Mensaje «sala no activa, esperando datos» con la sala inactiva.
  *Cubre:* RF-8. *Hecho cuando:* un test con estado `inactiva` muestra el texto y no la tabla.
- [ ] **T-96** Que el nombre de piloto y de auto se muestre siempre como texto.
  *Cubre:* RC, RNF-9. *Hecho cuando:* un test con `<b>x</b>` como piloto muestra esas letras tal cual y no negrita.
- [ ] **T-97** Diseño que se adapta al celular.
  *Cubre:* RF-9. *Hecho cuando:* en DevTools a 360 px de ancho la página no tiene scroll horizontal.
- [ ] **T-98** Prueba manual de punta a punta con el proxy de desarrollo.
  *Cubre:* RF-1 a RF-9. *Hecho cuando:* con backend, `correr_app.py` y `ng serve`, la tabla muestra 20 autos y se actualiza dos veces por segundo, y al cortar el simulador pasa a «sin datos».
