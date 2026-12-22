# Tareas: Salas, plantel y reglas de consistencia

**Rama:** `feature/salas-plantel`  
**Depende de:** [02](../02-parser-paquetes/)  
**Tareas:** T-22 a T-46  
**Cubre:** RF: RF-1 · otros: RB-02, RB-03 a RB-11, RB-19, RNF-8, C5, C7, C8  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [x] **T-22** Crear `Evento` (`sealed`) con `PaqueteRecibido` (paquete y dirección de origen) y `Tick`.
  *Cubre:* RB-03, C3. *Hecho cuando:* un test con `switch` sobre `Evento` compila sin rama `default`.
- [x] **T-23** `ProcesadorPaquetes`: cola acotada de 10 000 y hilo escritor, con el procesamiento de un evento separado en un método que los tests llaman directo.
  *Cubre:* RB-03, C5. *Hecho cuando:* un test procesa tres eventos en orden sin arrancar el hilo.
- [x] **T-24** Descartar `timing` con la cola al 80 % y nunca descartar `sesion` ni comandos.
  *Cubre:* RB-03, RNF-8. *Hecho cuando:* `descartaTimingConLaColaAl80PorCiento` y `nuncaDescartaSesionNiComandos` pasan y el contador `timing_cola` sube.
- [x] **T-25** `Sala` y `RegistroSalas`: crear la sala con un `sesion` válido de una clave nueva. El código son los primeros 16 caracteres.
  *Cubre:* RF-1, RB-03, RB-04, C7. *Hecho cuando:* `creaSalaSoloConSesionDeClaveNueva` y `ignoraTimingDeClaveDesconocida` pasan y el contador `sala_desconocida` sube.
- [x] **T-26** Indexar por clave y por código, y que el log use solo el código.
  *Cubre:* RB-04, C8. *Hecho cuando:* `indexaPorClaveYPorCodigo` y `claveCompletaNoApareceEnElLog` pasan.
- [x] **T-27** Máximo de 200 salas.
  *Cubre:* RB-03, RNF-3. *Hecho cuando:* `rechazaSalaNumeroDoscientosUno` pasa y el contador `salas_rechazadas` sube.
- [x] **T-28** Máximo de 5 salas por IP del emisor, contando todas las que existen.
  *Cubre:* RB-03, C7. *Hecho cuando:* `rechazaSalaSextaDeLaMismaIp` pasa, también con las 5 salas sin paquetes recientes, y el contador `salas_rechazadas` sube.
- [x] **T-29** Rechazar una clave nueva cuyo código ya existe.
  *Cubre:* RB-05. *Hecho cuando:* `rechazaClaveNuevaConCodigoExistente` pasa y el contador `codigo_duplicado` sube.
- [x] **T-30** Tope de 12 horas desde la creación: al llegar un paquete, la sala vencida se borra y el paquete se trata como de una clave desconocida.
  *Cubre:* RB-03, RNF-3. *Hecho cuando:* `cierraLaSalaALas12Horas` pasa adelantando `RelojFalso`.
- [x] **T-31** Cabecera y plantel: cada parte de `sesion` hace un upsert por `i`.
  *Cubre:* RB-09. *Hecho cuando:* `upsertPorIndice` pasa.
- [x] **T-32** Descartar el `sesion` de una ronda anterior y la parte repetida, aceptando las partes de una ronda en cualquier orden.
  *Cubre:* RB-07. *Hecho cuando:* `descartaSesionConSeqMenorOIgual` y `aceptaLaParteCeroDespuesDeLaUno` pasan y el contador `sesion_obsoletos` sube.
- [x] **T-33** Descartar por auto el `timing` con `ts` menor y aplicar el de `ts` igual.
  *Cubre:* RB-07, C7. *Hecho cuando:* `descartaTimingMasViejoPorAuto` y `toleraDesordenChicoConMismoTs` pasan y el contador `timing_viejo` sube.
- [x] **T-34** Aplicar cada parte al llegar, sin esperar a las demás.
  *Cubre:* RB-08. *Hecho cuando:* `aplicaCadaParteAlLlegar` pasa con la parte 1 llegando antes que la 0.
