# Tareas: Parser de paquetes y receptor UDP

**Rama:** `feature/parser-paquetes`  
**Depende de:** [01](../01-esqueleto-backend/)  
**Tareas:** T-09 a T-21  
**Cubre:** RF: — · otros: PU, RB-01, RNF-5, C6, C7  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [ ] **T-09** Capturar datagramas reales de una carrera de 20 autos: correr `tests/listener.py --completo` y `tests/correr_app.py`, y guardar uno de `sesion` por parte y uno de `timing` por parte en `backend/src/test/resources/datagramas/`.
  *Cubre:* C6, PU. *Hecho cuando:* los archivos existen, cada uno es un JSON válido y pesa 1200 bytes o menos (`wc -c`).
- [ ] **T-10** Capturar datagramas de práctica (`--tipo 0`), de qualy (`--tipo 1`) y de un cambio de sesión (`--cambio 6`).
  *Cubre:* C6, PU. *Hecho cuando:* hay archivos con `tipo` 0, 1 y 2 y uno con un layout nuevo y un piloto que entra.
- [ ] **T-11** Crear los `record` de entrada: `PaqueteSesion`, `PaqueteTiming`, `AutoSesion`, `AutoTiming`, con los campos exactos del protocolo.
  *Cubre:* PU, C6. *Hecho cuando:* compila y cada campo de la tabla «Paquetes» de la spec tiene su equivalente (revisión contra la spec).
- [ ] **T-12** `ParserPaquetes`: parsear un `sesion` real.
  *Cubre:* PU, RB-01. *Hecho cuando:* `parseaDatagramasRealesDeSesion` pasa con todos los fixtures de `sesion`.
- [ ] **T-13** `ParserPaquetes`: parsear un `timing` real, con `null` donde corresponda.
  *Cubre:* PU, RB-01, C7. *Hecho cuando:* `parseaDatagramasRealesDeTiming` pasa y un campo `null` queda como «sin dato» (no como 0).
- [ ] **T-14** Validar los campos obligatorios: `t`, `sala` (32 hexadecimales), `emisor` y `seq`.
  *Cubre:* RB-01, C7. *Hecho cuando:* `exigeTSalaEmisorYSeq` pasa para cada campo ausente o con formato inválido.
- [ ] **T-15** Validar rangos de cada auto: `i` de 0 a 63, `spline` de 0 a 1, `vel`, `vueltas` y tiempos mayores o iguales a 0, textos de hasta 64 caracteres.
  *Cubre:* PU, RNF-9, C7. *Hecho cuando:* `descartaAutoFueraDeRangoSinTirarElPaquete` pasa, y el resto de los autos del paquete se conserva.
- [ ] **T-16** Rechazar lo que no empieza con `{` o no es JSON válido.
  *Cubre:* RB-01. *Hecho cuando:* `descartaLoQueNoEmpiezaConLlave` pasa.
- [ ] **T-17** Crear `ContadoresDiagnostico` con contadores atómicos por nombre y un método que arma el resumen.
  *Cubre:* RNF-8, C7. *Hecho cuando:* un test incrementa dos contadores y el resumen muestra ambos valores.
- [ ] **T-18** Crear `LimitadorVentana` con ventana fija de 1 s por clave.
  *Cubre:* RB-01, RNF-9. *Hecho cuando:* con tope 100, el paquete 101 del mismo segundo se rechaza y, adelantando `RelojFalso` 1 s, vuelve a aceptarse (`limitaACienPaquetesPorSegundoPorIp`).
- [ ] **T-19** `LimitadorVentana`: soportar ventana de 1 minuto y limpiar las claves vencidas.
  *Cubre:* RB-17, RNF-9. *Hecho cuando:* con tope 60 por minuto, el pedido 61 se rechaza, y tras 1 minuto la clave se elimina del mapa.
- [ ] **T-20** `ReceptorUdp`: hilo con `DatagramSocket` en el puerto 9600, buffer de 2048 bytes, prefiltro `{`, límite por IP y entrega del texto al parser.
  *Cubre:* RB-01, RNF-5. *Hecho cuando:* con `correr_app.py` apuntando a `127.0.0.1:9600`, el log del backend muestra el contador de recibidos subiendo.
- [ ] **T-21** Límite por emisor de 30 paquetes por segundo, aplicado después de parsear.
  *Cubre:* RB-01, RNF-9. *Hecho cuando:* `limitaATreintaPorSegundoPorEmisor` pasa y el contador de limitados por emisor sube.
