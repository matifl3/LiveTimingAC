package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import ac.livetiming.recepcion.AutoTiming;

/** Cruces y gaps (RB-14), a través del auto que recibe cada paquete. */
class CalculadorGapsTest {

	private static final int PRACTICA = 0;
	private static final int QUALY = 1;
	private static final int CARRERA = 2;

	private final Auto auto = new Auto(0);

	// ---------- T-56 ----------

	@Test
	void interpolaConElTsDeLaApp() {
		timing(auto, 0, 0.0150, 1000);
		assertThat(auto.cruces()).as("la primera muestra no cruza nada").containsOnlyNulls();

		timing(auto, 0, 0.0350, 1200);

		assertThat(auto.cruces()[1]).isNull();
		assertThat(auto.cruces()[2]).isEqualTo(new Cruce(0, 1050));
		assertThat(auto.cruces()[3]).isEqualTo(new Cruce(0, 1150));
		assertThat(auto.cruces()[4]).isNull();
	}

	@Test
	void elBordeCeroLlevaLaVueltaNuevaYSeConservaLaAnterior() {
		timing(auto, 0, 0.9950, 2000);
		timing(auto, 1, 0.0050, 2100);
		assertThat(auto.cruces()[0]).isEqualTo(new Cruce(1, 2050));
		assertThat(auto.crucesAnteriores()[0]).isNull();

		Auto otro = new Auto(1);
		timing(otro, 1, 0.9950, 3000);
		timing(otro, 2, 0.0000, 3100);
		assertThat(otro.cruces()[0]).as("una muestra justo en el borde lo cruza").isEqualTo(new Cruce(2, 3100));
		timing(otro, 2, 0.0100, 3200);
		assertThat(otro.cruces()[0]).as("y no lo cruza otra vez").isEqualTo(new Cruce(2, 3100));
		assertThat(otro.cruces()[1]).isEqualTo(new Cruce(2, 3200));
		assertThat(otro.crucesAnteriores()[0]).isNull();
	}

	@Test
	void guardaElCruceDeLaVueltaAnterior() {
		// Poco más de una vuelta, de a 0,05: dos pasadas por el borde 0.
		for (int paso = 0; paso <= 22; paso++) {
			int diezmilesimas = 9750 + paso * 500;
			timing(auto, diezmilesimas / 10_000, (diezmilesimas % 10_000) / 10_000.0, paso * 100L);
		}

		assertThat(auto.cruces()[0]).isEqualTo(new Cruce(2, 2050));
		assertThat(auto.crucesAnteriores()[0]).isEqualTo(new Cruce(1, 50));
	}

	@Test
	void unaMuestraSinSplineOSinVueltasNoRompeNada() {
		timing(auto, null, 0.0150, 1000);
		timing(auto, 0, null, 1100);

		assertThat(auto.cruces()).containsOnlyNulls();
	}

	// ---------- T-57 ----------

	@Test
	void retrocesoDelSplineNoRegistraCruces() {
		timing(auto, 0, 0.2000, 1000);
		timing(auto, 0, 0.2500, 1500);
		timing(auto, 0, 0.2200, 2000);
		assertThat(auto.cruces()[23]).as("marcha atrás").isEqualTo(new Cruce(0, 1300));

		timing(auto, 0, 0.2700, 2500);

		assertThat(auto.cruces()[23]).as("repasar no registra").isEqualTo(new Cruce(0, 1300));
		assertThat(auto.cruces()[25]).isEqualTo(new Cruce(0, 1500));
		assertThat(auto.cruces()[26]).isEqualTo(new Cruce(0, 2400));
		assertThat(auto.crucesAnteriores()).containsOnlyNulls();
	}

