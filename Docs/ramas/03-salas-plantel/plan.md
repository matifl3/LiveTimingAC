# Plan: Salas, plantel y reglas de consistencia

**Rama:** `feature/salas-plantel`  
**Depende de:** [02](../02-parser-paquetes/)  
**Tareas:** T-22 a T-46  
**Cubre:** RF: RF-1 · otros: RB-02, RB-03 a RB-11, RB-19, RNF-8, C5, C7, C8  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

| Paquete | Clases | Responsabilidad | Cubre |
| --- | --- | --- | --- |
| `salas` | `ProcesadorPaquetes` | **Único hilo escritor.** Consume la cola de eventos de 10 000 lugares y aplica cada evento. | RB-03, RB-02 |
| `salas` | `Evento` (`sealed`) con `PaqueteRecibido` y `Tick` | La cola recibe paquetes (con su dirección de origen) y el comando interno `Tick`, que en esta rama no hace nada: lo programa la rama 7. Con la cola al 80 % se descartan los `timing`; el resto nunca. | RB-03 |
| `salas` | `RegistroSalas` | Índice interno por clave y por código. Aplica el máximo de 200 salas, 5 por IP del emisor, el código duplicado y el tope de 12 horas. | RB-03, RB-04, RB-05 |
| `salas` | `Sala` | Estado de una sala: cabecera, emisor activo, plantel, orden de `sesion` y `timing`, partes, reinicio y tipos no soportados. | RB-06 a RB-11, RB-19 |

## Modelo de datos

### Estado mutable (solo el hilo escritor, C5)

**`Sala`**

| Campo | Tipo | Notas |
| --- | --- | --- |
| `clave` | texto de 32 hex | Nunca sale de `Sala` y `RegistroSalas` |
| `codigo` | texto de 16 hex | Primeros 16 caracteres de la clave |
| `creadaEn`, `ultimoPaqueteEn` | `Instant` | Del `Clock`. De `ultimoPaqueteEn` salen `activa`, `sin_datos`, `finalizada` y el borrado |
| `emisorActivo`, `ultimoPaqueteEmisorEn`, `ipEmisor` | texto, `Instant`, texto | El emisor activo y su IP. Se borra con la sala |
| `pista`, `layout`, `servidor`, `tipo` | texto, texto, texto, entero | De `sesion`. `tipo` -1 hasta confirmarse |
| `ultimaRonda` | entero | `seq − parte` de la última ronda aplicada del emisor activo |
| `referencia` | pista, layout, servidor y tipo | Último valor con dato, para decidir el reinicio |
| `pausada` | booleano | Por tipo no soportado: no se aplican los `timing` |
| `plantel` | mapa `i` → `Auto` | Hasta 64 autos |
| `rondaSesion` | conjunto de partes | Qué partes llegaron de `ultimaRonda` |
| `version` | entero | Sube con cada cambio; el `Tick` la compara para publicar |

**`Auto`**

| Campo | Tipo | Notas |
| --- | --- | --- |
| `i`, `piloto`, `auto`, `equipo` | entero y textos | De `sesion`, tal como llegaron |
| `ultimoNombre` | texto | Último `piloto` no vacío, para detectar el cambio |
| `ultimoTs` | entero | `ts` del último `timing` aplicado a este auto |
| `ultimoTiming` | valores crudos | `pos`, `posVivo`, `vueltas`, `spline`, `vel`, `actual`, `ultima`, `mejor`, `boxes`, `conectado`. `x` y `z` se leen pero no se usan en el MVP |
| `actualizadoEn` | `Instant` del `Clock` | Para marcar `viejo` si pasan más de 1,5 s |
| `vueltas` | lista de `Vuelta`, máximo 200 | `numero`, `tiempo` y `ts` |
| `cruces` | dos arreglos de 100 instantes | El último cruce de cada mini-sector y el de la vuelta anterior |
| `lineaBase` | `vueltas` y `ultima` del primer `timing` | Para no registrar una vuelta vieja |

### Flujo de un paquete

