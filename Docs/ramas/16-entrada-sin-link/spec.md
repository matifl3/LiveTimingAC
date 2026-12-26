# Spec 16 — Entrada sin link

Estado: aprobada (2026-12-26, después de la clarificación)

Quinta rama de la V2 (ver el [índice](../../task.md)). La [spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) sigue mandando: lo que esta spec le cambia (ver «Aclaraciones») se vuelca ahí al aprobarla.

## Contexto y objetivo

Hoy solo se entra a una sala con su link. Quien abre la página principal ve un error, y el piloto tiene que copiar a mano una dirección de 16 caracteres desde la ventana del juego.

El objetivo es que quien abre la página principal llegue a su sala sin escribir nada siempre que se la pueda reconocer, y que si no, pueda entrar con un número corto o saber cómo instalar la app.

## Usuarios

- **Piloto:** corre con la app y abre la página en la misma red.
- **Ingeniero:** está en otra red. Entra la primera vez con el link o el PIN.
- **Visitante:** llega sin sala y quiere saber qué es el sitio.

## Historias de usuario

- HU-1. Como ingeniero, quiero que la página recuerde mi sala, para no buscar el link en cada sesión.
- HU-2. Como piloto, quiero abrir la página y caer en mi sala, para pasarle el link a mi ingeniero.
- HU-3. Como piloto, quiero dictar un PIN de 6 dígitos, para que mi ingeniero entre cuando no le puedo mandar el link.
- HU-4. Como visitante, quiero saber qué es el sitio y cómo instalar la app.

## Definiciones

- **Página principal:** solo la dirección raíz del sitio. Las demás direcciones desconocidas siguen mostrando «link inválido».
- **Pantalla de inicio:** tiene su propia dirección, `/inicio`, que nunca redirige.
- **Sala con datos:** la que está activa o sin datos. Una finalizada o inactiva no lo es.
- **Sala inactiva:** la que no existe en este momento; al entrar se ve «sala no activa, esperando datos».
- **Sala recordada:** la última guardada en ese navegador. Es una sola.
- **Sala de tu red:** una sala con datos cuyo emisor envió su último paquete aceptado desde la misma red que abre la página. Es la misma red si la dirección IPv4 es igual, o si en IPv6 coincide el prefijo /64, que suele ser común a toda la casa.
- **Piloto de la sala:** el que corre con la app. Se toma el nombre actual del auto 0 (duda 1).
- **Entrada por red:** la redirección de RF-1 por coincidencia de red. La dirección lleva la marca `?red=1`.
- **Intento fallido:** un PIN de 6 dígitos que no es de ninguna sala.

## Requisitos funcionales

### Página principal

- RF-1: CUANDO alguien abre la página principal, EL SISTEMA decide así, en orden:
  1. Si hay una sala recordada con datos, entra a esa.
  2. Si hay una sola sala de su red, entra a esa.
  3. Si hay varias salas de su red, muestra la pantalla de inicio con la lista para elegir.
  4. Si hay una sala recordada, aunque esté finalizada o inactiva, entra a esa.
  5. Si no hay nada, muestra la pantalla de inicio.
- RF-2: MIENTRAS decide, EL SISTEMA muestra «buscando tu sala». SI a los 3 s no pudo consultar las salas, por un error, una demora o el límite de pedidos, ENTONCES entra a la sala recordada; si no hay, muestra la pantalla de inicio con el aviso «sin conexión» y un botón «Reintentar», que repite la decisión de RF-1.
- RF-3: CUANDO el sistema entra solo a una sala, volver atrás en el navegador lleva a la página anterior a la principal, sin volver a redirigir.

### Sala recordada

- RF-4: CUANDO alguien entra a una sala con un link válido, con el PIN o eligiéndola de la lista, EL SISTEMA la recuerda en lugar de la anterior, aunque esté inactiva o llena.
- RF-5: CUANDO se entra con la marca de entrada por red, EL SISTEMA no recuerda esa sala ni borra la que estaba recordada, tampoco al recargar, desde un marcador o en otra pestaña.
- RF-19: MIENTRAS se ve una sala con esa marca, EL SISTEMA muestra «Entraste por tu red» y, si hay otra sala recordada, un enlace «Volver a tu sala».
- RF-6: SI el navegador no permite guardar, o lo guardado no es un código válido, ENTONCES EL SISTEMA funciona como si no hubiera sala recordada.

### En la sala

- RF-7: EL SISTEMA ofrece en toda sala, también inactiva, llena o con link inválido, un enlace «Ir al inicio» que lleva a la pantalla de inicio. La sala recordada se conserva.
- RF-8: EL SISTEMA ofrece en toda sala con un código válido, también inactiva, llena o con «Sesión anterior» a la vista, un botón «Copiar link», que copia el link de esa sala y lo confirma con «link copiado». El link va sin `?piloto=N` ni la marca de entrada por red. SI no se puede copiar, ENTONCES muestra el link para copiarlo a mano.

