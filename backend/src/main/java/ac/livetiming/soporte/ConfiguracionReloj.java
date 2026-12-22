package ac.livetiming.soporte;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Único origen del tiempo del backend (principio 11). Ninguna clase pide la hora al sistema por su cuenta:
 * todas reciben este {@link Clock}, y los tests lo reemplazan
 * por un reloj que se adelanta a mano.
 */
@Configuration
public class ConfiguracionReloj {

	@Bean
	public Clock reloj() {
		return Clock.systemUTC();
	}
}
