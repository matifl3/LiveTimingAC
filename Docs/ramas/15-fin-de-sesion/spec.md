# Spec 15 — Fin de sesión

Estado: borrador (se había aprobado el 2026-12-25; cambió con la clarificación del 2026-12-26 y falta aprobarla de nuevo)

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

- **Carrera por vueltas:** una carrera que informa un total de vueltas mayor que 0. **Carrera por tiempo:** una que informa un total de 0. Si el total no llega, no es ninguna de las dos y vale RF-3.
- **Líder:** la primera fila de la tabla.
- **Llegada:** el momento en que un auto cruza la meta y termina su carrera, según lo informa el juego (duda 1). Una vez informada no se deshace, aunque la señal se retire o quede sin dato, hasta RF-15.
- **Ganador:** de los que llegaron, el primero en el orden de RF-9. Casi siempre es el primero en llegar.
- **Bandera a cuadros:** desde la primera llegada.
- **Sin llegar:** auto con piloto que todavía no llegó. **Sigue corriendo:** está sin llegar, conectado y fuera de boxes.
- **Carrera terminada:** hubo al menos una llegada y ya nadie sigue corriendo. Los que están sin llegar en boxes no la frenan.
- **Llegada vista:** la sala recibió datos de ese auto cuando todavía corría. Si la primera noticia es que ya había terminado, la llegada es **no vista**.
- **Vuelta completada:** cuenta aunque no tenga tiempo, y también la de un piloto desconectado que sigue en la tabla.
- **Sesión anterior:** la última sesión con al menos una vuelta completada que la sala tuvo antes de la actual.
- **Nueva largada:** en esta spec es de toda la sala: los conectados con piloto vuelven a estar todos en la grilla (sin vueltas y detenidos), o todos tienen menos vueltas que antes. Que bajen las vueltas de un solo auto no lo es: no borra llegadas ni guarda la sesión.

## Requisitos funcionales

### Lo que falta

- RF-1: MIENTRAS la sesión informa el tiempo restante y no es una carrera por vueltas, EL SISTEMA lo muestra en la cabecera, en práctica, qualy y carrera, como `m:ss` o, desde una hora, `h:mm:ss`, redondeado hacia arriba al segundo.
- RF-2: MIENTRAS la sesión es una carrera por vueltas, EL SISTEMA muestra en la cabecera la vuelta que recorre el líder y el total («Vuelta 12 de 20»), y no muestra el tiempo. Antes de largar es «Vuelta 1 de 20» y nunca pasa del total. Sin líder, o sin dato de sus vueltas, vale RF-3.
- RF-3: SI no llega el dato, ENTONCES EL SISTEMA no muestra nada en ese lugar. Es sin dato: el tipo de sesión sin confirmar, una app vieja, una carrera sin total de vueltas, una sesión sin límite de tiempo, y un tiempo no numérico o de más de 24 h. Un tiempo negativo es tiempo agotado.
- RF-4: CUANDO el tiempo se agota, EL SISTEMA muestra `0:00` hasta que cambie la sesión o caiga la bandera.
- RF-5: MIENTRAS la sala está sin datos o finalizada, EL SISTEMA deja quieto el último valor recibido.

### Bandera a cuadros y llegada

- RF-6: CUANDO se produce la primera llegada, EL SISTEMA muestra en la cabecera «Bandera a cuadros» y «llegaron 5 de 18», en lugar de lo que faltaba. El total son los que llegaron más los que siguen corriendo.
- RF-7: CUANDO un auto llega, EL SISTEMA muestra «Llegó» en su columna Estado, con un símbolo además del texto.
- RF-8: CUANDO ya nadie sigue corriendo, EL SISTEMA muestra «Carrera terminada» en la cabecera. SI después un auto sin llegar vuelve a la pista, ENTONCES vuelve a mostrar «Bandera a cuadros».
- RF-9: DESDE la bandera, EL SISTEMA ordena la tabla así:
  - Primero por vueltas, contando para los conectados sin llegar la que están terminando.
  - A igual cantidad, los que llegaron van antes, por orden de llegada, y después los conectados sin llegar, por posición en vivo.
  - Los desconectados sin llegar van al final.
  - Con la carrera terminada, también los conectados sin llegar van debajo de todos los que llegaron, y antes que los desconectados.
  - El orden de llegada es el del instante en que cada uno cruzó la meta. Si coincide, decide la posición que informa el juego en ese momento y, si también coincide, el número de lugar.