### Pantalla de inicio

- RF-9: EL SISTEMA muestra en la pantalla de inicio qué es el sitio, el campo del PIN y la sección «Soy piloto» con los pasos de instalación, con los textos de «Textos de la pantalla de inicio».
- RF-10: MIENTRAS haya una sala recordada, EL SISTEMA ofrece ahí «Volver a tu sala». SI esa sala ya está en la lista de RF-11, ENTONCES no repite el enlace y la señala en la lista como «tu sala».
- RF-11: MIENTRAS haya salas de su red, EL SISTEMA las lista ahí con piloto, pista, tipo de sesión y cantidad de autos, aunque sea una sola. Un dato que falta, o un nombre vacío, se muestra `—`. La lista se actualiza cada 10 s con la pantalla abierta; si una actualización falla, conserva la anterior.
- RF-12: EL SISTEMA ofrece en «Soy piloto» la descarga del zip de la app desde el mismo sitio. Al abrir la pantalla comprueba si el zip existe; SI no existe o no se puede comprobar, ENTONCES muestra «descarga disponible próximamente» en lugar del botón. Si la descarga falla después, avisa el navegador.

### PIN

- RF-13: CUANDO se crea una sala, EL SISTEMA le asigna un PIN de 6 dígitos al azar, único entre las salas que existen; puede empezar con 0. Un reinicio de sala no lo cambia; si la sala se borra y se vuelve a crear, recibe otro.
- RF-14: EL SISTEMA entrega el PIN a la app en cada ack, y la app lo muestra en su ventana. MIENTRAS la app está sin conexión o el último ack no trajo un PIN de 6 dígitos, muestra `—`; al volver la conexión lo muestra con el primer ack.
- RF-15: CUANDO alguien escribe el PIN de una sala que existe, EL SISTEMA entra a esa sala. Se ignoran los espacios. Con menos o más de 6 dígitos no se envía y se avisa.
- RF-16: SI el PIN no es de ninguna sala, ENTONCES EL SISTEMA muestra «PIN incorrecto». SI no se pudo consultar, ENTONCES muestra «no se pudo comprobar el PIN». En los dos casos conserva lo escrito.
- RF-17: EL SISTEMA acepta hasta 5 intentos por minuto por red y 50 por minuto en total, correctos o no. SI se supera un límite, ENTONCES rechaza el intento, aunque el PIN sea correcto, y muestra «demasiados intentos, esperá un minuto». El minuto es una ventana fija, como en los demás límites: en el borde pueden pasar hasta 10 seguidos. Un intento rechazado por el límite de su red no gasta uno de los 50.
- RF-18: EL SISTEMA cuenta en el resumen del log los intentos fallidos y, aparte, los rechazados por límite, sin escribir el PIN probado.

### Reglas nuevas del backend

| Regla | Qué fija | RF |
| --- | --- | --- |
| RB-28 PIN | Asignación, unicidad, duración y entrega en el ack | RF-13, RF-14 |
| RB-29 Entrada con PIN | Búsqueda, límites y contadores | RF-15 a RF-18 |
| RB-30 Salas de tu red | Comparación de IP, salas que cuentan y datos de la lista | RF-1, RF-11 |

### Textos de la pantalla de inicio

- **Qué es:** «Live timing para Assetto Corsa. Posiciones, gaps y tiempos por vuelta de toda la sesión, en vivo y desde cualquier navegador. No hace falta instalar nada para mirar.»
- **PIN:** «¿Tenés un PIN? Son los 6 dígitos que el piloto ve en la ventana de la app.»
- **Soy piloto:**
  1. «Descargá la app y arrastrá el zip a Content Manager.»
  2. «Activala en los ajustes de Assetto Corsa, en las apps de Python: LiveTiming.»
  3. «En pista, abrila desde la barra de apps de la derecha y esperá a que diga Conectado.»
  4. «Pasale a tu ingeniero el link o el PIN que ves en la ventana.»
- **Aviso:** «Si transmitís tu pantalla, tapá esa ventana: con el link o el PIN cualquiera puede mirar tu sala, y entran hasta 3 a la vez.»

## Requisitos no funcionales

- RNF-1: La clave completa, el PIN y la IP no aparecen en lo que recibe el navegador ni en el log. El código de una sala se entrega solo a quien ya lo tiene, a quien acierta el PIN y a quien comparte la red.
- RNF-2: El PIN da el mismo acceso de solo lectura que el link y cuenta para el límite de 3 espectadores.
- RNF-3: Una app vieja con el backend nuevo, y una app nueva con el backend viejo, funcionan igual que hoy, sin PIN.
- RNF-4: La IP que se compara es la de quien abre la página, no la del proxy, y no se puede falsear desde el navegador.
- RNF-5: A 360, 600, 1000 y 1280 px de ancho no hay scroll horizontal, y la pantalla de inicio se puede usar solo con el teclado.
- RNF-6: Los textos nuevos están en español y salen del mismo lugar que los demás.
- RNF-7: No se suman librerías, y leer el PIN nunca puede tirar el juego (C14).