	@Test
	void retrocesoSobreLaLineaNoRegistraCruces() {
		timing(auto, 5, 0.0050, 1000);
		timing(auto, 5, 0.9950, 1500);
		timing(auto, 5, 0.9850, 2000);
		timing(auto, 5, 0.9950, 2500);
		assertThat(auto.cruces()).as("detrás de la línea, vueltas no baja").containsOnlyNulls();

		timing(auto, 5, 0.0050, 3000);
		timing(auto, 5, 0.0150, 3500);

		assertThat(auto.cruces()[1]).as("los bordes reales se siguen registrando").isNotNull()
				.extracting(Cruce::vuelta).isEqualTo(5);
	}

	@Test
	void splineQueCambiaAntesQueVueltasNoPierdeBordes() {
		timing(auto, 5, 0.9900, 1000);
		timing(auto, 5, 0.0050, 1100);
		assertThat(auto.muestra().distancia()).as("no retrocede una vuelta").isEqualTo(59_900);

		timing(auto, 6, 0.0150, 1200);

		assertThat(auto.cruces()[0]).isNotNull().extracting(Cruce::vuelta).isEqualTo(6);
		assertThat(auto.cruces()[1]).isNotNull().extracting(Cruce::vuelta).isEqualTo(6);
	}

	@Test
	void vueltasQueCambiaAntesQueSplineNoAdelantaUnaVuelta() {
		timing(auto, 5, 0.9900, 1000);
		timing(auto, 6, 0.9990, 1100);
		assertThat(auto.muestra().distancia()).as("no avanza una vuelta").isEqualTo(59_900);

		timing(auto, 6, 0.0050, 1200);

		assertThat(auto.cruces()[0]).isNotNull().extracting(Cruce::vuelta).isEqualTo(6);
	}

	@Test
	void splineRedondeadoAUnoNoAdelantaUnaVuelta() {
		timing(auto, 0, 0.9800, 1000);
		timing(auto, 0, 1.0, 1100);
		assertThat(auto.cruces()[0]).as("todavía no cruzó la línea").isNull();

		timing(auto, 1, 0.0100, 1300);

		assertThat(auto.cruces()[0]).isNotNull().extracting(Cruce::vuelta).isEqualTo(1);
		assertThat(auto.cruces()[0].instante()).as("cruce real, no el del redondeo").isGreaterThan(1100);
	}

	@Test
	void trasReiniciarElSeguimientoNoSeInterpolaDesdeLaMuestraVieja() {
		timing(auto, 3, 0.1000, 1000);
		auto.reiniciarSeguimiento();

		timing(auto, 3, 0.1500, 1500);

		assertThat(auto.cruces()).containsOnlyNulls();
	}

	@Test
	void saltoDeMasDeUnDecimoNoRegistraCruces() {
		timing(auto, 0, 0.1000, 1000);
		timing(auto, 0, 0.2000, 1500);
		assertThat(auto.cruces()[20]).as("un décimo justo sí registra").isEqualTo(new Cruce(0, 1500));

		timing(auto, 0, 0.3001, 2000);
		assertThat(auto.cruces()[30]).isNull();
		timing(auto, 0, 0.3200, 2500);
		assertThat(auto.cruces()[31]).as("se sigue desde la muestra nueva").isNotNull();

		// Un valor absurdo no puede recorrer millones de bordes.
		timing(auto, Integer.MAX_VALUE, 0.5000, 3000);
		assertThat(auto.cruces()[50]).isNull();
	}

	@Test
	void muestraSinDatoOBajaAisladaNoRegistraCruces() {
		timing(auto, 3, 0.1000, 1000);
		timing(auto, 3, null, 1100);
		timing(auto, null, 0.9000, 1200);
		timing(auto, 0, 0.5000, 1300);
		assertThat(auto.cruces()).containsOnlyNulls();

		timing(auto, 3, 0.1500, 1500);

		assertThat(auto.cruces()[15]).as("interpola desde la última muestra buena").isEqualTo(new Cruce(3, 1500));
		assertThat(auto.cruces()[11]).isEqualTo(new Cruce(3, 1100));
	}