- RF-10: CUANDO un auto llega, EL SISTEMA fija sus vueltas, su última y mejor vuelta, su ritmo, sus paradas y su velocidad máxima. La vuelta de enfriamiento no cuenta. El tiempo de la última vuelta, y la mejor si cambia con ella, se aceptan hasta 2 s después de la llegada, medidos con el reloj de la app; a los 2 s exactos todavía valen.
- RF-11: EL SISTEMA muestra a los que llegaron el gap con el ganador medido en la meta: el tiempo si dieron las mismas vueltas y «+N vueltas» si dieron menos. El intervalo es lo mismo contra la fila anterior, y `—` si esa fila no llegó o dio otra cantidad de vueltas. Los que siguen corriendo conservan el cálculo de siempre, contra lo que el líder y la fila anterior recorrieron hasta su llegada, y `—` si falta el dato.
- RF-12: SI un auto que llegó vuelve a boxes, se desconecta o deja su lugar a otro piloto, ENTONCES EL SISTEMA conserva su fila, su nombre, su lugar en el orden de llegada y el estado «Llegó», sin atenuarla. El piloto nuevo no aparece hasta la sesión siguiente. Es una excepción a la regla general que manda a los desconectados, atenuados, al final.
- RF-13: SI la llegada no fue vista, ENTONCES EL SISTEMA la ubica antes que las vistas de igual cantidad de vueltas, según la primera posición que el juego informó de ese auto después de llegar, y muestra `—` en los gaps de tiempo que dependen de ella.
- RF-14: DESDE que un auto llega, EL SISTEMA no lo marca como posible incidente, no lo dibuja en la barra de pista, no calcula la tendencia con él (ni como seguido ni como vecino: se muestra `—`) y no anota en el feed su entrada a boxes, su desconexión ni una mejor vuelta posterior a los 2 s de RF-10. DESDE la bandera no anota cambios de posición de nadie.
- RF-15: CUANDO hay un reinicio de sala o una nueva largada, EL SISTEMA borra las llegadas.
- RF-24: MIENTRAS haya alguna llegada no vista, EL SISTEMA aclara en la cabecera «orden de llegada según el juego», también al mostrar esa carrera como sesión anterior.
- RF-25: EL SISTEMA sigue mostrando a los que llegaron sus posiciones ganadas y perdidas, según el puesto que ocupan, aunque se desconecten.

### Sesión anterior

- RF-16: CUANDO una sesión con al menos una vuelta completada termina por un reinicio de sala o por una nueva largada, EL SISTEMA guarda su resultado como sesión anterior y reemplaza al que hubiera.
- RF-17: SI la sesión que termina no tuvo ninguna vuelta completada, ENTONCES EL SISTEMA conserva la sesión anterior que ya tenía.
- RF-18: MIENTRAS hay una sesión anterior, EL SISTEMA ofrece un botón «Sesión anterior» que muestra su resultado en el lugar de la tabla, con pista, layout, tipo de sesión y un botón para volver a la actual. Al abrirlo se cierran el panel y el feed; el seguimiento se conserva y el feed sigue anotando.
- RF-19: EL SISTEMA muestra en ese resultado las filas que tenía la tabla, desconectados incluidos, con posición, piloto, auto, vueltas, mejor vuelta y gap, tal como quedaron. Si fue una carrera, cada fila dice además «Llegó», «En carrera» (seguía corriendo, o estaba conectado en boxes y no había caído la bandera) o «Abandonó» (los demás). En práctica y qualy no se muestra ese dato.
- RF-20: SI la sesión anterior es una carrera que no terminó, ENTONCES EL SISTEMA aclara «sin terminar». SI la app no informaba las llegadas, ENTONCES aclara «sin datos de llegada» y no dice quién llegó ni quién abandonó.
- RF-21: SI al cambiar la sesión el juego borra las vueltas o los tiempos antes de avisar el cambio, y el aviso llega menos de 10 s después, ENTONCES EL SISTEMA guarda el resultado de antes del borrado. A los 10 s exactos o más, vale lo que haya en ese momento.
- RF-22: CUANDO la sala se borra, EL SISTEMA borra también la sesión anterior.
- RF-23: EL SISTEMA muestra las mismas llegadas y la misma sesión anterior a todos los que abren la sala, también después de recargar.
- RF-26: SI el resultado anterior no se puede cargar, ENTONCES EL SISTEMA avisa «no se pudo cargar» y permite reintentar o volver a la sesión actual.
- RF-27: MIENTRAS se muestra la sesión anterior: si la sesión vuelve a cambiar, EL SISTEMA muestra la nueva sesión anterior; si se corta la conexión, conserva lo que muestra; si la sala pasa a inactiva o se llena, cierra esa vista.

## Requisitos no funcionales

