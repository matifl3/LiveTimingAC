# Spec 14 — Datos de carrera

Estado: aprobada

Tercera rama de la V2 (ver el [índice](../../task.md)). La [spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) sigue mandando: lo que esta spec le agrega se vuelca ahí al aprobarla.

## Contexto y objetivo

La tabla muestra cómo está la carrera ahora, pero no cómo se llegó ahí ni dónde está cada auto. El ingeniero tiene que recordar de dónde largó cada rival, contar paradas de memoria y adivinar por los gaps si alguien quedó parado en la pista.

El objetivo es que quien abre el link vea cuánto ganó o perdió cada piloto, qué paradas hizo, quién puede haber tenido un incidente y dónde está cada auto en la vuelta.

## Usuarios

- **Ingeniero:** decide la estrategia de su piloto según las paradas y el tráfico.
- **Espectador:** quiere seguir la carrera de un vistazo.

## Historias de usuario

- HU-1. Como ingeniero, quiero ver las posiciones ganadas y perdidas, para saber cómo viene la carrera de cada uno.
- HU-2. Como ingeniero, quiero saber cuántas veces paró cada rival, cuánto estuvo y hace cuántas vueltas, para decidir mi parada.
- HU-3. Como espectador, quiero un aviso cuando un auto queda casi detenido en la pista, para avisar al piloto.
- HU-4. Como ingeniero, quiero ver dónde está cada auto en la vuelta, para saber dónde va a salir mi piloto de boxes.
- HU-5. Como espectador, quiero la velocidad máxima de cada piloto, para compararlos.

## Definiciones

- **Largada vista:** la sala recibe la carrera con todos los autos conectados sin vueltas completadas y detenidos, antes de que alguno se mueva.
- **Largada:** el momento en que, con todos los autos sin vueltas completadas, alguno supera los 30 km/h por primera vez. Si la sala no la vio, la carrera se considera largada desde que la recibe.
- **Referencia:** la posición contra la que se comparan las ganadas y perdidas. Es la de largada; sin largada vista, la primera que la sala vio para ese piloto.
- **Parada:** toda pasada por boxes después de la largada, con o sin detención. Empieza cuando el auto pasa de en pista a boxes y termina cuando vuelve a la pista.
- **Casi detenido:** velocidad menor que 30 km/h.
- **Nueva largada:** se vuelve a correr la misma sesión sin reinicio de sala. Se reconoce porque todos vuelven a estar en la grilla (sin vueltas y detenidos) o porque bajan las vueltas, con la misma confirmación que ya borra el historial.

## Requisitos funcionales

### Posiciones ganadas y perdidas

- RF-1: MIENTRAS la sesión es una carrera, EL SISTEMA muestra junto a la posición de cada piloto conectado las ganadas (`↑N`) o las perdidas (`↓N`) respecto de su referencia.
- RF-2: SI la diferencia es 0, o el piloto está desconectado, ENTONCES EL SISTEMA no muestra nada.
- RF-3: SI la sala no vio la largada, ENTONCES EL SISTEMA usa la primera posición que vio y el panel del piloto aclara que la diferencia se cuenta desde que la sala recibe la carrera, no desde la largada.

### Paradas

- RF-4: MIENTRAS la sesión es una carrera, EL SISTEMA muestra en el panel del piloto la cantidad de paradas, el tiempo en boxes de la última y las vueltas completadas desde que salió.
- RF-5: CUANDO un auto pasa de en pista a boxes después de la largada, EL SISTEMA suma una parada.
- RF-6: MIENTRAS un auto está en una parada, EL SISTEMA muestra el tiempo en boxes corriendo y `—` en las vueltas desde la última.
- RF-7: SI no hubo ninguna parada, ENTONCES EL SISTEMA muestra 0 paradas y `—` en el tiempo y en las vueltas.
- RF-8: SI el auto se desconecta en boxes o la sala deja de recibir datos durante la parada, ENTONCES EL SISTEMA conserva la parada en la cuenta y muestra `—` en su tiempo.
- RF-9: SI la sala no vio la largada, ENTONCES EL SISTEMA aclara en el panel que solo cuenta las paradas vistas.

### Velocidad máxima

- RF-10: EL SISTEMA muestra en el panel del piloto, en cualquier tipo de sesión, la mayor velocidad que la sala recibió de ese piloto, en km/h enteros.
- RF-11: SI no llegó ningún dato de velocidad, ENTONCES EL SISTEMA muestra `—`.