	@Test
	void trasUnaBajaConfirmadaSeVuelveARegistrar() {
		timing(auto, 3, 0.1000, 1000);
		timing(auto, 3, 0.1500, 1500);
		timing(auto, 0, 0.0000, 2000);
		timing(auto, 0, 0.0100, 2100);
		assertThat(auto.cruces()).containsOnlyNulls();

		timing(auto, 0, 0.0200, 2200);

		assertThat(auto.cruces()[2]).isEqualTo(new Cruce(0, 2200));
	}

	// ---------- T-58 ----------

	@Test
	void gapEnCarreraPorMiniSectores() {
		Auto lider = new Auto(0);
		Auto segundo = new Auto(1);
		recorrer(lider, 20, 0);
		recorrer(segundo, 4, 500);

		assertThat(gaps(lider, segundo)).containsExactly(new Gap(null, null, null), new Gap(500, 500, null));

		// Un líder que ya pasó otra vez por ese punto: se compara la misma vuelta.
		Auto puntero = new Auto(2);
		recorrer(puntero, 24, 0);
		timing(segundo, 1, 0.2049, 3549);
		assertThat(gaps(puntero, segundo).get(1).gapLider()).isEqualTo(500);
	}

	@Test
	void intervaloContraLaFilaAnterior() {
		Auto lider = new Auto(0);
		Auto segundo = new Auto(1);
		Auto tercero = new Auto(2);
		recorrer(lider, 10, 0);
		recorrer(segundo, 8, 500);
		recorrer(tercero, 6, 800);

		assertThat(gaps(lider, segundo, tercero)).containsExactly(new Gap(null, null, null), new Gap(500, 500, null),
				new Gap(800, 300, null));
	}

	@Test
	void desconectadoYResultadoNegativoSinDato() {
		Auto lider = new Auto(0);
		Auto segundo = new Auto(1);
		recorrer(lider, 8, 0);
		recorrer(segundo, 8, 500);

		assertThat(gaps(segundo, lider).get(1)).as("el orden contradice a los cruces").isEqualTo(new Gap(null, null, null));
		List<Fila> filas = List.of(new Fila(lider, 1, "a", EstadoAuto.EN_PISTA),
				new Fila(segundo, 2, "b", EstadoAuto.DESCONECTADO));
		assertThat(CalculadorGaps.calcular(filas, CARRERA).get(1)).isEqualTo(new Gap(null, null, null));
	}

	@Test
	void borrarLosCrucesDejaElGapSinDato() {
		Auto lider = new Auto(0);
		Auto segundo = new Auto(1);
		Auto tercero = new Auto(2);
		recorrer(lider, 10, 0);
		recorrer(segundo, 8, 500);
		recorrer(tercero, 6, 800);

		segundo.borrarCruces();

		assertThat(gaps(lider, segundo, tercero)).containsExactly(new Gap(null, null, null), new Gap(null, null, null),
				new Gap(800, null, null));
	}

	@Test
	void borrarLosCrucesTambienBorraLosDeLaVueltaAnterior() {
		recorrer(auto, 24, 0);
		assertThat(auto.crucesAnteriores()[1]).as("ya dio más de una vuelta").isNotNull();

		auto.borrarCruces();

		assertThat(auto.cruces()).containsOnlyNulls();
		assertThat(auto.crucesAnteriores()).containsOnlyNulls();
	}

	@Test
	void unAutoDetenidoConservaElUltimoGap() {
		Auto lider = new Auto(0);
		Auto segundo = new Auto(1);
		recorrer(lider, 8, 0);
		recorrer(segundo, 4, 500);

		timing(segundo, 1, 0.2000, 9000);
		timing(lider, 1, 0.4500, 9000);

		assertThat(gaps(lider, segundo).get(1)).isEqualTo(new Gap(500, 500, null));
	}

	// ---------- T-59 ----------

	@Test
	void doblado() {
		Auto lider = new Auto(0);
		Auto segundo = new Auto(1);
		Auto tercero = new Auto(2);
		recorrer(lider, 44, 0);
		recorrer(segundo, 20, 500);
		recorrer(tercero, 4, 800);

		assertThat(gaps(lider, segundo, tercero)).containsExactly(new Gap(null, null, null), new Gap(null, null, 1),
				new Gap(null, 300, 2));
	}

