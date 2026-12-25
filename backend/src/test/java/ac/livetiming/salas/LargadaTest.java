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

/** Si la sala vio la largada (rama 14, RF-3). */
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

	private static Auto auto(int i, int vueltas, Double vel) {
		return auto(i, vueltas, vel, true);
	}

	private static Auto auto(int i, int vueltas, Double vel, boolean conectado) {
		Auto auto = new Auto(i);
		auto.actualizar(new AutoSesion(i, "Piloto " + i, "tcr", null));
		auto.actualizar(new AutoTiming(i, 1, 1, vueltas, 0.5, 0.0, 0.0, vel, 0, 0, 0, false, conectado), 1,
				Instant.EPOCH);
		return auto;
	}
}
