# Tareas: Salas, plantel y reglas de consistencia

**Rama:** `feature/salas-plantel`  
**Depende de:** [02](../02-parser-paquetes/)  
**Tareas:** T-22 a T-46  
**Cubre:** RF: RF-1 · otros: RB-03 a RB-11, RB-19, C5, C7, C8  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [ ] **T-22** Crear `Evento` (`sealed`) con `PaqueteRecibido` y `Tick`.
  *Cubre:* RB-03, C3. *Hecho cuando:* un test con `switch` sobre `Evento` compila sin rama `default`.
- [ ] **T-23** `ProcesadorPaquetes`: cola acotada de 10 000 y hilo escritor, con el procesamiento de un evento separado en un método que los tests llaman directo.
  *Cubre:* RB-03, C5. *Hecho cuando:* un test procesa tres eventos en orden sin arrancar el hilo.
- [ ] **T-24** Descartar `timing` con la cola al 80 % y nunca descartar `sesion` ni comandos.
  *Cubre:* RB-03. *Hecho cuando:* `descartaTimingConLaColaAl80PorCiento` y `nuncaDescartaSesionNiComandos` pasan.
- [ ] **T-25** `Sala` y `RegistroSalas`: crear la sala con un `sesion` válido de una clave nueva. El código son los primeros 16 caracteres.
  *Cubre:* RF-1, RB-03, RB-04. *Hecho cuando:* `creaSalaSoloConSesionDeClaveNueva` y `ignoraTimingDeClaveDesconocida` pasan.
- [ ] **T-26** Indexar por clave y por código, y que el log use solo el código.
  *Cubre:* RB-04, C8. *Hecho cuando:* `indexaPorClaveYPorCodigo` y `claveCompletaNoApareceEnElLog` pasan.
- [ ] **T-27** Máximo de 200 salas.
  *Cubre:* RB-03, RNF-3. *Hecho cuando:* `rechazaSalaNumeroDoscientosUno` pasa.
- [ ] **T-28** Máximo de 5 salas activas por IP del emisor.
  *Cubre:* RB-03. *Hecho cuando:* `rechazaSalaSextaDeLaMismaIp` pasa.
- [ ] **T-29** Rechazar una clave nueva cuyo código ya existe.
  *Cubre:* RB-05. *Hecho cuando:* `rechazaClaveNuevaConCodigoExistente` pasa y el contador `codigo_duplicado` sube.
- [ ] **T-30** Tope de 12 horas por sala: se cierra y se recrea con el siguiente `sesion`.
  *Cubre:* RB-03, RNF-3. *Hecho cuando:* `cierraLaSalaALas12Horas` pasa adelantando `RelojFalso`.
- [ ] **T-31** Cabecera y plantel: cada parte de `sesion` hace un upsert por `i`.
  *Cubre:* RB-09. *Hecho cuando:* `upsertPorIndice` pasa.
- [ ] **T-32** Descartar `sesion` con `seq` menor o igual al último aplicado del mismo emisor.
  *Cubre:* RB-07. *Hecho cuando:* `descartaSesionConSeqMenorOIgual` pasa y el contador de obsoletos sube.
- [ ] **T-33** Descartar `timing` más viejo por auto y tolerar desorden chico dentro del mismo `ts`.
  *Cubre:* RB-07, C7. *Hecho cuando:* `descartaTimingMasViejoPorAuto` y `toleraDesordenChicoConMismoTs` pasan.
- [ ] **T-34** Aplicar cada parte al llegar, sin esperar a las demás.
  *Cubre:* RB-08. *Hecho cuando:* `aplicaCadaParteAlLlegar` pasa con la parte 1 llegando antes que la 0.
- [ ] **T-35** Ronda completa: borrar un piloto solo tras una ronda con todas las partes; contar las incompletas.
  *Cubre:* RB-09, RNF-8. *Hecho cuando:* `borraPilotoSoloTrasRondaCompleta` y `rondaIncompletaNoBorra` pasan.
- [ ] **T-36** Ignorar `timing` de un auto que no está en el plantel.
  *Cubre:* RB-09. *Hecho cuando:* `ignoraTimingDeAutoFueraDelPlantel` pasa.
- [ ] **T-37** Si cambia el `piloto` de un `i`, reiniciar el historial de ese auto.
  *Cubre:* RB-09. *Hecho cuando:* `cambioDePilotoReiniciaHistorialDelAuto` pasa.
- [ ] **T-38** Emisor activo: descartar al emisor nuevo si el activo envió hace menos de 5 s.
  *Cubre:* RB-06. *Hecho cuando:* `descartaEmisorNuevoSiElActivoEnvioHace5Segundos` pasa y el contador `emisor_duplicado` sube.
- [ ] **T-39** Reemplazar al emisor callado: borrar los `ts` y los cruces, y conservar las vueltas.
  *Cubre:* RB-06. *Hecho cuando:* `reemplazaEmisorCallado` y `reemplazoBorraTsYCrucesPeroConservaVueltas` pasan.
- [ ] **T-40** Reinicio de sala por cambio de pista, layout o servidor.
  *Cubre:* RB-10. *Hecho cuando:* `reiniciaPorCambioDePista`, `reiniciaPorCambioDeLayout` y `reiniciaPorCambioDeServidor` pasan.
- [ ] **T-41** Reinicio por cambio de `tipo` entre valores válidos, y los casos que no reinician.
  *Cubre:* RB-10. *Hecho cuando:* `reiniciaPorCambioDeTipoEntreValidos`, `noReiniciaDeMenosUnoATipoReal` y `noReiniciaDeServidorVacioAServidor` pasan.
- [ ] **T-42** Evaluar el reinicio con la parte 0 de la ronda, y conservar código y clave al reiniciar.
  *Cubre:* RB-08, RB-10. *Hecho cuando:* `reinicioSeEvaluaConLaParteCero` y `reinicioConservaCodigoYEspectadores` (la parte del código y la clave) pasan.
- [ ] **T-43** Rechazar `tipo` de 3 a 6 y fuera de -1 a 6.
  *Cubre:* RB-11. *Hecho cuando:* `rechazaTipoTresASeis` y `rechazaTipoFueraDeRango` pasan y el contador `tipo_no_soportado` sube.
- [ ] **T-44** Guardar la IP del último paquete aceptado y no exponerla.
  *Cubre:* RB-19. *Hecho cuando:* `guardaLaIpDelUltimoPaqueteAceptado` pasa.
- [ ] **T-45** Que `ProcesadorPaquetes` devuelva si aceptó o rechazó cada paquete.
  *Cubre:* RB-02. *Hecho cuando:* un test comprueba aceptado en un `sesion` válido y rechazado en uno con código duplicado.
- [ ] **T-46** Conectar `ReceptorUdp` con la cola y arrancar el hilo escritor.
  *Cubre:* RF-1, RB-03. *Hecho cuando:* con `correr_app.py` corriendo, el log muestra «sala creada» con el código (nunca la clave) y los contadores de aceptados.
