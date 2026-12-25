# Spec 15 — Fin de sesión

Estado: propuesta, falta aprobarla

Cuarta rama de la V2 (ver el [índice](../../task.md)). La [spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) sigue mandando: lo que esta spec le agrega se vuelca ahí al aprobarla.

## Contexto y objetivo

La página no dice cuánto falta para que termine la sesión ni quién ya terminó la carrera. Después de la bandera, el orden sigue cambiando: los autos dan la vuelta de enfriamiento, vuelven a boxes o se desconectan, y el que ganó puede aparecer último. Cuando el servidor pasa a la sesión siguiente, el resultado se pierde.

El objetivo es que quien abre el link sepa cuánto falta, vea la llegada de cada auto y pueda consultar el resultado aunque ya haya empezado otra sesión.

## Usuarios

- **Ingeniero:** calcula combustible, paradas y ritmo según lo que falta, y revisa el resultado al terminar.
- **Espectador:** quiere saber quién ganó.

## Historias de usuario

- HU-1. Como ingeniero, quiero ver el tiempo o las vueltas que faltan, para decidir la estrategia.
- HU-2. Como espectador, quiero saber cuándo cae la bandera a cuadros y quiénes ya llegaron.
- HU-3. Como ingeniero, quiero que el resultado no cambie cuando los autos vuelven a boxes o se van, para revisarlo tranquilo.
- HU-4. Como ingeniero, quiero ver el resultado de la qualy cuando ya empezó la carrera, para saber qué tiempo hizo cada rival.

## Definiciones

- **Carrera por vueltas:** la sesión informa un total de vueltas mayor que 0. **Carrera por tiempo:** no lo informa.
- **Llegada:** el momento en que un auto cruza la meta y termina su carrera. El primero en llegar es el **ganador**.
- **Bandera a cuadros:** desde la primera llegada.
- **Sigue corriendo:** auto conectado, con piloto, que todavía no llegó.
- **Carrera terminada:** hubo al menos una llegada y ya nadie sigue corriendo.
- **Llegada vista:** la sala recibió datos de ese auto cuando todavía corría. Si la primera noticia es que ya había terminado, la llegada es **no vista**.
- **Sesión anterior:** la última sesión con al menos una vuelta completada que la sala tuvo antes de la actual. «Nueva largada» es la de la [rama 14](../14-datos-carrera/spec.md).

## Requisitos funcionales

### Lo que falta

- RF-1: MIENTRAS la sesión informa el tiempo restante y no es una carrera por vueltas, EL SISTEMA lo muestra en la cabecera, en práctica, qualy y carrera.
- RF-2: MIENTRAS la sesión es una carrera por vueltas, EL SISTEMA muestra en la cabecera la vuelta que recorre el líder y el total («Vuelta 12 de 20»), y no muestra el tiempo.
- RF-3: SI no llega el dato (tipo de sesión sin confirmar, una app vieja o un valor que no sirve), ENTONCES EL SISTEMA no muestra nada en ese lugar.
- RF-4: CUANDO el tiempo se agota, EL SISTEMA muestra `0:00` hasta que cambie la sesión o caiga la bandera.
- RF-5: MIENTRAS la sala está sin datos, EL SISTEMA deja quieto el último valor recibido.

### Bandera a cuadros y llegada

- RF-6: CUANDO llega el ganador, EL SISTEMA muestra en la cabecera «Bandera a cuadros» y cuántos autos llegaron, en lugar de lo que faltaba.
- RF-7: CUANDO un auto llega, EL SISTEMA muestra «Llegó» en su columna Estado, con un símbolo además del texto.
- RF-8: CUANDO ya nadie sigue corriendo, EL SISTEMA muestra «Carrera terminada» en la cabecera.
- RF-9: DESDE la bandera, EL SISTEMA ordena la tabla así: primero por vueltas, contando para los que siguen corriendo la que están terminando; a igual cantidad, los que llegaron van antes, por orden de llegada, y después los que siguen corriendo, por posición en vivo. Los desconectados sin llegar van al final.
- RF-10: CUANDO un auto llega, EL SISTEMA fija sus vueltas, su última y mejor vuelta, su ritmo, sus paradas y su velocidad máxima. La vuelta de enfriamiento no cuenta.
- RF-11: EL SISTEMA muestra a los que llegaron el gap con el ganador medido en la meta: el tiempo si dieron las mismas vueltas y «+N vueltas» si dieron menos. El intervalo es lo mismo contra la fila anterior, y `—` si esa fila no llegó o dio otra cantidad de vueltas.
- RF-12: SI un auto que llegó vuelve a boxes, se desconecta o deja su lugar a otro piloto, ENTONCES EL SISTEMA conserva su fila, su puesto y su nombre, sin atenuarla. El piloto nuevo no aparece hasta la sesión siguiente.
- RF-13: SI la llegada no fue vista, ENTONCES EL SISTEMA la ubica antes que las vistas de igual cantidad de vueltas, en el orden que informa el juego, y muestra `—` en los gaps de tiempo que dependen de ella.
- RF-14: DESDE que un auto llega, EL SISTEMA no lo marca como posible incidente, no lo dibuja en la barra de pista ni le calcula la tendencia, y DESDE la bandera no anota cambios de posición en el feed.
- RF-15: CUANDO hay un reinicio de sala o una nueva largada, EL SISTEMA borra las llegadas.

