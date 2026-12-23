# Tareas: Límites, espectadores y diagnóstico

**Rama:** `feature/limites-y-diagnostico`  
**Depende de:** [02](../02-parser-paquetes/), [07](../07-publicacion-rest-stomp/)  
**Tareas:** T-75 a T-80  
**Cubre:** RF: — · otros: RB-17 (límite REST), RB-18, RB-20, RNF-8, RNF-9  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

Cada tarea es de menos de 30 minutos. Se tilda cuando se cumple su línea «Hecho cuando». Los comandos de backend se corren en `backend/`, los de frontend en `frontend/` y los de Python en `AppPython/`.

- [x] **T-75** Agregar a `LimitadorVentana` la ventana de 1 minuto y aplicar el límite de 60 pedidos por minuto por IP en `GET /api/salas/{código}/estado`, con 429 y el contador `limitados_rest`.
  *Cubre:* RB-17, RNF-9. *Hecho cuando:* `limitaConVentanaDeUnMinuto` pasa (con tope 60, el pedido 61 se rechaza y, adelantando `RelojFalso` 1 minuto, vuelve a aceptarse), y `limitaA60PedidosPorMinutoPorIp` y `cuentaTambienLosPedidosInvalidos` pasan.
- [x] **T-76** Tomar la IP del navegador de `X-Forwarded-For` solo si la conexión viene del proxy local.
  *Cubre:* RB-20. *Hecho cuando:* `tomaXForwardedForSoloDesdeElProxyLocal`, `usaElUltimoValorDeXForwardedFor` y `sinXForwardedForValidoUsaLaConexion` pasan.
- [x] **T-76b** Procesar con un solo hilo los mensajes que entran por el WebSocket.
  *Cubre:* RB-15, RB-18. *Hecho cuando:* `procesaLaEntradaDelWebSocketConUnSoloHilo` pasa.
- [x] **T-77** `ControlEspectadores`: aceptar 3 conexiones STOMP suscritas por código y rechazar la cuarta con `sala_llena`.
  *Cubre:* RB-18. *Hecho cuando:* `aceptaTresEspectadores`, `rechazaElCuarto`, `reinicioConservaEspectadores`, `cuentaPorCodigoSinSala`, `rechazaUnaSegundaSuscripcionDeLaMismaConexion` y `nuncaPasaDeTresConSuscripcionesSimultaneas` pasan.
- [x] **T-78** Que REST no cuente y que se libere el lugar al desconectarse.
  *Cubre:* RB-18. *Hecho cuando:* `restNoCuenta`, `liberaElLugarAlDesconectar` y `liberaElLugarAlCancelar` pasan.
- [x] **T-78b** Configurar heartbeats de 10 s en el broker STOMP.
  *Cubre:* RB-18. *Hecho cuando:* `mandaHeartbeatsCada10Segundos` pasa.
- [ ] **T-79** Imprimir el resumen de contadores en el log cada 60 s desde el `Tick`.
  *Cubre:* RNF-8. *Hecho cuando:* un test con `RelojFalso` comprueba que no hay línea antes de los 60 s, que hay una por cada 60 s aunque no haya actividad y una sola si el reloj salta varios minutos.
- [ ] **T-80** Comprobar que cada contador de RNF-8 se incrementa en su regla.
  *Cubre:* RNF-8, C7. *Hecho cuando:* hay un test por contador: recibidos, aceptados, inválidos, autos descartados, sala desconocida, `sesion` obsoletos, `timing` viejos, descartados por cola, autos fuera del plantel, limitados por IP y por emisor, salas rechazadas, `codigo_duplicado`, `emisor_duplicado`, `tipo_no_soportado`, rondas incompletas, `errores_ack`, `errores_publicacion`, `errores_escritor`, `limitados_rest`, `espectadores_rechazados` y `suscripciones_rechazadas`.
