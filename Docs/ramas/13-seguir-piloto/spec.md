# Spec 13 — Seguir a un piloto

Estado: aprobada

Segunda rama de la V2 (ver el [índice](../../task.md)). La [spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) sigue mandando: lo que esta spec le agrega o le quita (el aviso sonoro) se vuelca ahí al aprobarla.

## Contexto y objetivo

El caso principal es un ingeniero que sigue a un piloto. Hoy tiene que buscarlo en la tabla cada vez, sacar de memoria si el gap crece o se achica y mirar 20 filas para enterarse de que un rival entró a boxes.

El objetivo es que quien abre el link marque a un piloto, vea de un vistazo si se acerca o se aleja de sus vecinos y se entere de lo que pasa sin vigilar la tabla.

## Usuarios

- **Ingeniero:** sigue a su piloto y le interesan sus vecinos.
- **Espectador:** elige a quién mirar y quiere saber qué pasa en la sala.

## Historias de usuario

- HU-1. Como ingeniero, quiero marcar a mi piloto y que quede marcado al recargar o compartir el link, para no buscarlo cada vez.
- HU-2. Como ingeniero, quiero saber si mi piloto se acerca al de adelante o si se le acerca el de atrás, para avisarle.
- HU-3. Como ingeniero, quiero una lista de lo que fue pasando, para no perderme una parada o un cambio de posición.

## Definiciones

- **Lugar:** el número que identifica a un auto dentro del servidor. Es el que va en `?piloto=N`. No identifica a una persona.
- **Lugar válido:** un entero de 0 en adelante, escrito solo con dígitos y sin ceros a la izquierda. Con `?piloto` repetido vale el primero.
- **Piloto seguido:** el piloto del lugar que se está siguiendo. Hay como máximo uno por pestaña. Su nombre es el primero que la página ve en ese lugar.
- **Vecino de adelante y de atrás:** el auto conectado inmediatamente arriba y abajo del seguido en la tabla. Un seguido desconectado no tiene vecinos.
- **Reinicio:** el de la spec general (cambian la pista, el layout, el servidor o el tipo de sesión). Volver a largar la misma sesión no es un reinicio.
- **Medición:** el gap con un vecino en el momento en que la página ve que las vueltas del seguido subieron en 1.
- **Tendencia:** la diferencia entre dos mediciones de vueltas consecutivas con el mismo vecino.
- **Interrupción:** un corte de conexión, «sala llena», o la sala en `sin_datos` o `inactiva`.
- **Evento:** un cambio que la página ve entre dos estados de la sala mientras está abierta, sin una interrupción en el medio.

## Requisitos funcionales

### Elegir a quién seguir

- RF-1: CUANDO el usuario toca «Seguir» en el panel de un piloto, EL SISTEMA pasa a seguirlo, deja de seguir al anterior y pone `?piloto=N` en la dirección, sin recargar y sin sumar un paso al historial del navegador.
- RF-2: CUANDO el usuario toca «Dejar de seguir», EL SISTEMA deja de seguir y quita `?piloto` de la dirección, sin sumar un paso al historial.
- RF-3: MIENTRAS hay un seguimiento, EL SISTEMA muestra arriba de la tabla el nombre del seguido, o «esperando al lugar N», y el botón «Dejar de seguir». El panel del seguido también ofrece ese botón.
- RF-4: CUANDO se abre una dirección con un lugar válido que tiene piloto, EL SISTEMA lo sigue.
- RF-5: SI el lugar seguido no tiene piloto o su nombre está vacío, ENTONCES EL SISTEMA espera, sin límite de tiempo, sin avisar error y sin quitar `?piloto`.
- RF-6: SI `?piloto` no es un lugar válido, ENTONCES EL SISTEMA lo ignora y muestra la sala normalmente, no «link inválido».
- RF-7: MIENTRAS hay un piloto seguido, EL SISTEMA resalta su fila con una marca además del color, distinta de la de la fila con el panel abierto.
- RF-8: SI el lugar seguido pasa a tener otro nombre, también después de un reinicio, ENTONCES EL SISTEMA deja de seguir, quita `?piloto` y muestra «dejaste de seguir a {nombre}: hay otro piloto en su lugar» hasta que el usuario lo cierre o siga a otro.
- RF-9: CUANDO hay un reinicio o una interrupción, EL SISTEMA conserva el seguimiento.
- RF-10: SI el seguido se desconecta y conserva su lugar y su nombre, ENTONCES EL SISTEMA lo sigue igual.

### Tendencia

- RF-11: MIENTRAS la sesión es una carrera y hay un piloto seguido, EL SISTEMA muestra arriba de la tabla el nombre de cada vecino, el intervalo con él y su tendencia.
- RF-12: CUANDO las vueltas del seguido suben en 1, EL SISTEMA actualiza la tendencia. Para el de adelante muestra «se acerca» o «se aleja» (el seguido respecto de él); para el de atrás, «se le acerca» o «se le aleja» (el de atrás respecto del seguido); en los dos casos con los segundos por vuelta, con un decimal.
- RF-13: SI la diferencia entre las dos mediciones, en ms y sin redondear, es menor que 100, ENTONCES EL SISTEMA muestra «sin cambios».
- RF-14: SI no hay dos mediciones válidas, ENTONCES EL SISTEMA muestra `—` en la tendencia. Una medición no es válida si falta el intervalo, si el seguido o el vecino están en boxes o con dato viejo, o si la sesión no es carrera.
- RF-15: CUANDO cambia el vecino, las vueltas del seguido bajan o suben en más de 1, hay un reinicio o una interrupción, o se cambia de seguido, EL SISTEMA descarta las mediciones.
- RF-16: SI el seguido no tiene vecino de un lado, ENTONCES EL SISTEMA no muestra ese lado.
- RF-17: MIENTRAS la sesión es práctica o qualy, o el tipo no se conoce, EL SISTEMA no muestra vecinos ni tendencia.

