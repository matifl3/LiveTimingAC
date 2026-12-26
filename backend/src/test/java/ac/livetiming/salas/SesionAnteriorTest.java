package ac.livetiming.salas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import ac.livetiming.publicacion.AutoEstado;
import ac.livetiming.publicacion.EstadoSala;
import ac.livetiming.publicacion.ResultadoSesion;

/** El resultado de la sesión anterior (RB-27). */
class SesionAnteriorTest {

	private static final int QUALY = 1;
	private static final int CARRERA = 2;
	private static final Instant INICIO = Instant.parse("2026-01-01T00:00:00Z");

	private final SesionAnterior anterior = new SesionAnterior();

	@Test
	void guardaLasFilasTalComoQuedaron() {
		anterior.enCadaTick(foto(QUALY, auto(0, 1, "Ana", 5, 90_000, EstadoAuto.EN_PISTA),
				auto(1, 2, "Beto", 3, 91_000, EstadoAuto.DESCONECTADO)), INICIO);

		anterior.archivar();

		ResultadoSesion resultado = anterior.guardada();
		assertThat(anterior.numero()).isEqualTo(1);
		assertThat(resultado.numero()).isEqualTo(1);
		assertThat(resultado.pista()).isEqualTo("monza");
		assertThat(resultado.layout()).isEqualTo("gp");
		assertThat(resultado.tipo()).isEqualTo(QUALY);
		assertThat(resultado.autos()).extracting(ResultadoSesion.Auto::posicion, ResultadoSesion.Auto::piloto,
				ResultadoSesion.Auto::auto, ResultadoSesion.Auto::vueltas, ResultadoSesion.Auto::mejor,
				ResultadoSesion.Auto::gapLider, ResultadoSesion.Auto::vueltasDoblado)
				.containsExactly(tuple(1, "Ana", "tcr", 5, 90_000, 700, 1), tuple(2, "Beto", "tcr", 3, 91_000, 700, 1));
	}

	@Test
	void enCarreraElCierreEsSinDatosYEnQualyNoHay() {
		anterior.enCadaTick(foto(QUALY, auto(5, 90_000)), INICIO);
		anterior.archivar();
		assertThat(anterior.guardada().cierre()).isNull();

		anterior.enCadaTick(foto(CARRERA, auto(5, 90_000)), INICIO);
		anterior.archivar();
		assertThat(anterior.guardada().cierre()).isEqualTo(ResultadoSesion.Cierre.SIN_DATOS);
		assertThat(anterior.numero()).isEqualTo(2);
	}

	@Test
	void unaSesionSinVueltasConservaLaAnterior() {
		anterior.archivar();
		assertThat(anterior.numero()).isZero();
		assertThat(anterior.guardada()).isNull();

		anterior.enCadaTick(foto(QUALY, auto(1, null)), INICIO);
		anterior.archivar();
		anterior.enCadaTick(foto(CARRERA, auto(0, null)), INICIO);
		anterior.archivar();

		assertThat(anterior.numero()).isEqualTo(1);
		assertThat(anterior.guardada().tipo()).as("una vuelta sin tiempo también cuenta").isEqualTo(QUALY);
	}

	@Test
	void siSeBorranLasVueltasAntesDelAvisoValeLoDeAntesHasta10Segundos() {
		assertThat(vueltasGuardadasTrasBorrar(auto(0, 90_000), 9_999)).isEqualTo(5);
		assertThat(vueltasGuardadasTrasBorrar(auto(1, 90_000), 10_000)).isEqualTo(1);
	}

	@Test
	void siSeBorranLosTiemposAntesDelAvisoValeLoDeAntesHasta10Segundos() {
		assertThat(mejorGuardadaTrasBorrar(9_999)).isEqualTo(90_000);
		assertThat(mejorGuardadaTrasBorrar(10_000)).isNull();
	}

	@Test
	void unaBajaQueSeRecuperaNoCuentaParaElPlazoSiguiente() {
		anterior.enCadaTick(foto(CARRERA, auto(5, 90_000)), INICIO);
		anterior.enCadaTick(foto(CARRERA, auto(4, 90_000)), INICIO);
		anterior.enCadaTick(foto(CARRERA, auto(6, 90_000)), INICIO.plusSeconds(5));
		anterior.enCadaTick(foto(CARRERA, auto(1, 90_000)), INICIO.plusSeconds(11));
		anterior.archivar();

		assertThat(anterior.guardada().autos().getFirst().vueltas()).isEqualTo(6);
	}

	@Test
	void otroPilotoConMenosVueltasEnElLugarNoEsUnaBaja() {
		anterior.enCadaTick(foto(CARRERA, auto(0, 1, "Ana", 5, 90_000, EstadoAuto.EN_PISTA)), INICIO);
		anterior.enCadaTick(foto(CARRERA, auto(0, 1, "Beto", 1, null, EstadoAuto.EN_PISTA)), INICIO);
		anterior.archivar();

		assertThat(anterior.guardada().autos()).extracting(ResultadoSesion.Auto::piloto).containsExactly("Beto");
	}

