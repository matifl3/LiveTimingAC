# Tareas: Seguir a un piloto

**Rama:** `feature/seguir-piloto`  
**Depende de:** [12](../12-vueltas-y-ritmo/)  
**Tareas:** T-132 a T-140  
**Cubre:** RF-1 a RF-26 · otros: RNF-1 a RNF-4, C3, C4, C11, C13  
**Ver también:** [Spec](spec.md) · [Plan](plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos se corren en `frontend/` y en todas `npx ng test --watch=false` termina en verde. Los tests se escriben primero. Los textos nuevos de cada tarea van a `textos.ts` (RNF-3).

## Lógica

- [x] **T-132** `seguimiento.ts`: `leerLugar`, `actualizarSeguido` y `vecinos`.
  *Cubre:* RF-4, RF-5, RF-6, RF-8, RF-10, RF-16. *Hecho cuando:* `seguimiento.spec.ts` pasa con lugares válidos e inválidos, lugar vacío, cambio de nombre, seguido desconectado, líder y último.
- [x] **T-133** `tendencia.ts`: `medir` y `describir`.
  *Cubre:* RF-11 a RF-15, RF-17. *Hecho cuando:* `tendencia.spec.ts` pasa con acerca y aleja de los dos lados, 99 y 100 ms, boxes, dato viejo, cambio de vecino, vueltas que bajan o saltan, y práctica.
- [x] **T-134** `eventos.ts`: `detectar`, `proximoVencimiento`, `sinBase` y `visibles`.
  *Cubre:* RF-18, RF-19, RF-21, RF-23. *Hecho cuando:* `eventos.spec.ts` pasa con los cinco textos, 2999 y 3000 ms, vuelta a la posición registrada, tercera posición, desconectado sin cambio de posición, tope de 50 por piloto y filtro.
- [x] **T-135** `servicio-seguimiento.ts`: estado, interrupciones, reinicios, temporizador y dirección.
  *Cubre:* RF-1, RF-2, RF-8, RF-9, RF-15, RF-19, RF-24, RF-25. *Hecho cuando:* `servicio-seguimiento.spec.ts` pasa: la dirección cambia sin sumar historial, un corte y una reconexión o un `sin_datos` no generan eventos, y un reinicio o la sala inactiva vacían el feed.

## Pantalla

- [x] **T-136** Botón «Seguir» o «Dejar de seguir» en el panel, entrada `piloto` y marca de la fila.
  *Cubre:* RF-1, RF-4, RF-6, RF-7. *Hecho cuando:* los tests muestran que seguir desde el panel pone `?piloto=N`, que abrir esa dirección marca la fila con `★` y que un valor inválido muestra la sala sin marca.
- [x] **T-137** `barra-seguimiento`: seguido, «Dejar de seguir», aviso y vecinos.
  *Cubre:* RF-2, RF-3, RF-8, RF-11, RF-16, RF-17. *Hecho cuando:* `barra-seguimiento.spec.ts` pasa con nombre, «esperando al lugar N», aviso que se cierra, carrera con uno y dos vecinos, y práctica sin vecinos.
- [x] **T-138** `feed-eventos`, botón «Eventos» y un solo lugar para panel o feed.
  *Cubre:* RF-20, RF-22, RF-23, RF-26. *Hecho cuando:* `feed-eventos.spec.ts` y `pantalla-sala.spec.ts` pasan con orden, filtro, «sin eventos todavía», cerrar y que abrir uno cierra el otro.

## Cierre

- [x] **T-139** Volcar lo nuevo en la spec general (seguir y feed, sin aviso sonoro), el plan maestro y `Docs/task.md`.
  *Cubre:* C3. *Hecho cuando:* cada módulo nuevo del plan tiene su fila en el plan maestro y buscar «sonoro» en la spec general y en `Docs/task.md` no da resultados.
- [x] **T-140** Prueba de punta a punta en Chrome con el simulador en carrera.
  *Cubre:* RNF-1, RNF-2, RNF-4, RF-22. *Hecho cuando:* a 360, 600, 1000 y 1280 px con nombres de 64 caracteres no hay scroll horizontal; el feed va a pantalla completa a 999 px y al costado a 1000; un cambio se ve en menos de 1 s; y `git diff --stat developer` no muestra cambios en `backend/`, `AppPython/` ni `package.json`.
