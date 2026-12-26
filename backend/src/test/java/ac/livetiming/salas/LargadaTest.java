package ac.livetiming.salas;

import static ac.livetiming.salas.Largada.DESCONOCIDA;
import static ac.livetiming.salas.Largada.EN_GRILLA;
import static ac.livetiming.salas.Largada.NO_VISTA;
import static ac.livetiming.salas.Largada.VISTA;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import ac.livetiming.recepcion.AutoSesion;
import ac.livetiming.recepcion.AutoTiming;

/** Si la sala vio la largada (rama 14, RF-3) y si se volvió a largar (rama 15, RF-15 y RF-16). */
class LargadaTest {

	@Test
	void conTodosDetenidosSinVueltasEstaEnLaGrillaYAlMoverseSeVio() {
		assertThat(Largada.paso(DESCONOCIDA, List.of(auto(0, 0, 0.0), auto(1, 0, 4.9)))).isEqualTo(EN_GRILLA);
		assertThat(Largada.paso(EN_GRILLA, List.of(auto(0, 0, 30.0), auto(1, 0, 0.0)))).isEqualTo(EN_GRILLA);
		assertThat(Largada.paso(EN_GRILLA, List.of(auto(0, 0, 30.1), auto(1, 0, 0.0)))).isEqualTo(VISTA);
		assertThat(Largada.paso(VISTA, List.of(auto(0, 1, 150.0), auto(1, 1, 0.0)))).isEqualTo(VISTA);
	}

	@Test
	void abiertaAMitadDeCarreraNoSeVio() {
		assertThat(Largada.paso(DESCONOCIDA, List.of(auto(0, 4, 0.0), auto(1, 4, 0.0)))).isEqualTo(NO_VISTA);
		assertThat(Largada.paso(DESCONOCIDA, List.of(auto(0, 0, 120.0), auto(1, 0, 0.0)))).isEqualTo(NO_VISTA);
		assertThat(Largada.paso(NO_VISTA, List.of(auto(0, 5, 120.0)))).isEqualTo(NO_VISTA);
	}

	@Test
	void conLaGrillaIncompletaTodaviaNoSeSabe() {
		Auto sinTiming = new Auto(1);
		sinTiming.actualizar(new AutoSesion(1, "Beto", "tcr", null));

		assertThat(Largada.paso(DESCONOCIDA, List.of(auto(0, 0, 0.0), sinTiming))).isEqualTo(DESCONOCIDA);
		assertThat(Largada.paso(DESCONOCIDA, List.of(auto(0, 0, 0.0), auto(1, 0, null)))).isEqualTo(DESCONOCIDA);
		assertThat(Largada.paso(DESCONOCIDA, List.of(auto(0, 0, 0.0), auto(1, 0, 20.0)))).isEqualTo(DESCONOCIDA);
		assertThat(Largada.paso(DESCONOCIDA, List.of())).isEqualTo(DESCONOCIDA);
	}

	@Test
	void unLugarSinPilotoOUnDesconectadoNoImpidenLaGrilla() {
		Auto vacio = new Auto(1);
		vacio.actualizar(new AutoSesion(1, "", "tcr", null));
		Auto ido = auto(2, 3, 100.0, false);

		assertThat(Largada.paso(DESCONOCIDA, List.of(auto(0, 0, 0.0), vacio, ido))).isEqualTo(EN_GRILLA);
	}

	@Test
	void alVolverALaGrillaSeVuelveALargar() {
		assertThat(Largada.paso(VISTA, List.of(auto(0, 0, 0.0), auto(1, 0, 0.0)))).isEqualTo(EN_GRILLA);
		assertThat(Largada.paso(NO_VISTA, List.of(auto(0, 0, 0.0), auto(1, 0, 0.0)))).isEqualTo(EN_GRILLA);
	}