### Posible incidente

- RF-12: MIENTRAS la sesión es una carrera ya largada, CUANDO un auto conectado y fuera de boxes lleva 3 s casi detenido, EL SISTEMA marca su fila con «posible incidente», con un símbolo y texto además del color.
- RF-13: CUANDO el auto marcado supera los 30 km/h, entra a boxes o se desconecta, EL SISTEMA quita la marca.
- RF-14: SI faltan datos del auto (velocidad sin dato o dato viejo), ENTONCES EL SISTEMA no crea la marca y el tiempo sin datos no cuenta para los 3 s.

### Barra de posición en pista

- RF-15: MIENTRAS la sesión es una carrera, EL SISTEMA muestra arriba de la tabla una línea que representa una vuelta, con cada auto conectado y fuera de boxes según su avance, identificado por su posición.
- RF-16: MIENTRAS hay un piloto seguido, EL SISTEMA destaca su marca en la barra, con algo además del color, y la dibuja por encima de las demás.
- RF-17: CUANDO el usuario toca un auto de la barra, EL SISTEMA abre su panel.
- RF-18: SI un auto no tiene dato de avance, ENTONCES EL SISTEMA no lo dibuja en la barra.
- RF-19: MIENTRAS la sesión es práctica o qualy, o el tipo no se conoce, EL SISTEMA no muestra la barra, las ganadas y perdidas, las paradas ni el aviso de incidente.

### Ciclo de vida de los datos

- RF-20: EL SISTEMA muestra las mismas ganadas, paradas, velocidad máxima y avisos a todos los que abren la sala, también después de recargar.
- RF-21: CUANDO hay un reinicio de sala, EL SISTEMA borra las referencias, las paradas, las velocidades máximas y los avisos.
- RF-22: CUANDO en un lugar aparece otro piloto, o hay una nueva largada, EL SISTEMA empieza de cero los datos de ese auto.

## Requisitos no funcionales

- RNF-1: Un cambio se ve en menos de 1 s desde la pista, salvo la espera de RF-12.
- RNF-2: A 360, 600, 1000 y 1280 px de ancho, con 64 autos y nombres de 64 caracteres, no hay scroll horizontal.
- RNF-3: Los textos nuevos están en español y salen del mismo lugar que los demás.
- RNF-4: No cambian la app del juego ni el protocolo, y no se suman librerías.

## Casos límite

- **Sala abierta a mitad de carrera:** hay ganadas y paradas contadas desde ese momento, con la aclaración de RF-3 y RF-9.
- **Largada desde boxes:** salir de boxes no es una parada.
- **Volver a boxes con ESC:** cuenta como parada, porque no se distingue de entrar manejando.
- **Entrar a boxes antes de la largada:** no cuenta.
- **Autos que abandonan:** al irse al final de la tabla, los de atrás ganan posiciones. Se acepta.
- **Después de la bandera a cuadros:** un auto que frena o se queda en pista puede marcarse como incidente. Se acepta hasta la rama 15.
- **Juego en pausa (offline):** los autos no se mueven y pueden quedar marcados. Se acepta.
- **Autos encimados en la barra:** se superponen; el seguido queda arriba.
- **Doblados en la barra:** la barra muestra el lugar en la vuelta, no la vuelta.

## Fuera de alcance

- Detección de colisiones, de golpes o de frenadas bruscas.
- Incidentes en práctica y qualy.
- Eventos nuevos en el feed (paradas e incidentes).
- Historial de cada parada: solo se muestran la cantidad y la última.
- Las paradas y velocidades en los archivos CSV y JSON.
- El mapa de la pista (rama 17) y la llegada de cada auto (rama 15).

## Criterios de finalización

- Cada RF y RNF tiene un test o una comprobación a mano anotada.
- Lo nuevo tiene su fila en el plan maestro (C3) y la spec general lo refleja.
- Los tests del backend y del frontend pasan (C12).
- Probado en Chrome, a 360 px y en escritorio, con el simulador en carrera.
- Probado dentro de AC lo que dicen las dudas abiertas.

## Dudas abiertas

Ninguna que frene el plan. Queda un supuesto sin probar: que en la grilla AC informa 0 vueltas, velocidad 0 y la posición de largada. Decidido el 2026-12-25: se planifica así y se prueba en el juego (T-151); si falla, se corrige acá.
