# Tareas: Datos de carrera

**Rama:** `feature/datos-carrera`  
**Depende de:** [13](../13-seguir-piloto/)  
**Tareas:** T-141 a T-151  
**Cubre:** RF-1 a RF-22 · otros: RNF-1 a RNF-4, C3, C5, C7, C11, C13  
**Ver también:** [Spec](spec.md) · [Plan](plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los tests se escriben primero. Backend: `./mvnw -B clean test` en `backend/`. Frontend: `npx ng test --watch=false` en `frontend/`.

## Backend

- [x] **T-141** `DatosCarrera`: paradas.
  *Cubre:* RF-4 a RF-8. *Hecho cuando:* `DatosCarreraTest` pasa con entrada y salida, antes de la largada, salida desde boxes, parada abierta, desconexión en boxes, hueco de 3 s y vueltas desde la última.
- [x] **T-142** `DatosCarrera`: velocidad máxima e incidente.
  *Cubre:* RF-10 a RF-14. *Hecho cuando:* los tests pasan con 29 y 30 km/h, 2999 y 3000 ms, boxes, desconexión, velocidad sin dato y hueco de 1,5 s.
- [x] **T-143** `Largada` y su función de paso.
  *Cubre:* RF-3, RF-9. *Hecho cuando:* `LargadaTest` pasa con grilla vista, sala abierta a mitad de carrera, grilla incompleta y volver a largar.
- [x] **T-144** `Auto`, `Sala` y `Tick`: enganchar los datos, la referencia y los borrados.
  *Cubre:* RF-1, RF-20 a RF-22. *Hecho cuando:* `DatosCarreraEnSalaTest` pasa con la referencia de grilla y sin ella, reinicio, cambio de piloto, baja de vueltas, nueva largada y reemplazo de emisor.
- [x] **T-145** Campos nuevos en `AutoEstado` y `EstadoSala`.
  *Cubre:* RF-1, RF-2, RF-19. *Hecho cuando:* los tests muestran los campos en la foto, vacíos en práctica y sin `cambioPosicion` en un desconectado.

## Frontend

- [x] **T-146** Tipos, formatos, flecha e incidente en la tabla.
  *Cubre:* RF-1, RF-2, RF-12, RF-13, RF-19. *Hecho cuando:* los tests muestran `↑2`, `↓1`, nada con 0 y «⚠ posible incidente».
- [x] **T-147** Datos de carrera en el panel.
  *Cubre:* RF-3, RF-4, RF-6, RF-7, RF-9 a RF-11, RF-19. *Hecho cuando:* `panel-piloto.spec.ts` pasa con y sin paradas, sin largada vista y en práctica.
- [x] **T-148** `barra-pista`.
  *Cubre:* RF-15 a RF-19. *Hecho cuando:* `barra-pista.spec.ts` pasa: solo en carrera, sin boxes ni desconectados ni `spline` null, seguido destacado y tocar un auto abre su panel.

## Cierre

- [ ] **T-149** Volcar lo nuevo en la spec general (RB-24, contrato y pantalla), el plan maestro y `Docs/task.md`.
  *Cubre:* C3. *Hecho cuando:* cada archivo nuevo tiene su fila en el plan maestro y cada campo nuevo está en el contrato de la spec general.
- [ ] **T-150** `correr_app.py --largada` y prueba de punta a punta en Chrome.
  *Cubre:* RNF-1, RNF-2, RNF-4. *Hecho cuando:* con el simulador se ven la flecha, una parada y un incidente; a 360, 600, 1000 y 1280 px con 64 autos y nombres de 64 caracteres no hay scroll horizontal; `python -m unittest discover -s tests` y `python tests/check_py33.py` pasan; y `git diff --stat developer` no muestra cambios en `AppPython/apps/` ni en `package.json`.
- [ ] **T-151** (la hace el usuario) Largada y parada dentro de AC.
  *Cubre:* la duda abierta de la spec. *Hecho cuando:* en una carrera real la grilla se reconoce como vista, las flechas arrancan en 0 y una parada se cuenta una sola vez.
