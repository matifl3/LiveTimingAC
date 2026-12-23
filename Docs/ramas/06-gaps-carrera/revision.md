# Rama 06: hallazgos de la revisión de código

`/code-review max` del 2026-12-22 sobre `feature/gaps-carrera` (commit `3666652`). **Resueltos: 1, 2, 4, 5, 6, 7, 8 y 9. Queda el 3.**

La revisión se hizo solo leyendo código: no se corrió el build ni los tests, así que los escenarios de falla no están reproducidos. Los gaps todavía no se ven en pantalla porque `CalculadorGaps.calcular` recién se llama en la rama 07. Los números de línea son los del commit revisado.

## Importantes

Todos en `backend/src/main/java/ac/livetiming/salas/CalculadorGaps.java`.

### 1. Retroceso sobre la línea (línea 130) · arreglado

El salto de casi una vuelta se rechaza para los cruces, pero igual queda como muestra. El avance siguiente anota un borde una vuelta adelante y `ultimoBorde` bloquea los reales.

- **Falla:** en la vuelta 5, con spline 0,005 → 0,995 → 0,985 → 0,995, se anota el borde 599 como vuelta 5. Al volver a cruzar se ignoran los bordes 501 a 599: el gap queda null toda la vuelta, el que viene 1 s atrás ve unos 90 s y, si el auto va primero, los de atrás muestran «+1 vuelta». Rompe RB-14.
- **Arreglo:** tratar ese salto como retroceso (no adoptarlo como muestra) y sumar un test sobre la línea.
- **Supuesto sin probar:** AC no baja `vueltas` al cruzar la línea hacia atrás.

### 2. `vueltas` y `spline` desfasados (línea 129) · arreglado, sin probar en AC

La distancia es `vueltas + spline`, sin chequeo de coherencia.

- **Falla:** si AC no actualiza los dos juntos en la línea, aparecen «+1 vuelta» falsos en autos que están a segundos y, con 1 % de desfase o más, solo se registran unos 2 bordes por vuelta.
- **Arreglo:** medir el desfase dentro de AC y descartar la muestra que salta casi una vuelta.

### 3. Pausa en carrera offline (línea 119)

`ts` sale de `time.monotonic()` (`LiveTiming.py:134`), que sigue corriendo en pausa, y nada borra los cruces.

- **Falla:** con una pausa de 60 s, un auto que está a 2 s muestra 62 s hasta llegar a bordes que el líder cruzó después de reanudar.
- **Arreglo, a decidir:** que la app no cuente en `ts` el tiempo en `status` 3 (toca la app y el protocolo, hay que acordarlo), o que el backend detecte la pausa y borre los cruces.

### 4. Spline 1.0 en la largada (línea 129) · arreglado

Un spline de 0,99995 o más llega redondeado a 1.0. Con `vueltas` 0 se anota el borde 100 como vuelta 1 con la hora de la largada, y el cruce real se saltea.

- **Falla:** al terminar la vuelta 1, un auto que está a 1 s ve por un instante un intervalo de unos 101 s. No pasa si AC suma vuelta al cruzar desde la grilla (sin probar).
- **Arreglo:** topear el spline redondeado en `UNA_VUELTA - 1`.

## Anterior a esta rama

### 5. Grilla del simulador (`AppPython/tests/fake_ac/ac.py:53`) · arreglado

El auto 0 arranca justo sobre la línea y es el único que no suma vuelta al largar (líneas 95-99).

- **Falla:** con `correr_app.py --tipo 2`, los gaps salen null o el auto 0 figura «+1 vuelta».
- **Arreglo:** largar la grilla en `-(i + 1) * 9.0`.

## Menores

### 6. Aserciones que no pueden fallar (`CalculadorGapsTest.java:236` y `:264`) · arreglado

`completaronUnaVuelta` cambiado a `||`, o el filtro de desconectados aplicado solo en carrera, dejan todos los tests en verde.

- **Arreglo:** un caso con un auto de 1 vuelta y otro de 0 separados más de una vuelta, y un desconectado más lento que el resto (por ejemplo 91000).

### 7. Cláusulas de RB-14 sin test (`CalculadorGaps.java:116`) · arreglado

Sin test: la comparación de vuelta de la referencia, `muestra = null` en `borrarCruces`, los null-checks de `mejor` y el truncado de `vueltasDoblado`.

- **Arreglo:** probar una referencia con cruces solo de otras vueltas, un cambio de emisor, un auto sin timing o con `mejor` null y un doblado a 1,6 vueltas.

### 8. La rama 07 no planifica llamar a `calcular` (`spec.md:23` de esta rama) · anotado como T-65b

T-62 a T-74 no lo incluyen, así que la foto puede salir con `gapLider`, `intervalo` y `vueltasDoblado` siempre en null y los tests pasar igual.

- **Arreglo:** sumar a la rama 07 una tarea con un test de que la foto de carrera lleva los gaps.

### 9. `.idea/` en stage · sin nada en stage al revisarlo

En la máquina donde se revisó quedaron cinco archivos de `.idea/` en stage, sin commitear, con `misc.xml` en JDK 25.

- **Arreglo:** `git restore --staged .idea`. Si se quieren versionar, commit aparte.

## Cómo seguir

1. ~~Arreglar 1, 4, 6 y 7~~ (hecho).
2. Probar en AC lo que condiciona 1, 2 y 4, con una carrera y `python tests/listener.py --completo` desde `AppPython/`.
3. Decidir el arreglo de 3 y anotar 8 en la rama 07.
4. Validar la rama (`/sdd-validate 06-gaps-carrera`) y abrir el PR a `developer`.