	@Test
	void dobladoDesdeUnaVueltaJusta() {
		Auto lider = new Auto(0);
		Auto casi = new Auto(1);
		Auto justo = new Auto(2);
		recorrer(lider, 24, 0);
		recorrer(casi, 5, 500);
		recorrer(justo, 4, 800);

		assertThat(gaps(lider, casi).get(1).vueltasDoblado()).as("a 0,95 de vuelta").isNull();
		assertThat(gaps(lider, justo).get(1)).isEqualTo(new Gap(null, null, 1));
	}

	// ---------- T-60 ----------

	@Test
	void antesDeLaLargadaGapsVacios() {
		Auto lider = new Auto(0);
		Auto segundo = new Auto(1);
		recorrerDesde(lider, 0, 12, 0);
		recorrerDesde(segundo, 0, 8, 500);
		assertThat(gaps(lider, segundo).get(1)).as("los dos en la primera vuelta").isEqualTo(new Gap(null, null, null));

		// En la grilla, detrás de la línea, parece ir adelante por casi una vuelta.
		Auto enGrilla = new Auto(2);
		timing(enGrilla, 0, 0.9800, 1000);
		Auto puntero = new Auto(3);
		recorrer(puntero, 4, 0);
		assertThat(gaps(puntero, enGrilla).get(1)).isEqualTo(new Gap(null, null, null));
		assertThat(gaps(enGrilla, puntero).get(1)).as("la referencia no completó la vuelta")
				.isEqualTo(new Gap(null, null, null));
	}

	@Test
	void sinDobladoSiUnoSoloCompletoUnaVuelta() {
		Auto lider = new Auto(0);
		recorrer(lider, 24, 0);
		Auto rezagado = new Auto(1);
		timing(rezagado, 0, 0.5000, 1000);

		assertThat(gaps(lider, rezagado).get(1)).as("a 1,7 vueltas").isEqualTo(new Gap(null, null, null));
	}

	@Test
	void dobladoTruncaLasVueltas() {
		Auto lider = new Auto(0);
		Auto segundo = new Auto(1);
		recorrer(lider, 36, 0);
		recorrer(segundo, 4, 500);

		assertThat(gaps(lider, segundo).get(1).vueltasDoblado()).as("a 1,6 vueltas").isEqualTo(1);
	}

	@Test
	void crucesDeOtraVueltaNoSirvenDeReferencia() {
		Auto lider = new Auto(0);
		Auto segundo = new Auto(1);
		// Cruza el borde 25 en las vueltas 0 y 1: tiene cruce actual y anterior, ninguno de la 2.
		recorrerDesde(lider, 0, 42, 0);
		// Un hueco largo: el líder no registra los bordes de la vuelta 2 que el otro sí cruza.
		timing(lider, 2, 0.4000, 23_000);
		recorrer(segundo, 25, 500);

		assertThat(gaps(lider, segundo).get(1)).isEqualTo(new Gap(null, null, null));
	}

	// ---------- T-61 ----------

	@Test
	void practicaYQualyUsanDiferenciaDeMejor() {
		Auto primero = conMejor(0, 90_000);
		Auto segundo = conMejor(1, 90_400);
		Auto tercero = conMejor(2, 91_000);
		Auto sinVuelta = conMejor(3, 0);
		Auto despues = conMejor(4, 92_000);
		List<Fila> filas = filas(primero, segundo, tercero, sinVuelta, despues);

		for (int tipo : new int[] { PRACTICA, QUALY }) {
			assertThat(CalculadorGaps.calcular(filas, tipo)).containsExactly(new Gap(null, null, null),
					new Gap(400, 400, null), new Gap(1000, 600, null), new Gap(null, null, null),
					new Gap(2000, null, null));
		}
	}

