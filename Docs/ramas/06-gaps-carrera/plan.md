# Plan: Gaps e intervalos

**Rama:** `feature/gaps-carrera`  
**Depende de:** [03](../03-salas-plantel/), [05](../05-vueltas/)  
**Tareas:** T-56 a T-61  
**Cubre:** RF: RF-3 · otros: RB-14, RNF-3  
**Ver también:** [Spec general](../../../Spec%20Live%20timing%20para%20Assetto%20Corsa.md) · [Plan maestro](../../plan.md) · [Constitución](../../constitucion.md) · [Índice](../../task.md)

## Módulos

| Paquete | Clases | Responsabilidad | Cubre |
| --- | --- | --- | --- |
| `salas` | `CalculadorGaps` | Mini-sectores, cruces interpolados, gap, intervalo y doblados. | RB-14, RF-3 |

## Modelo de datos

Cada `Auto` guarda dos arreglos de 100 cruces (el último de cada borde y el de la vuelta anterior; cada uno con su número de vuelta y su instante), la muestra anterior (distancia y `ts`) y el último borde registrado. Los cruces se registran con cada `timing` aplicado. Los gaps se calculan al armar la foto (rama 7), sobre las filas del clasificador; en esta rama se prueban llamando al cálculo desde los tests.

## Decisiones justificadas

| # | Decisión | Por qué | Alternativa descartada | Cubre |
| --- | --- | --- | --- | --- |
| D10 | **Los gaps se calculan al armar la foto**, no en cada paquete. | Se calculan una sola vez cada 250 ms y no por cada `timing`. | Recalcular en cada paquete. Cuatro veces más trabajo para el mismo resultado visible. | RB-14 |
| D11 | **Mini-sectores en arreglos de 100 instantes** por auto. | Memoria fija y acceso directo por índice. | Mapas por sector. Más memoria y más objetos para el mismo dato. | RB-14, RNF-3 |

## Estrategia de tests

- Clase común, sin Spring. Los autos de prueba se arman con distancias y `ts` conocidos para saber el gap esperado.

### Reglas y sus tests (C9)

| Regla | Tests (nombres propuestos) |
| --- | --- |
| RB-14 | `gapEnCarreraPorMiniSectores`, `intervaloContraLaFilaAnterior`, `interpolaConElTsDeLaApp`, `retrocesoDelSplineNoRegistraCruces`, `saltoDeMasDeUnDecimoNoRegistraCruces`, `muestraSinDatoOBajaAisladaNoRegistraCruces`, `borrarLosCrucesDejaElGapSinDato`, `desconectadoYResultadoNegativoSinDato`, `doblado`, `antesDeLaLargadaGapsVacios`, `practicaYQualyUsanDiferenciaDeMejor`, `sinTipoConfirmadoNoHayGaps`, `retrocesoSobreLaLineaNoRegistraCruces`, `splineRedondeadoAUnoNoAdelantaUnaVuelta`, `splineQueCambiaAntesQueVueltasNoPierdeBordes`, `vueltasQueCambiaAntesQueSplineNoAdelantaUnaVuelta`, `borrarLosCrucesTambienBorraLosDeLaVueltaAnterior`, `unAutoDetenidoConservaElUltimoGap` |

Los instantes esperados en los tests admiten 1 ms de diferencia.

## Orden de trabajo

Las tareas están en [tasks.md](tasks.md), ordenadas por dependencia. Se hacen en ese orden.
