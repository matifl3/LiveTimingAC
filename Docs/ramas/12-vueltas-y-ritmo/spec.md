# Spec 12 — Vueltas y ritmo

Estado: aprobada

Primera rama de la V2 (ver el [índice](../../task.md)). La [spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) sigue mandando: lo que esta spec le agrega se vuelca ahí al aprobarla.

## Contexto y objetivo

La tabla del MVP muestra la última y la mejor vuelta de cada piloto. Con eso el ingeniero no puede saber qué ritmo lleva cada uno ni cómo viene evolucionando. El backend ya guarda el historial de vueltas, pero nadie lo puede ver, y se pierde cuando la sala se borra.

El objetivo es que quien abre el link compare ritmos, revise las vueltas de un piloto y se las pueda llevar antes de que la sala desaparezca.

## Usuarios

- **Ingeniero o espectador:** sigue la sesión y compara pilotos.
- **Piloto:** después de correr, revisa sus vueltas y las descarga.

## Historias de usuario

- HU-1. Como ingeniero, quiero ver el ritmo de cada piloto en la tabla para saber quién viene más rápido ahora.
- HU-2. Como ingeniero, quiero ver las vueltas de un piloto sin perder de vista la tabla para revisar cómo evolucionó.
- HU-3. Como ingeniero, quiero comparar en un gráfico a dos pilotos para saber si el mío gana o pierde frente al otro.
- HU-4. Como piloto, quiero descargar las vueltas guardadas de la sesión para analizarlas después.

## Definiciones

- **Historial:** las vueltas registradas de un auto, según la regla «Vueltas» de la spec general (hasta 200; puede haber vueltas sin tiempo).
- **Vuelta con boxes:** una vuelta en la que el auto se informó en boxes al menos una vez mientras la recorría. Incluye la de entrada y la de salida. Cuenta lo que el sistema vio: sin ningún dato de boxes, la vuelta es sin boxes. El paso por boxes es de la vuelta que se estaba recorriendo, aunque su tiempo llegue después.
- **Mediana de referencia:** la mediana de los tiempos de las vueltas del historial del piloto que tienen tiempo y no son con boxes. Con una cantidad par, el promedio de las dos del medio.
- **Vuelta lenta:** la que supera el 107 % de la mediana de referencia. Una de exactamente el 107 % no es lenta.
- **Vuelta que cuenta:** la que tiene tiempo, no es con boxes y no es lenta. Las vueltas salteadas no tienen tiempo, así que no cuentan.
- **Ritmo:** el promedio de las últimas 5 vueltas que cuentan, o de todas las que haya si son menos de 5. No tiene límite de antigüedad.

## Requisitos funcionales

### Columna de ritmo

- RF-1: EL SISTEMA muestra en la tabla una columna «Ritmo» con el ritmo de cada piloto, con el formato `m:ss.mmm`, redondeado al milisegundo.
- RF-2: SI un piloto no tiene ninguna vuelta que cuente, ENTONCES EL SISTEMA muestra `—`.
- RF-3: CUANDO cambia el historial de un piloto (una vuelta nueva, una vieja borrada por el tope de 200 o un borrado), EL SISTEMA recalcula la mediana de referencia, qué vueltas cuentan y el ritmo.

### Panel de detalle

- RF-4: CUANDO el usuario toca la fila de un piloto, EL SISTEMA abre un panel con su nombre, su auto, la mediana de referencia, su lista de vueltas y el gráfico.
- RF-5: MIENTRAS la pantalla tiene 1000 px de ancho o más, EL SISTEMA muestra el panel al costado de la tabla, sin taparla; por debajo, a pantalla completa.
- RF-6: EL SISTEMA permite cerrar el panel y tiene un solo panel abierto a la vez. Con el panel al costado, tocar otra fila cambia de piloto; a pantalla completa, primero se cierra.
- RF-7: EL SISTEMA muestra la lista de vueltas de la más nueva a la más vieja, con número, tiempo (o `—`), una marca si fue con boxes y otra si no cuenta para el ritmo.
- RF-8: MIENTRAS el panel está abierto, EL SISTEMA agrega las vueltas nuevas sin que el usuario haga nada.
- RF-9: SI el piloto abierto no tiene vueltas, también porque se borró su historial, ENTONCES EL SISTEMA muestra «sin vueltas todavía» y deja el panel abierto.
- RF-10: CUANDO la sala se reinicia, cambia el piloto del auto abierto, la sala pasa a inactiva o se muestra «sala llena», EL SISTEMA cierra el panel.
- RF-11: MIENTRAS no hay conexión, EL SISTEMA conserva lo que muestra el panel.

### Gráfico de ritmo

- RF-12: EL SISTEMA grafica el tiempo de las vueltas que cuentan contra su número de vuelta, y corta la línea donde falta una.
- RF-13: CUANDO el usuario elige otro piloto de la tabla, cualquiera salvo el abierto, EL SISTEMA lo grafica sobre el primero, por número de vuelta.
- RF-14: EL SISTEMA distingue las dos series por algo más que el color y muestra el nombre de cada una.
- RF-15: CUANDO el usuario toca el gráfico o pasa el mouse, EL SISTEMA muestra el número y el tiempo del punto más cercano.
- RF-16: SI no hay ninguna vuelta que cuente, ENTONCES EL SISTEMA muestra «sin vueltas para graficar». Con una sola, muestra el punto.
- RF-17: EL SISTEMA muestra las vueltas de un historial completo (200) comprimidas en el ancho disponible, sin scroll.
- RF-18: SI el piloto comparado deja de estar en la tabla, cambia en su auto o se borra su historial, ENTONCES EL SISTEMA quita la comparación.