## Casos límite

- **El navegador recuerda la sala de un amigo y él también está corriendo:** el piloto entra a la del amigo. Lo resuelve con «Ir al inicio», donde está la suya. Se acepta. Si la del amigo ya finalizó, gana la de su red.
- **La única sala de la red es ajena** (LAN party, cibercafé, proveedor con IP compartida): se entra a ella con el aviso de RF-19, pero no queda recordada. Le puede pasar también a un ingeniero que llega antes que su piloto; vuelve con «Volver a tu sala». Se acepta.
- **Quien entró por red a una sala ajena conoce su código**, que no cambia entre sesiones, y puede volver. Es solo lectura, el mismo riesgo que un link reenviado. Se acepta.
- **El juego sale por IPv4 y el navegador por IPv6, o hay VPN o datos móviles:** no hay coincidencia. Quedan el link y el PIN.
- **La sala de la lista se borra antes de elegirla:** se entra igual y se ve inactiva.
- **La sala está llena:** se ve el aviso de siempre, con «Ir al inicio», también si es la recordada y hay otra sala en la red.
- **Reinicio del backend, o más de 10 minutos en el menú:** la sala se recrea con otro PIN y hay que dictar el nuevo. Las salas recordadas siguen valiendo, porque el código sale de la clave.
- **Un PIN liberado le toca a otra sala:** quien use el viejo entra a esa. La probabilidad es de una en un millón por sala nueva. Se acepta.
- **Dos salas de la lista muestran lo mismo:** se entra con el link o el PIN.
- **El auto 0 cambia de piloto:** la lista muestra el nombre actual.
- **La IP del emisor cambia:** vale la del último paquete aceptado.
- **Alguien prueba PIN al azar desde muchas IP:** con 5 salas y los 50 intentos por minuto agotados, acertar una lleva unas 67 horas en promedio. Se acepta.
- **Varios ingenieros en la misma red:** comparten los 5 intentos por minuto. Se acepta.
- **Alguien agota los 50 intentos en total:** nadie puede entrar por PIN durante ese minuto. El link y las salas recordadas siguen andando. Se acepta.

## Fuera de alcance

- Armar y publicar el zip con el host real: rama 11.
- Recordar más de una sala, cuentas y login.
- Un campo para pegar el link o el código.
- Abrir el navegador desde el juego, el QR y ES/EN.
- Cambiar el PIN a pedido.

## Criterios de finalización

- Cada RF y RNF tiene un test o una comprobación a mano anotada.
- El campo `pin` del ack está en la spec general, en el `README.md` de la app y en las pruebas (C6).
- Lo nuevo tiene su fila en el plan maestro (C3) y la spec general refleja las aclaraciones.
- Los tests del backend, del frontend y de la app pasan, y `check_py33.py` sale con 0 (C12).
- Probado en Chrome, a 360 px y en escritorio, con el simulador.
- Probado dentro de AC: el PIN se ve en la ventana y sirve para entrar.

## Dudas abiertas

1. [NECESITA ACLARACIÓN] **¿El auto 0 es siempre el del jugador, también online?** Se confirma en la prueba de AC de la T-153. El nombre en la lista (RF-11) se programa después; el resto de la rama no espera. Si no se cumple, hace falta un campo nuevo en el protocolo, que se acuerda antes (C6).

## Aclaraciones

Decidido por el usuario el 2026-12-26:

- La sala recordada se abre aunque esté inactiva, con un enlace al inicio (RF-1, RF-7).
- El zip se baja del mismo sitio (RF-12).
- La coincidencia por IP redirige directo, sin recordar la sala (RF-5).
- La lista muestra piloto, pista y tipo de sesión (RF-11).
- Si la recordada está inactiva, gana la sala de la propia IP (RF-1). Cambia el orden que tenía la spec general, donde la recordada iba siempre primero.

De la clarificación, el mismo día (32 puntos, todas las soluciones aprobadas). Las decisiones de fondo:

- La entrada por red se mantiene aunque la sala pueda ser ajena, con un aviso y el camino de vuelta (RF-19).
- Una sala recordada finalizada se trata como inactiva: gana la de la propia red (RF-1).
- Una sala recordada llena se abre igual (RF-1).
- Se acepta que quien entra por red conozca el código, y que el PIN se vea al transmitir, con un aviso en la pantalla de inicio.
- Cómo se llegó a una sala va en la dirección y no se guarda en el navegador (C4).
