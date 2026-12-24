# Tareas: Vueltas y ritmo

**Rama:** `feature/vueltas-y-ritmo`  
**Depende de:** [09](../09-frontend-sala/)  
**Tareas:** T-114 a T-131  
**Cubre:** RF-1 a RF-27 · otros: RNF-1 a RNF-6, C1, C3, C5, C8, C9  
**Ver también:** [Spec](spec.md) · [Plan](plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/` y los de frontend en `frontend/`. En todas, los tests del lado tocado terminan en verde.

## Backend

- [x] **T-114** `Vuelta` guarda `boxes` y el historial lleva su `version`.
  *Cubre:* RF-7. *Hecho cuando:* pasan `marcaBoxesEnLaVueltaQueSeRecorre`, `marcaEntradaYSalidaSiElPitCruzaLaLinea`, `boxesSinDatoNoMarca` y `laVersionSubeConCadaCambio`.
- [x] **T-115** `Ritmo`: mediana, qué vueltas cuentan y promedio.
  *Cubre:* RF-1, RF-2, RF-3. *Hecho cuando:* pasan los tests de `RitmoTest` del plan.
- [x] **T-116** La foto lleva `ritmo` y `versionVueltas` por auto y `reinicios` por sala; el ritmo se recalcula solo si cambió el historial.
  *Cubre:* RF-1, RF-3, RF-10. *Hecho cuando:* pasan `llevaRitmoYVersion` y `cuentaLosReinicios`.
- [x] **T-117** `VueltasSala`: el hilo escritor arma la copia inmutable en cada `Tick` y el publicador la guarda.
  *Cubre:* RF-19, RF-27, C5. *Hecho cuando:* un test comprueba que entran los autos con historial y nombre (o el último que tuvo) y que la copia no cambia al aplicar más paquetes.
- [x] **T-118** `GET /api/salas/{código}/vueltas` con su propio límite de 60 por minuto.
  *Cubre:* RF-19, RF-27, RNF-3, RNF-4, C8. *Hecho cuando:* pasan los tests de `ControladorEstadoTest` del plan, incluidos inactiva, 400 y 429.
- [x] **T-119** Volcar lo nuevo en la spec general (RB-22, RB-23, contrato y pantalla) y en el plan maestro.
  *Cubre:* C3, C9. *Hecho cuando:* cada clase y módulo nuevo del plan tiene su fila.

## Frontend

- [x] **T-120** Tipos del contrato y columna «Ritmo».
  *Cubre:* RF-1, RF-2, RNF-5. *Hecho cuando:* `tabla.spec.ts` muestra el ritmo formateado y `—` sin dato.
- [x] **T-121** La tabla se adapta al ancho de su contenedor, con la columna nueva.
  *Cubre:* RNF-2. *Hecho cuando:* en Chrome, a 360, 600, 1000 y 1280 px no hay scroll horizontal con nombres de 64 caracteres, y `estilos.spec.ts` pasa.
- [x] **T-122** `servicio-vueltas`: pedir, volver a pedir al cambiar la versión y reintentar.
  *Cubre:* RF-8, RF-11. *Hecho cuando:* los tests muestran un pedido por cambio de versión y que un fallo conserva lo anterior.
- [x] **T-123** Panel: abrir desde la fila, cerrar, cambiar de piloto, mediana y lista de vueltas.
  *Cubre:* RF-4, RF-6, RF-7, RF-9. *Hecho cuando:* pasan los tests de `panel-piloto.spec.ts` para esos requisitos.
- [x] **T-124** Panel al costado desde 1000 px y a pantalla completa por debajo; cierre automático.
  *Cubre:* RF-5, RF-10. *Hecho cuando:* los tests cierran el panel con sala inactiva, sala llena, reinicio y cambio de piloto, y la disposición se ve bien en Chrome a 999 y 1000 px.
- [x] **T-125** Funciones puras del gráfico: series, cortes y punto más cercano.
  *Cubre:* RF-12, RF-15, RF-17. *Hecho cuando:* pasa `grafico.spec.ts` con 0, 1 y 200 vueltas y con huecos.
- [ ] **T-126** `grafico-ritmo`: dibujo, punto señalado y «sin vueltas para graficar».
  *Cubre:* RF-12, RF-14 a RF-17. *Hecho cuando:* pasa `grafico-ritmo.spec.ts`.
- [ ] **T-127** Comparar con un segundo piloto.
  *Cubre:* RF-13, RF-14, RF-18. *Hecho cuando:* los tests agregan la segunda serie y la quitan si la fila desaparece, cambia de piloto o queda sin historial.
- [ ] **T-128** `exportar`: CSV, JSON y nombre del archivo.
  *Cubre:* RF-21 a RF-25. *Hecho cuando:* pasa `exportar.spec.ts`, con fórmulas, separadores, acentos, tiempo sin dato y sala sin vueltas.
- [ ] **T-129** Botones de descarga, aviso, error a los 10 s y reintento.
  *Cubre:* RF-19, RF-20, RF-26. *Hecho cuando:* pasa `descarga.spec.ts`.

## Comprobación

- [ ] **T-130** Prueba de punta a punta con el simulador.
  *Cubre:* RNF-1, RNF-2, RNF-3, RF-23, RF-24. *Hecho cuando:* en Chrome se ven ritmo, panel, comparación y descarga; una vuelta aparece en menos de 1 s; y el CSV se abre bien en Excel en español.
- [ ] **T-131** Prueba en una sesión real de AC (la hace el usuario).
  *Cubre:* RF-7. *Hecho cuando:* las marcas de boxes coinciden con lo que hizo el piloto, también en un paso por el pit lane sin detenerse, y las vueltas aparecen sin demora.