### Sesión anterior

- RF-16: CUANDO una sesión con al menos una vuelta completada termina por un reinicio de sala o por una nueva largada, EL SISTEMA guarda su resultado como sesión anterior y reemplaza al que hubiera.
- RF-17: SI la sesión que termina no tuvo ninguna vuelta completada, ENTONCES EL SISTEMA conserva la sesión anterior que ya tenía.
- RF-18: MIENTRAS hay una sesión anterior, EL SISTEMA ofrece un botón «Sesión anterior» que muestra su resultado en el lugar de la tabla, con pista, tipo de sesión y un botón para volver a la actual.
- RF-19: EL SISTEMA muestra en ese resultado posición, piloto, auto, vueltas, mejor vuelta, gap y si llegó o abandonó, tal como quedaron.
- RF-20: SI la sesión anterior es una carrera que no terminó, ENTONCES EL SISTEMA aclara «sin terminar».
- RF-21: SI al cambiar la sesión el juego borra los tiempos antes de avisar el cambio, ENTONCES EL SISTEMA guarda el resultado de antes del borrado.
- RF-22: CUANDO la sala se borra, EL SISTEMA borra también la sesión anterior.
- RF-23: EL SISTEMA muestra las mismas llegadas y la misma sesión anterior a todos los que abren la sala, también después de recargar.

## Requisitos no funcionales

- RNF-1: Una llegada se ve en menos de 1 s desde la pista, con cualquier cantidad de autos.
- RNF-2: A 360, 600, 1000 y 1280 px de ancho, con 64 autos y nombres de 64 caracteres, no hay scroll horizontal.
- RNF-3: Los textos nuevos están en español y salen del mismo lugar que los demás.
- RNF-4: No se suman librerías.
- RNF-5: Una app vieja con el backend nuevo, y una app nueva con el backend viejo, funcionan igual que hoy, sin lo de esta rama.
- RNF-6: Con 64 autos, la app no pasa de 60 paquetes por segundo, el límite por emisor.
- RNF-7: Leer los datos nuevos nunca puede tirar el juego (C14).

## Casos límite

- **Doblado que llega antes que el segundo:** cruza la meta enseguida del ganador, pero con menos vueltas. Queda detrás de quien todavía corre en la vuelta del ganador.
- **Un auto que iba adelante abandona después de la bandera:** los de atrás suben un puesto, aunque ya hayan llegado. Es el único cambio posible después de llegar.
- **Alguien queda detenido y conectado:** la carrera sigue «con bandera» hasta que se vaya o cambie la sesión.
- **Llegada en boxes:** cuenta igual si el juego la informa.
- **Cambio de emisor después de la bandera:** se conserva el orden de llegada; los gaps entre llegadas de emisores distintos son `—`, porque sus relojes no se pueden comparar.
- **Reinicio del backend:** se pierden las llegadas y la sesión anterior, como todo lo demás (C4).
- **Dos carreras seguidas en el mismo servidor:** la nueva largada guarda la primera como sesión anterior.
- **Cambio de servidor o de pista:** también deja la sesión anterior disponible, porque la sala es la misma.
- **Volver al menú 10 minutos:** la sala se borra, con su sesión anterior.
- **Penalizaciones y descalificaciones:** el juego no las informa a la app. El resultado es el orden en la pista.

## Fuera de alcance

- Más de una sesión anterior.
- Las vueltas, el ritmo y el panel del piloto de la sesión anterior, y descargarla en CSV o JSON.
- Penalizaciones, descalificaciones y resultado oficial del servidor.
- Una estimación de las vueltas que faltan en una carrera por tiempo.
- Eventos nuevos en el feed (llegadas) y avisos sonoros.
- Orden por abandono: los que no llegan van al final con el criterio de hoy.

## Criterios de finalización

- Cada RF y RNF tiene un test o una comprobación a mano anotada.
- El protocolo nuevo está en la spec general, en el `README.md` de la app y en los datagramas de prueba (C6).
- Lo nuevo tiene su fila en el plan maestro (C3) y la spec general lo refleja.
- Los tests del backend, del frontend y de la app pasan, y `check_py33.py` sale con 0 (C12).
- Probado en Chrome, a 360 px y en escritorio, con el simulador.
- Probado dentro de AC con una carrera completa (T-170).

## Dudas abiertas

El juego tiene los datos, pero no está probado cómo se comportan. Se responden con la prueba T-153, antes de programar nada que dependa de ellas; si algo falla, se corrige acá.

1. **¿`RaceFinished` funciona para todos los autos online, o solo para el propio?** De eso depende cómo se detecta la llegada. El plan propone usarlo y tiene una alternativa.
2. **¿En qué momento cambia?** Tiene que ser al cruzar la meta, junto con `vueltas` o hasta 2 s después.
3. **¿Qué informa el tiempo restante** al agotarse, en una carrera por vueltas y en una práctica sin límite?
4. **¿El total de vueltas es 0** en una carrera por tiempo?
5. **Al pasar de sesión, ¿se borran primero las vueltas o cambia primero el tipo?** RF-21 cubre los dos casos, con un tope de 10 s.