- [ ] **T-35** Ronda completa: borrar un piloto solo tras una ronda con todas las partes; contar las incompletas.
  *Cubre:* RB-09, RNF-8. *Hecho cuando:* `borraPilotoSoloTrasRondaCompleta` y `rondaIncompletaNoBorra` pasan y el contador `rondas_incompletas` sube.
- [ ] **T-36** Ignorar `timing` de un auto que no está en el plantel.
  *Cubre:* RB-09, C7. *Hecho cuando:* `ignoraTimingDeAutoFueraDelPlantel` pasa y el contador `auto_sin_plantel` sube.
- [ ] **T-37** Si en un `i` aparece otro `piloto`, reiniciar el historial de ese auto; un nombre vacío o `null` no cuenta.
  *Cubre:* RB-09, C7. *Hecho cuando:* `cambioDePilotoReiniciaHistorialDelAuto`, `nombreVacioConservaElHistorial` y `unNullPisaElDatoAnterior` pasan.
- [ ] **T-38** Emisor activo: descartar al emisor nuevo si el activo tuvo un paquete aceptado hace 5 s o menos.
  *Cubre:* RB-06. *Hecho cuando:* `descartaEmisorNuevoSiElActivoEnvioHace5Segundos` y `unPaqueteRechazadoNoRenuevaAlEmisor` pasan y el contador `emisor_duplicado` sube.
- [ ] **T-39** Reemplazar al emisor callado: borrar los `ts` y los cruces, y conservar las vueltas.
  *Cubre:* RB-06. *Hecho cuando:* `reemplazaEmisorCallado`, `unTimingTambienReemplazaAlEmisorCallado` y `reemplazoBorraTsYCrucesPeroConservaVueltas` (con vueltas y cruces cargados por el test) pasan.
- [ ] **T-40** Reinicio de sala por cambio de pista, layout o servidor.
  *Cubre:* RB-10. *Hecho cuando:* `reiniciaPorCambioDePista`, `reiniciaPorCambioDeLayout` y `reiniciaPorCambioDeServidor` pasan.
- [ ] **T-41** Reinicio por cambio de `tipo`, comparando contra el último valor con dato, y los casos que no reinician.
  *Cubre:* RB-10. *Hecho cuando:* `reiniciaPorCambioDeTipoEntreValidos`, `reiniciaAunquePasePorMenosUnoOServidorVacio`, `noReiniciaDeMenosUnoATipoReal` y `noReiniciaDeServidorVacioAServidor` pasan.
- [ ] **T-42** Evaluar el reinicio con la primera parte que llega de cada ronda, y conservar código y clave al reiniciar.
  *Cubre:* RB-08, RB-10. *Hecho cuando:* `reinicioSeEvaluaConLaPrimeraParteDeLaRonda` y `reinicioConservaCodigoYClave` pasan.
- [ ] **T-43** Rechazar `tipo` de 3 a 6 y fuera de -1 a 6, y dejar de aplicar los `timing` de esa sala.
  *Cubre:* RB-11. *Hecho cuando:* `rechazaTipoTresASeis`, `rechazaTipoFueraDeRango` y `tipoNoSoportadoPausaLosTiming` pasan y el contador `tipo_no_soportado` sube.
- [ ] **T-44** Guardar la IP del último paquete aceptado y no exponerla.
  *Cubre:* RB-19. *Hecho cuando:* `guardaLaIpDelUltimoPaqueteAceptado` pasa.
- [ ] **T-45** Que `ProcesadorPaquetes` devuelva si aceptó o rechazó cada paquete.
  *Cubre:* RB-02, RNF-8. *Hecho cuando:* `informaAceptadoORechazado` pasa (aceptado: un `sesion` válido y un `timing` que actualiza un auto; rechazado: código duplicado y un `timing` sin autos aplicables) y el contador `aceptados` sube solo en los aceptados.
- [ ] **T-46** Conectar `ReceptorUdp` con la cola (con la dirección de origen) y arrancar el hilo escritor.
  *Cubre:* RF-1, RB-03, RB-19. *Hecho cuando:* con `correr_app.py` corriendo, el log muestra «sala creada» con el código (nunca la clave) y, al cerrar, el resumen tiene `aceptados` mayor que 0.