### Feed de eventos

- RF-18: EL SISTEMA registra los eventos de todos los pilotos con estos textos:
  - «{piloto}: mejor vuelta de la sala {tiempo}», cuando su mejor vuelta queda por debajo de la menor que había en la sala (la primera con tiempo también cuenta).
  - «{piloto}: mejor personal {tiempo}», cuando baja su mejor vuelta y no es la de la sala.
  - «{piloto} entró a boxes», cuando pasa de en pista a boxes.
  - «{piloto}: de {posición anterior} a {posición nueva}».
  - «{piloto} se desconectó», cuando pasa de conectado a desconectado.
- RF-19: CUANDO un auto mantiene durante 3 s una posición distinta de la última registrada, EL SISTEMA registra un cambio de posición, con la hora de ese momento. Cada cambio de posición reinicia la espera, y volver a la registrada no genera evento. Un auto desconectado no genera cambios de posición: solo «se desconectó». Los demás que cambian de puesto por eso, sí.
- RF-20: EL SISTEMA muestra cada evento con la hora del navegador, del más nuevo al más viejo.
- RF-21: EL SISTEMA guarda los últimos 50 eventos de cada piloto y muestra como máximo 50.
- RF-22: CUANDO el usuario toca «Eventos», EL SISTEMA abre el feed: desde 1000 px de ancho, al costado de la tabla; por debajo, a pantalla completa. Feed y panel de piloto comparten ese lugar y hay uno solo abierto a la vez. El usuario puede cerrarlo.
- RF-23: MIENTRAS hay un piloto seguido, EL SISTEMA resalta sus eventos y permite ver solo los de él. Si se deja de seguir, vuelve a mostrar todos.
- RF-24: CUANDO termina una interrupción, EL SISTEMA no registra como eventos las diferencias con lo que mostraba antes.
- RF-25: CUANDO hay un reinicio o la sala pasa a inactiva, EL SISTEMA vacía el feed.
- RF-26: SI no hay ningún evento que mostrar, ENTONCES EL SISTEMA muestra «sin eventos todavía».

## Requisitos no funcionales

- RNF-1: La tendencia y el feed reflejan un cambio en menos de 1 s desde que la página recibe el estado, salvo la espera de RF-19.
- RNF-2: A 360, 600, 1000 y 1280 px de ancho, con nombres de 64 caracteres, no hay scroll horizontal.
- RNF-3: Los textos nuevos están en español y salen del mismo lugar que los demás.
- RNF-4: No cambian la app de Python, el protocolo ni el backend, y no se suman librerías.

## Casos límite

- **Página abierta a mitad de carrera:** el feed empieza vacío y la tendencia aparece después de dos vueltas del seguido.
- **Recargar:** se mantiene el seguimiento por la dirección; el feed y las mediciones se pierden.
- **Link compartido tarde:** si en ese lugar ya hay otra persona, se sigue a esa. La dirección no lleva el nombre.
- **Cambio de piloto en resistencia:** el mismo auto con otro nombre corta el seguimiento. Se acepta.
- **Dos pilotos con el mismo nombre:** son lugares distintos y no se mezclan.
- **Seguido líder o último:** se ve un solo lado.
- **Pelea cerrada:** si el vecino cambia en cada vuelta, la tendencia queda en `—`. Se acepta.
- **Vecino doblado o que dobla:** sin intervalo en segundos, la tendencia es `—`.
- **Largada, también repetida sin reinicio:** muchos cambios de posición pueden llenar el feed. Se acepta.
- **Sala finalizada:** se conservan el seguimiento y el feed, sin eventos nuevos.
- **Pestaña oculta:** las reglas son las mismas; el navegador puede atrasar la espera de 3 s. Se acepta.

## Fuera de alcance

- **Aviso sonoro** (decidido el 2026-12-25). La spec general y el índice todavía lo nombran: se quita al aprobar.
- Seguir a más de un piloto.
- Tendencia en práctica y qualy, y tendencia contra pilotos que no sean los vecinos.
- Guardar el feed entre recargas, o eventos anteriores a abrir la página.
- Notificaciones del navegador.
- Posiciones ganadas y perdidas, paradas e incidentes (rama 14).

## Criterios de finalización

- Cada RF y RNF tiene un test o una comprobación a mano anotada.
- Lo nuevo tiene su fila en el plan maestro (C3) y la spec general lo refleja, sin el aviso sonoro.
- Los tests del frontend pasan (C12).
- Probado en Chrome, a 360 px y en escritorio, con el simulador en carrera.

## Dudas abiertas

Ninguna.
