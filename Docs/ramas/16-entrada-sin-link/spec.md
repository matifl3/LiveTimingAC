# Spec 16 — Entrada sin link

Estado: borrador (2026-12-26)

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

- **Sala inactiva:** la que no existe en este momento; al entrar se ve «sala no activa, esperando datos». Una sala sin datos o finalizada todavía existe y no es inactiva.
- **Sala recordada:** la última guardada en ese navegador. Es una sola.
- **Sala de tu red:** una sala que existe y cuyo emisor envió su último paquete aceptado desde la misma IP que abre la página.
- **Piloto de la sala:** el que corre con la app. Se toma el del auto 0 (duda 1).

## Requisitos funcionales

### Página principal

- RF-1: CUANDO alguien abre la página principal, EL SISTEMA decide así, en orden:
  1. Si hay una sala recordada y no está inactiva, entra a esa.
  2. Si hay una sola sala de su red, entra a esa.
  3. Si hay varias salas de su red, muestra la pantalla de inicio con la lista para elegir.
  4. Si hay una sala recordada, aunque esté inactiva, entra a esa y espera los datos.
  5. Si no hay nada, muestra la pantalla de inicio.
- RF-2: SI no se puede consultar el estado de las salas, ENTONCES EL SISTEMA entra a la sala recordada; si no hay, muestra la pantalla de inicio con el aviso «sin conexión» y un botón «Reintentar».
- RF-3: CUANDO el sistema entra solo a una sala, volver atrás en el navegador no vuelve a redirigir.

### Sala recordada

- RF-4: CUANDO alguien entra a una sala con un link válido, con el PIN o eligiéndola de la lista, EL SISTEMA la recuerda en lugar de la anterior, aunque esté inactiva o llena.
- RF-5: CUANDO se entra por la coincidencia de IP de RF-1, EL SISTEMA no recuerda esa sala ni borra la que estaba recordada. Recargar esa página tampoco la recuerda.
- RF-6: SI el navegador no permite guardar, o lo guardado no es un código válido, ENTONCES EL SISTEMA funciona como si no hubiera sala recordada.

### En la sala

- RF-7: EL SISTEMA ofrece en toda sala, también inactiva, llena o con link inválido, un enlace «Ir al inicio» que muestra la pantalla de inicio sin redirigir. Recargar ahí tampoco redirige. La sala recordada se conserva.
- RF-8: EL SISTEMA ofrece en toda sala abierta un botón «Copiar link», que copia el link de esa sala y lo confirma con «link copiado». SI no se puede copiar, ENTONCES muestra el link para copiarlo a mano.

### Pantalla de inicio

- RF-9: EL SISTEMA muestra en la pantalla de inicio qué es el sitio, el campo del PIN y la sección «Soy piloto» con los pasos de instalación.
- RF-10: MIENTRAS haya una sala recordada, EL SISTEMA ofrece ahí «Volver a tu sala».
- RF-11: MIENTRAS haya salas de su red, EL SISTEMA las lista ahí con piloto, pista y tipo de sesión, aunque sea una sola. Un dato que falta se muestra `—`. La lista se consulta al abrir la pantalla.
- RF-12: EL SISTEMA ofrece en «Soy piloto» la descarga del zip de la app desde el mismo sitio. SI el zip no está publicado, ENTONCES muestra «descarga disponible próximamente» en lugar del botón.

### PIN

- RF-13: CUANDO se crea una sala, EL SISTEMA le asigna un PIN de 6 dígitos al azar, único entre las salas que existen; puede empezar con 0. Un reinicio de sala no lo cambia; si la sala se borra y se vuelve a crear, recibe otro.
- RF-14: EL SISTEMA entrega el PIN a la app en cada ack, y la app lo muestra en su ventana. MIENTRAS la app está sin conexión o el ack no trae un PIN de 6 dígitos, muestra `—`.
- RF-15: CUANDO alguien escribe el PIN de una sala que existe, EL SISTEMA entra a esa sala. Se ignoran los espacios. Con menos o más de 6 dígitos no se envía y se avisa.
- RF-16: SI el PIN no es de ninguna sala, ENTONCES EL SISTEMA muestra «PIN incorrecto» y conserva lo escrito.
- RF-17: EL SISTEMA acepta hasta 5 intentos por minuto por IP y 50 por minuto en total, correctos o no. SI se supera un límite, ENTONCES rechaza el intento, aunque el PIN sea correcto, y muestra «demasiados intentos, esperá un minuto».
- RF-18: EL SISTEMA cuenta los intentos fallidos en el resumen del log, sin escribir el PIN probado.

## Requisitos no funcionales

- RNF-1: La clave completa, el PIN y la IP no aparecen en lo que recibe el navegador ni en el log. El código de una sala se entrega solo a quien ya lo tiene, a quien acierta el PIN y a quien comparte la IP.
- RNF-2: El PIN da el mismo acceso de solo lectura que el link y cuenta para el límite de 3 espectadores.
- RNF-3: Una app vieja con el backend nuevo, y una app nueva con el backend viejo, funcionan igual que hoy, sin PIN.
- RNF-4: La IP que se compara es la de quien abre la página, no la del proxy, y no se puede falsear desde el navegador.
- RNF-5: A 360, 600, 1000 y 1280 px de ancho no hay scroll horizontal, y la pantalla de inicio se puede usar solo con el teclado.
- RNF-6: Los textos nuevos están en español y salen del mismo lugar que los demás.
- RNF-7: No se suman librerías, y leer el PIN nunca puede tirar el juego (C14).

## Casos límite

- **El navegador recuerda la sala de un amigo y él también está corriendo:** el piloto entra a la del amigo. Lo resuelve con «Ir al inicio», donde está la suya. Se acepta.
- **La única sala de la red es ajena** (LAN party, cibercafé, proveedor con IP compartida): se entra a ella, pero no queda recordada.
- **El juego sale por IPv4 y el navegador por IPv6, o hay VPN o datos móviles:** no hay coincidencia. Quedan el link y el PIN.
- **La sala de la lista se borra antes de elegirla:** se entra igual y se ve inactiva.
- **La sala está llena:** se ve el aviso de siempre, con «Ir al inicio».
- **Reinicio del backend:** cambian los PIN; las salas recordadas siguen valiendo, porque el código sale de la clave.
- **Varios ingenieros detrás de la misma IP:** comparten los 5 intentos por minuto. Se acepta.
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

1. [NECESITA ACLARACIÓN] **¿El auto 0 es siempre el del jugador, también online?** Se confirma en la prueba de AC de la T-153. Si no, hace falta un campo nuevo en el protocolo, que se acuerda antes (C6).

## Aclaraciones

Decidido por el usuario el 2026-12-26:

- La sala recordada se abre aunque esté inactiva, con un enlace al inicio (RF-1, RF-7).
- El zip se baja del mismo sitio (RF-12).
- La coincidencia por IP redirige directo, sin recordar la sala (RF-5). La spec general no lo aclara.
- La lista muestra piloto, pista y tipo de sesión (RF-11).
- Si la recordada está inactiva, gana la sala de la propia IP (RF-1). Cambia el orden de la spec general, donde la recordada va siempre primero.