1. `ReceptorUdp` lee el datagrama, aplica el límite por IP y llama a `ParserPaquetes`.
2. Si el parser lo acepta, el receptor aplica el límite por emisor y lo encola como `PaqueteRecibido`, con la dirección de origen.
3. `ProcesadorPaquetes` lo aplica: crea o actualiza la sala, valida el orden, el emisor y el tipo.
4. Si lo aceptó, le pide el ack a `EmisorAcks`. Si lo rechazó, solo cuenta.
5. Cada 250 ms el `Tick` arma las fotos de las salas que cambiaron y las envía por STOMP.

## Decisiones justificadas

| # | Decisión | Por qué | Alternativa descartada | Cubre |
| --- | --- | --- | --- | --- |
| D1 | **Un hilo escritor con una cola acotada** para todo, incluido el `Tick`. | El estado de las salas no necesita locks y es fácil de razonar y probar. Un junior no tiene que pensar en carreras de datos. C5. | Un lock por sala, o un actor por sala. Más piezas y más riesgo para 800 paquetes por segundo. | RB-03, C5 |
| D13 | **El `Evento` es una `sealed interface`** con `PaqueteRecibido` y `Tick`. | Cumple C3: dos implementaciones reales. El compilador exige cubrir ambos casos. | Una sola clase con un campo «tipo». Pierde el chequeo del compilador. | RB-03 |

## Estrategia de tests

- Lógica de salas como clases comunes, sin Spring, con `RelojFalso`.
- La cola se prueba llamando al método de procesamiento directo, sin arrancar el hilo.

### Reglas y sus tests (C9)

| Regla | Tests (nombres propuestos) |
| --- | --- |
| RB-02 | `informaAceptadoORechazado` |
| RB-03 | `creaSalaSoloConSesionDeClaveNueva`, `ignoraTimingDeClaveDesconocida`, `rechazaSalaNumeroDoscientosUno`, `rechazaSalaSextaDeLaMismaIp`, `descartaTimingConLaColaAl80PorCiento`, `nuncaDescartaSesionNiComandos`, `cierraLaSalaALas12Horas` |
| RB-04 | `indexaPorClaveYPorCodigo`, `claveCompletaNoApareceEnElLog` |
| RB-05 | `rechazaClaveNuevaConCodigoExistente` |
| RB-06 | `descartaEmisorNuevoSiElActivoEnvioHace5Segundos`, `reemplazaEmisorCallado`, `unTimingTambienReemplazaAlEmisorCallado`, `unPaqueteRechazadoNoRenuevaAlEmisor`, `reemplazoBorraTsYCrucesPeroConservaVueltas` |
| RB-07 | `descartaTimingMasViejoPorAuto`, `toleraDesordenChicoConMismoTs`, `descartaSesionConSeqMenorOIgual`, `aceptaLaParteCeroDespuesDeLaUno` |
| RB-08 | `aplicaCadaParteAlLlegar`, `reinicioSeEvaluaConLaPrimeraParteDeLaRonda` |
| RB-09 | `upsertPorIndice`, `borraPilotoSoloTrasRondaCompleta`, `rondaIncompletaNoBorra`, `cambioDePilotoReiniciaHistorialDelAuto`, `nombreVacioConservaElHistorial`, `unNullPisaElDatoAnterior`, `ignoraTimingDeAutoFueraDelPlantel` |
| RB-10 | `reiniciaPorCambioDePista`, `reiniciaPorCambioDeLayout`, `reiniciaPorCambioDeServidor`, `reiniciaPorCambioDeTipoEntreValidos`, `reiniciaAunquePasePorMenosUnoOServidorVacio`, `noReiniciaDeMenosUnoATipoReal`, `noReiniciaDeServidorVacioAServidor`, `reinicioConservaCodigoYClave` |
| RB-11 | `rechazaTipoTresASeis`, `rechazaTipoFueraDeRango`, `tipoNoSoportadoPausaLosTiming` |
| RB-19 | `guardaLaIpDelUltimoPaqueteAceptado` |

### Verificación manual

- T-46: con `correr_app.py` en marcha, el log muestra la sala creada con su código (nunca la clave).

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.
