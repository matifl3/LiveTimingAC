# Tareas: Parser de paquetes y receptor UDP

**Rama:** `feature/parser-paquetes`  
**Depende de:** [01](../01-esqueleto-backend/)  
**Tareas:** T-09 a T-21  
**Cubre:** RF: — · otros: PU, RB-01, RNF-5, RNF-8 (contadores de esta rama), RNF-9, C6, C7, C9, C11  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [x] **T-09** Capturar datagramas reales de una carrera de 20 autos: correr `tests/listener.py --completo` y `tests/correr_app.py`, y guardar en `backend/src/test/resources/datagramas/` un `sesion` y un `timing` por cada parte.
  *Cubre:* C6, PU. *Hecho cuando:* los archivos existen, cada uno es un JSON válido y pesa 1200 bytes o menos (`wc -c`).
- [x] **T-10** Capturar datagramas de práctica (`--tipo 0`), de qualy (`--tipo 1`) y de un cambio de sesión (`--cambio 6`). Los datagramas con `tipo` -1 del arranque se descartan, porque la app los manda hasta que avanza `packetId`; se captura hasta que aparezca el tipo pedido.
  *Cubre:* C6, PU. *Hecho cuando:* hay archivos con `tipo` 0, 1 y 2, y otro con un layout nuevo y un piloto que entra.
- [ ] **T-11** Crear los `record` de entrada `PaqueteSesion`, `PaqueteTiming`, `AutoSesion` y `AutoTiming`, con los campos exactos del protocolo y `null` para «sin dato».
  *Cubre:* PU, C6. *Hecho cuando:* compila, y cada campo de la tabla «Paquetes» de la spec tiene su equivalente (revisión contra la spec).
- [ ] **T-12** `ParserPaquetes`: parsear un `sesion` real.
  *Cubre:* PU, RB-01. *Hecho cuando:* `parseaDatagramasRealesDeSesion` pasa con todos los fixtures de `sesion`.
- [ ] **T-13** `ParserPaquetes`: parsear un `timing` real, con `null` donde corresponda.
  *Cubre:* PU, RB-01, C7. *Hecho cuando:* `parseaDatagramasRealesDeTiming` pasa, y un campo `null` o ausente queda como «sin dato» (no como 0).
- [ ] **T-14** Validar la cabecera: `t` (solo `sesion` o `timing`), `sala` (32 caracteres `0-9a-f`), `emisor` (8 caracteres `0-9a-f`), `seq` (de 1 a 2^63 − 1), `parte` y `partes`, y los campos obligatorios de `sesion` y `timing`, incluidos los textos de hasta 64 caracteres.
  *Cubre:* PU, RB-01, C7. *Hecho cuando:* pasan `exigeTSalaEmisorYSeq`, `rechazaTAckODesconocido`, `validaParteYPartes`, `exigeCamposDeCabeceraDeSesionYTiming` y `descartaTextoDeCabeceraDeMasDe64`, uno por cada campo ausente, con otro tipo de dato o fuera de formato, y el contador `invalidos` sube en cada caso.
- [ ] **T-15** Validar cada auto: `i` obligatorio de 0 a 63, rangos y tipos de los demás campos, enteros sin decimales, `i` repetido, paquete con todos los autos descartados, `autos: []` y largo de los textos después de decodificar.
  *Cubre:* PU, RNF-9, C7. *Hecho cuando:* pasan `descartaAutoFueraDeRangoSinTirarElPaquete` (y el resto de los autos se conserva), `exigeEnterosSinDecimales`, `descartaIRepetidoConservandoElPrimero`, `descartaPaqueteSiSeDescartanTodosLosAutos`, `aceptaAutosVacio`, `cuentaLosCaracteresDespuesDeDecodificar` y `cuentaAutosDescartados`.
- [ ] **T-16** Rechazar lo que no empieza con `{` o no es JSON válido (incluido el texto después del objeto y las claves repetidas), e ignorar los campos desconocidos.
  *Cubre:* RB-01, C7. *Hecho cuando:* pasan `descartaLoQueNoEmpiezaConLlave`, `descartaJsonConBasuraOClavesRepetidas` e `ignoraCamposDesconocidos`.
- [ ] **T-17** Crear `ContadoresDiagnostico`, con contadores atómicos por nombre y un método que arma el resumen.
  *Cubre:* RNF-8, C7. *Hecho cuando:* un test incrementa dos contadores y el resumen muestra los dos valores.
- [ ] **T-18** Crear `LimitadorVentana` con una ventana fija de 1 s por clave.
  *Cubre:* RB-01, RNF-9. *Hecho cuando:* pasa `limitaADoscientosPaquetesPorSegundoPorIp`: con tope 200, el paquete 201 del mismo segundo se rechaza y, adelantando `RelojFalso` 1 s, vuelve a aceptarse.
- [ ] **T-19** `LimitadorVentana`: borrar las claves vencidas cuando pasó 1 minuto desde la última limpieza.
  *Cubre:* RB-01, RNF-9. *Hecho cuando:* pasa `limpiaLasClavesVencidas`: adelantando `RelojFalso` 1 minuto y registrando un paquete nuevo, la clave vieja ya no está en el mapa.
- [ ] **T-20** `ReceptorUdp`: hilo con `DatagramSocket` en el puerto configurable (9600 por defecto, 0 en los tests), buffer de 2048 bytes, límite por IP, prefiltro `{`, descarte de los datagramas de 2048 bytes y entrega del texto al parser. Si no puede abrir el puerto, el backend no arranca. Un error con un datagrama se cuenta y el hilo sigue. Al cerrarse, cierra el socket y escribe el resumen en el log.
  *Cubre:* RB-01, RNF-5, C11. *Hecho cuando:* pasan `escuchaEnElPuerto9600ConBufferDe2048`, `recibeUnDatagramaPorLoopback`, `descartaDatagramaDe2048Bytes` y `escribeElResumenAlCerrar`; ningún test abre el 9600; y, a mano, con `correr_app.py` contra el backend en el 9600, el resumen al cerrar muestra `recibidos` mayor que 0 e `invalidos` en 0.
- [ ] **T-21** Límite de 60 paquetes por segundo por emisor, con el par (`sala`, `emisor`) como clave, aplicado después de parsear.
  *Cubre:* RB-01, RNF-9. *Hecho cuando:* pasa `limitaASesentaPorSegundoPorEmisor` y el contador `limitados_emisor` sube.
