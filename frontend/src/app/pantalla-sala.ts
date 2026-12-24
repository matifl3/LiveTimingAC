import { Component, computed, effect, inject, input, signal } from '@angular/core';

import { EstadoSala } from './estado-sala';
import { formatearGap, formatearTiempo } from './formatos';
import { MarcaVuelta } from './marcas-vuelta';
import { PanelPiloto } from './panel-piloto';
import { ServicioSala } from './servicio-sala';
import { TEXTOS } from './textos';

const CODIGO = /^[0-9a-f]{16}$/;

/** La única pantalla: la sala de `/s/{código}`. Cualquier otra URL llega sin un código válido. */
@Component({
  selector: 'app-pantalla-sala',
  imports: [MarcaVuelta, PanelPiloto],
  providers: [ServicioSala],
  templateUrl: './pantalla-sala.html',
  styleUrl: './pantalla-sala.css',
})
export class PantallaSala {
  readonly codigo = input<string>();
  protected readonly codigoValido = computed(() => CODIGO.test(this.codigo() ?? ''));
  protected readonly servicio = inject(ServicioSala);
  protected readonly textos = TEXTOS;
  protected readonly tiempo = formatearTiempo;
  protected readonly gap = formatearGap;

  /** La foto de una sala que existe; null mientras carga o con la sala inactiva. */
  protected readonly abierta = computed<EstadoSala | null>(() => {
    const foto = this.servicio.foto();
    return foto && foto.estado !== 'inactiva' ? foto : null;
  });

  protected readonly filas = computed(() =>
    [...(this.abierta()?.autos ?? [])].sort((a, b) => a.posicion - b.posicion),
  );

  /** El `i` del auto que se mira en el panel; null si está cerrado. */
  protected readonly abierto = signal<number | null>(null);
  protected readonly filaAbierta = computed(
    () => this.filas().find((fila) => fila.i === this.abierto()) ?? null,
  );

  constructor() {
    effect(() => {
      if (this.codigoValido()) {
        this.servicio.abrir(this.codigo()!);
      }
    });
  }

  protected estadoDeLaSala(sala: EstadoSala): string {
    if (sala.estado === 'sin_datos') {
      return TEXTOS.sinDatos(Math.floor((sala.sinDatosMs ?? 0) / 1000));
    }
    return sala.estado === 'activa' ? TEXTOS.activa : TEXTOS.finalizada;
  }
}