### Exportar

- RF-19: MIENTRAS la sala existe (activa, sin datos o finalizada), EL SISTEMA ofrece descargar en CSV o en JSON las vueltas guardadas de todos los autos que tienen nombre e historial, incluidos los desconectados.
- RF-20: EL SISTEMA avisa junto al botón de descarga que las vueltas se borran al cambiar de sesión.
- RF-21: EL SISTEMA incluye en el archivo la pista, el layout, el tipo de sesión y la fecha y hora de la descarga según el navegador, con su zona horaria, y, por cada vuelta, piloto, auto, número, tiempo en milisegundos, si fue con boxes y si cuenta para el ritmo. Un tiempo sin dato queda vacío en CSV y `null` en JSON.
- RF-22: EL SISTEMA ordena las filas por piloto y número de vuelta, y arma el nombre del archivo con la pista, el tipo de sesión y la fecha.
- RF-23: EL SISTEMA genera el CSV separado por punto y coma, con los separadores, comillas y saltos de línea escapados, de modo que Excel en español muestre bien las columnas y los acentos.
- RF-24: SI un nombre de piloto, de auto, de pista o de layout puede tomarse como fórmula (empieza con `=`, `+`, `-` o `@`, aun con espacios delante), ENTONCES la celda del CSV lo muestra tal cual, sin calcularlo.
- RF-25: SI no hay ninguna vuelta, ENTONCES EL SISTEMA descarga el archivo solo con los datos de cabecera y los títulos.
- RF-26: SI el archivo completo no está en 10 s, por cualquier motivo, ENTONCES EL SISTEMA avisa que la descarga falló y permite reintentar, sin perder la tabla en pantalla.

### Acceso

- RF-27: EL SISTEMA muestra vueltas y permite exportarlas a cualquiera que tenga el link, también si abrió la página a mitad de la sesión.

## Requisitos no funcionales

- RNF-1: Una vuelta nueva se ve en el ritmo y en el panel abierto en menos de 1 s desde que aparece en la columna «Última».
- RNF-2: A 360, 600, 1000 y 1280 px de ancho, la tabla con la columna nueva y el panel no tienen scroll horizontal.
- RNF-3: Con hasta 20 aperturas del panel y 2 descargas por minuto en una pestaña, la tabla no deja de actualizarse por los límites de pedidos.
- RNF-4: La clave de la sala, la IP del emisor y el PIN no aparecen en lo que se muestra ni en lo que se descarga.
- RNF-5: Los textos nuevos están en español y salen del mismo lugar que los demás.
- RNF-6: No cambian la app de Python ni el protocolo UDP, y no se suman librerías: el gráfico se dibuja con lo que hay.

## Casos límite

- **App abierta a mitad de sesión:** el historial empieza en la primera vuelta que el sistema vio; los números de vuelta son los del juego.
- **Reinicio del backend, sala borrada o cambio de sesión:** el historial se pierde y no se recupera. Se acepta.
- **Más de 200 vueltas:** se muestran y exportan las últimas 200.
- **Piloto desconectado:** conserva ritmo, vueltas y aparece en la descarga.
- **Todas las vueltas con boxes:** no hay mediana de referencia, el ritmo es `—` y no hay nada que graficar.
- **Una vuelta recortada, muy corta:** apenas mueve la mediana; sí entra en el ritmo.
- **Cambio de condiciones (lluvia):** el ritmo puede quedar en vueltas viejas hasta que la mediana se acomode. La lista muestra cuáles cuentan.
- **Dos pilotos con el mismo nombre:** son autos distintos y no se mezclan.
- **Largada parada:** la primera vuelta cuenta salvo que sea lenta.
- **Sala finalizada:** ritmo, panel y descarga siguen disponibles hasta que la sala se borre.
- **Teclado:** elegir puntos del gráfico con teclado no se contempla.

## Fuera de alcance

- Sectores y validez de vueltas (cortes de pista).
- Comparar más de dos pilotos.
- Una dirección propia para el panel o para un piloto.
- Exportar la tabla de posiciones, los gaps o un solo piloto.
- Guardar vueltas de sesiones anteriores a un reinicio de sala (es de la rama 15).
- Seguir a un piloto, eventos y avisos (rama 13).

## Criterios de finalización

- Cada regla nueva del backend tiene su test (C9). El resto de los RF y RNF tiene un test o una comprobación a mano anotada.
- Lo nuevo tiene su fila en «Reglas del backend» de la spec general y en el plan maestro (C3).
- Los tests del backend y del frontend pasan (C12).
- Probado en Chrome, a 360 px y en escritorio, con el simulador.
- Una sesión real en AC donde el ritmo y la marca de boxes coincidan con lo que hizo el piloto.
- La spec general refleja lo nuevo.

## Dudas abiertas

Ninguna.