	@Test
	void esNuevaLargadaSiTodosVuelvenALaGrilla() {
		Auto ana = auto(0, 5, 150.0);
		Auto beto = auto(1, 4, 150.0);
		assertThat(Largada.esNuevaLargada(List.of(ana, beto))).isFalse();

		bajar(ana, 0, 0.0);
		bajar(beto, 0, 0.0);

		assertThat(Largada.esNuevaLargada(List.of(ana, beto))).isTrue();
	}

	@Test
	void esNuevaLargadaSiATodosLesBajaronLasVueltasAunqueSeMuevan() {
		Auto ana = auto(0, 5, 150.0);
		Auto beto = auto(1, 4, 150.0);
		bajar(ana, 0, 80.0);
		bajar(beto, 1, 80.0);

		assertThat(Largada.esNuevaLargada(List.of(ana, beto))).isTrue();
	}

	@Test
	void laBajaDeUnSoloAutoNoEsNuevaLargada() {
		Auto ana = auto(0, 5, 150.0);
		Auto beto = auto(1, 4, 150.0);
		bajar(ana, 0, 0.0);

		assertThat(Largada.esNuevaLargada(List.of(ana, beto))).isFalse();

		// Ana ya corre otra vez: su baja vieja no se suma a la de Beto.
		ana.actualizar(timing(0, 1, 150.0, true), 10, Instant.EPOCH);
		bajar(beto, 0, 0.0);
		assertThat(Largada.esNuevaLargada(List.of(ana, beto))).isFalse();
	}

	@Test
	void unaBajaSinConfirmarNoEsNuevaLargada() {
		Auto ana = auto(0, 5, 150.0);
		ana.actualizar(timing(0, 0, 0.0, true), 2, Instant.EPOCH);

		assertThat(Largada.esNuevaLargada(List.of(ana))).isFalse();
	}

	@Test
	void siSoloQuedaQuienNuncaLargoNoEsNuevaLargada() {
		Auto ganadorQueSeFue = auto(0, 5, 0.0, false);

		assertThat(Largada.esNuevaLargada(List.of(ganadorQueSeFue, auto(1, 0, 0.0)))).isFalse();
		assertThat(Largada.esNuevaLargada(List.of())).isFalse();
	}

	@Test
	void quienNuncaLargoYLosDesconectadosNoImpidenLaNuevaLargada() {
		Auto ana = auto(0, 5, 150.0);
		bajar(ana, 0, 0.0);

		assertThat(Largada.esNuevaLargada(List.of(ana, auto(1, 0, 0.0), auto(2, 5, 0.0, false)))).isTrue();
	}

	@Test
	void otroPilotoEnElLugarNoHeredaLaBaja() {
		Auto lugar = auto(0, 5, 150.0);
		bajar(lugar, 0, 0.0);
		lugar.actualizar(new AutoSesion(0, "Otro", "tcr", null));

		assertThat(Largada.esNuevaLargada(List.of(lugar))).isFalse();
	}

	/** Dos timing seguidos con menos vueltas: así se confirma una baja (RB-13). */
	private static void bajar(Auto auto, int vueltas, Double vel) {
		auto.actualizar(timing(auto.i(), vueltas, vel, true), auto.ultimoTs() + 1, Instant.EPOCH);
		auto.actualizar(timing(auto.i(), vueltas, vel, true), auto.ultimoTs() + 1, Instant.EPOCH);
	}

	private static AutoTiming timing(int i, int vueltas, Double vel, boolean conectado) {
		return new AutoTiming(i, 1, 1, vueltas, 0.5, 0.0, 0.0, vel, 0, 0, 0, false, conectado);
	}

	private static Auto auto(int i, int vueltas, Double vel) {
		return auto(i, vueltas, vel, true);
	}

	private static Auto auto(int i, int vueltas, Double vel, boolean conectado) {
		Auto auto = new Auto(i);
		auto.actualizar(new AutoSesion(i, "Piloto " + i, "tcr", null));
		auto.actualizar(timing(i, vueltas, vel, conectado), 1, Instant.EPOCH);
		return auto;
	}
}
