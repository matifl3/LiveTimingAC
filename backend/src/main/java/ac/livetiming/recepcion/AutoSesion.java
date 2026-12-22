package ac.livetiming.recepcion;

/** Un auto de un paquete {@code sesion}. Solo {@code i} es obligatorio; null es «sin dato». */
public record AutoSesion(int i, String piloto, String auto, String equipo) {
}