	@Test
	void practicaSinDatoConDesconectadosOResultadoNegativo() {
		Auto primero = conMejor(0, 90_000);
		Auto masRapido = conMejor(1, 89_000);
		List<Fila> desconectado = List.of(new Fila(primero, 1, "a", EstadoAuto.EN_PISTA),
				new Fila(masRapido, 2, "b", EstadoAuto.DESCONECTADO));

		assertThat(CalculadorGaps.calcular(desconectado, PRACTICA).get(1)).isEqualTo(new Gap(null, null, null));
		List<Fila> masLento = List.of(new Fila(primero, 1, "a", EstadoAuto.EN_PISTA),
				new Fila(conMejor(3, 91_000), 2, "b", EstadoAuto.DESCONECTADO));
		assertThat(CalculadorGaps.calcular(masLento, PRACTICA).get(1)).isEqualTo(new Gap(null, null, null));
		assertThat(CalculadorGaps.calcular(filas(primero, masRapido), PRACTICA).get(1))
				.isEqualTo(new Gap(null, null, null));
		assertThat(CalculadorGaps.calcular(filas(conMejor(2, 0), primero), PRACTICA).get(1))
				.as("el primero sin mejor").isEqualTo(new Gap(null, null, null));
	}

	@Test
	void practicaSinDatoSiFaltaElTimingOElMejor() {
		Auto primero = conMejor(0, 90_000);

		for (Auto sinDato : List.of(new Auto(1), conMejor(2, null))) {
			assertThat(CalculadorGaps.calcular(filas(primero, sinDato), PRACTICA).get(1))
					.isEqualTo(new Gap(null, null, null));
			assertThat(CalculadorGaps.calcular(filas(sinDato, primero), PRACTICA).get(1))
					.isEqualTo(new Gap(null, null, null));
		}
	}

	@Test
	void sinTipoConfirmadoNoHayGaps() {
		Auto lider = new Auto(0);
		Auto segundo = new Auto(1);
		recorrer(lider, 44, 0);
		recorrer(segundo, 4, 500);

		assertThat(CalculadorGaps.calcular(filas(lider, segundo), -1)).containsExactly(new Gap(null, null, null),
				new Gap(null, null, null));
	}

	// ---------- ayudas ----------

	/** Desde el inicio de la vuelta 1, de a 0,05 de vuelta cada 500 ms, arrancando {@code atraso} ms tarde. */
	private static void recorrer(Auto auto, int pasos, long atraso) {
		recorrerDesde(auto, 10_000, pasos, atraso);
	}

	private static void recorrerDesde(Auto auto, int inicio, int pasos, long atraso) {
		for (int paso = 0; paso <= pasos; paso++) {
			int diezmilesimas = inicio + paso * 500;
			timing(auto, diezmilesimas / 10_000, (diezmilesimas % 10_000) / 10_000.0, 1000 + atraso + paso * 500L);
		}
	}

	private static List<Gap> gaps(Auto... enOrden) {
		return CalculadorGaps.calcular(filas(enOrden), CARRERA);
	}

	private static List<Fila> filas(Auto... enOrden) {
		List<Fila> filas = new ArrayList<>();
		for (Auto a : enOrden) {
			filas.add(new Fila(a, filas.size() + 1, "p" + a.i(), EstadoAuto.EN_PISTA));
		}
		return filas;
	}

	private static Auto conMejor(int i, Integer mejor) {
		Auto auto = new Auto(i);
		auto.actualizar(new AutoTiming(i, 1, 1, 0, 0.5, 0.0, 0.0, 100.0, 1000, 0, mejor, false, true), 1,
				Instant.EPOCH);
		return auto;
	}

	private static void timing(Auto auto, Integer vueltas, Double spline, long ts) {
		auto.actualizar(new AutoTiming(auto.i(), 1, 1, vueltas, spline, 0.0, 0.0, 100.0, 1000, 0, 0, false, true), ts,
				Instant.EPOCH);
	}
}