- RNF-1: Una llegada se ve en menos de 1 s desde que el juego la informa, con cualquier cantidad de autos.
- RNF-2: A 360, 600, 1000 y 1280 px de ancho, con 64 autos y nombres de 64 caracteres, no hay scroll horizontal.
- RNF-3: Los textos nuevos están en español y salen del mismo lugar que los demás.
- RNF-4: No se suman librerías.
- RNF-5: Una app vieja con el backend nuevo, y una app nueva con el backend viejo, funcionan igual que hoy, sin lo que falta ni las llegadas. La sesión anterior sí funciona con una app vieja, con la aclaración de RF-20.
- RNF-6: Con 64 autos, la app no pasa de 60 paquetes por segundo, el límite por emisor.
- RNF-7: Leer los datos nuevos nunca puede tirar el juego (C14).

## Casos límite

- **Doblado que llega antes que el segundo:** cruza la meta enseguida del ganador, pero con menos vueltas. Queda detrás de quien todavía corre en la vuelta del ganador.
- **Un auto que iba adelante abandona después de la bandera:** los de atrás suben un puesto, aunque ya hayan llegado.
- **Una llegada no vista que se conoce tarde:** puede bajar un puesto a los que ya habían llegado. Fuera de eso, el puesto de quien llegó solo cambia por los que no llegaron: si abandonan, si vuelven o al terminar la carrera (RF-9). Entre las llegadas vistas, el orden no cambia nunca.
- **Alguien queda detenido en la pista y conectado:** la carrera sigue «con bandera» hasta que vuelva a boxes, se vaya o cambie la sesión. Se acepta.
- **Abandono que queda conectado en boxes, o piloto que nunca largó:** no frena «Carrera terminada» y termina debajo de los que llegaron.
- **Parada en boxes en la última vuelta:** si no queda nadie más corriendo, se ve «Carrera terminada» hasta que el auto sale. Se acepta.
- **Desconectado sin llegar que vuelve:** se lo trata como a cualquier conectado sin llegar.
- **Alguien entra después de la bandera:** aparece como un conectado sin llegar; si sale a pista, cuenta como que sigue corriendo hasta que vuelva a boxes. Se acepta. Si ocupa el lugar de uno que llegó, vale RF-12.
- **El que llegó se reconecta en otro lugar del servidor:** son dos filas, la de la llegada y la nueva, porque dos lugares no se mezclan aunque el nombre sea igual.
- **Seguir a un piloto que llegó y dejó su lugar:** se lo sigue igual, porque su fila conserva el nombre.
- **Sala finalizada:** se ven a la vez el aviso de sala finalizada, que habla de los datos, y el de la carrera.
- **Sesión de tipo no soportado después de la carrera:** la sala conserva la última foto. El resultado se guarda cuando llega una sesión soportada que la reinicia o hay una nueva largada.
- **Piloto que se fue antes del cambio de sesión:** figura en el resultado mientras siga en la tabla como desconectado. Si otro ocupó su lugar o el servidor lo sacó de la lista, no figura, salvo que haya llegado (RF-12).
- **Llegada en boxes:** cuenta igual si el juego la informa.
- **Cambio de emisor después de la bandera:** se conserva el orden de llegada; los gaps entre llegadas de emisores distintos son `—`, porque sus relojes no se pueden comparar.
- **Reinicio del backend:** se pierden las llegadas y la sesión anterior, como todo lo demás (C4). Si el juego sigue informando que un auto terminó, vuelve a aparecer como llegada no vista.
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

El juego tiene los datos, pero no está probado cómo se comportan. Se responden con la prueba T-153, antes de programar nada que dependa de ellas; si algo falla, se corrige acá. Los campos nuevos del protocolo quedan cerrados recién con la T-154 (C6).

1. **¿`RaceFinished` funciona para todos los autos online, o solo para el propio?** De eso depende cómo se detecta la llegada. El plan propone usarlo y tiene una alternativa.
2. **¿En qué momento cambia?** Tiene que ser al cruzar la meta, junto con `vueltas` o hasta 2 s después. Si tarda más, hay que revisar RF-10 y RNF-1.
3. **¿Qué informa el tiempo restante** al agotarse, en una carrera por vueltas y en una práctica sin límite? Lo que se tiene que ver ya está en RF-3 y RF-4; falta saber cómo reconocer una sesión sin límite.
4. **¿El total de vueltas es 0** en una carrera por tiempo? De eso depende la definición de carrera por tiempo.
5. **Al pasar de sesión, ¿se borran primero las vueltas o cambia primero el tipo?** RF-21 cubre los dos casos; hay que confirmar que los 10 s alcanzan.

## Aclaraciones

Clarificación del 2026-12-26. Decidido por el usuario:

- «Carrera terminada» se muestra cuando no queda nadie sin llegar en la pista; los que están en boxes no cuentan (RF-8).
- Con la carrera terminada, quien no llegó va debajo de todos los que llegaron, aunque siga conectado (RF-9).
- Si el orden de llegada no se vio, la página lo avisa (RF-24).

El resto de los cambios precisa lo que ya decían el plan de esta rama y las specs 12 a 14.