	@Test
	void despuesDeArchivarEmpiezaDeCero() {
		anterior.enCadaTick(foto(QUALY, auto(5, 90_000)), INICIO);
		anterior.archivar();
		anterior.archivar();
		assertThat(anterior.numero()).isEqualTo(1);

		// Las vueltas de la sesión nueva son menos, y no por eso se espera.
		anterior.enCadaTick(foto(CARRERA, auto(1, null)), INICIO);
		anterior.archivar();
		assertThat(anterior.guardada().tipo()).isEqualTo(CARRERA);
	}

	@Test
	void laBajaDeUnoSoloNoFrenaElResultadoDeLosDemas() {
		anterior.enCadaTick(dos(5, 90_000, 4, EstadoAuto.EN_PISTA), INICIO);
		anterior.enCadaTick(dos(5, 90_000, 0, EstadoAuto.BOXES), INICIO);
		anterior.enCadaTick(dos(6, 88_000, 0, EstadoAuto.BOXES), INICIO.plusSeconds(3));
		anterior.archivar();

		assertThat(anterior.guardada().autos()).extracting(ResultadoSesion.Auto::vueltas).containsExactly(6, 0);
		assertThat(anterior.guardada().autos().getFirst().mejor()).isEqualTo(88_000);
	}

	@Test
	void elBorradoQueLlegaEnPartesTambienValeLoDeAntes() {
		anterior.enCadaTick(dos(5, 90_000, 4, EstadoAuto.EN_PISTA), INICIO);
		anterior.enCadaTick(dos(5, 90_000, 0, EstadoAuto.EN_PISTA), INICIO);
		anterior.enCadaTick(dos(0, null, 0, EstadoAuto.EN_PISTA), INICIO.plusMillis(1_999));
		anterior.enCadaTick(dos(0, null, 0, EstadoAuto.EN_PISTA), INICIO.plusSeconds(9));
		anterior.archivar();

		assertThat(anterior.guardada().autos()).extracting(ResultadoSesion.Auto::vueltas).containsExactly(5, 4);
	}

	@Test
	void unaBajaSueltaAnteriorNoGastaElPlazoDelBorrado() {
		anterior.enCadaTick(dos(5, 90_000, 4, EstadoAuto.EN_PISTA), INICIO);
		anterior.enCadaTick(dos(5, 90_000, 0, EstadoAuto.BOXES), INICIO);
		anterior.enCadaTick(dos(5, 90_000, 0, EstadoAuto.BOXES), INICIO.plusSeconds(2));
		anterior.enCadaTick(dos(0, null, 0, EstadoAuto.BOXES), INICIO.plusSeconds(8));
		anterior.enCadaTick(dos(0, null, 0, EstadoAuto.BOXES), INICIO.plusSeconds(12));
		anterior.archivar();

		assertThat(anterior.guardada().autos().getFirst().vueltas()).isEqualTo(5);
	}

	@Test
	void unDesconectadoQueConservaSusVueltasNoHaceSueltaLaBaja() {
		anterior.enCadaTick(dos(5, 90_000, 4, EstadoAuto.DESCONECTADO), INICIO);
		anterior.enCadaTick(dos(0, null, 4, EstadoAuto.DESCONECTADO), INICIO);
		anterior.enCadaTick(dos(0, null, 4, EstadoAuto.DESCONECTADO), INICIO.plusSeconds(9));
		anterior.archivar();

		assertThat(anterior.guardada().autos()).extracting(ResultadoSesion.Auto::vueltas).containsExactly(5, 4);
	}

	/** Ana con lo que se pide y Beto con sus vueltas, sin tiempo. */
	private static EstadoSala dos(int vueltasAna, Integer mejorAna, int vueltasBeto, EstadoAuto beto) {
		return foto(QUALY, auto(0, 1, "Ana", vueltasAna, mejorAna, EstadoAuto.EN_PISTA),
				auto(1, 2, "Beto", vueltasBeto, null, beto));
	}

	private Integer vueltasGuardadasTrasBorrar(AutoEstado despues, long ms) {
		return trasBorrar(despues, ms).vueltas();
	}

	private Integer mejorGuardadaTrasBorrar(long ms) {
		return trasBorrar(auto(5, null), ms).mejor();
	}

	private static ResultadoSesion.Auto trasBorrar(AutoEstado despues, long ms) {
		SesionAnterior anterior = new SesionAnterior();
		anterior.enCadaTick(foto(QUALY, auto(5, 90_000)), INICIO);
		anterior.enCadaTick(foto(QUALY, despues), INICIO);
		anterior.enCadaTick(foto(QUALY, despues), INICIO.plus(Duration.ofMillis(ms)));
		anterior.archivar();
		return anterior.guardada().autos().getFirst();
	}

	private static EstadoSala foto(int tipo, AutoEstado... autos) {
		return new EstadoSala("0123456789abcdef", EstadoSala.Estado.ACTIVA, null, "monza", "gp", tipo, 0, false, 0,
				List.of(autos));
	}

	private static AutoEstado auto(Integer vueltas, Integer mejor) {
		return auto(0, 1, "Ana", vueltas, mejor, EstadoAuto.EN_PISTA);
	}

	private static AutoEstado auto(int i, int posicion, String piloto, Integer vueltas, Integer mejor,
			EstadoAuto estado) {
		return new AutoEstado(i, posicion, piloto, "tcr", vueltas, mejor, mejor, 700, 300, 1, estado, false, false,
				false, null, 0, null, null, null, null, null, false, null);
	}
}
