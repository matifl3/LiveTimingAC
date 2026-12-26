import { Component, computed, effect, inject, input, signal } from '@angular/core';

import { BarraPista } from './barra-pista';
import { BarraSeguimiento } from './barra-seguimiento';
import { AutoEstado, EstadoSala } from './estado-sala';
import { formatearCambio, formatearGap, formatearTiempo } from './formatos';
import { MarcaVuelta } from './marcas-vuelta';
import { Descarga } from './descarga';
import { FeedEventos } from './feed-eventos';
import { PanelPiloto } from './panel-piloto';
import { ResultadoAnterior } from './resultado-anterior';
import { leerLugar } from './seguimiento';
import { ServicioSeguimiento } from './servicio-seguimiento';
import { ServicioSala } from './servicio-sala';
import { TEXTOS } from './textos';

const CODIGO = /^[0-9a-f]{16}$/;

/** La única pantalla: la sala de `/s/{código}`. Cualquier otra URL llega sin un código válido. */
@Component({
  selector: 'app-pantalla-sala',
  imports: [
    BarraPista,
    BarraSeguimiento,
    Descarga,
    FeedEventos,
    MarcaVuelta,
    PanelPiloto,
    ResultadoAnterior,
  ],
  providers: [ServicioSala, ServicioSeguimiento],
  templateUrl: './pantalla-sala.html',
  styleUrl: './pantalla-sala.css',
})
export class PantallaSala {
  readonly codigo = input<string>();
  /** El de `?piloto=N`, tal como viene en la dirección. */
  readonly piloto = input<string | string[]>();
  protected readonly codigoValido = computed(() => CODIGO.test(this.codigo() ?? ''));
  protected readonly servicio = inject(ServicioSala);
  protected readonly seguimiento = inject(ServicioSeguimiento);
  protected readonly textos = TEXTOS;
  protected readonly tiempo = formatearTiempo;
  protected readonly gap = formatearGap;
  protected readonly cambio = formatearCambio;

  /** La foto de una sala que existe; null mientras carga o con la sala inactiva. */
  protected readonly abierta = computed<EstadoSala | null>(() => {
    const foto = this.servicio.foto();
    return foto && foto.estado !== 'inactiva' ? foto : null;
  });

  protected readonly filas = computed(() =>
    [...(this.abierta()?.autos ?? [])].sort((a, b) => a.posicion - b.posicion),
  );

  protected readonly lugarSeguido = computed(
    () => this.filas().find((fila) => this.esSeguido(fila))?.i ?? null,
  );

  /** Lo que se mira en el panel y cómo estaba la sala al abrirlo; null si está cerrado. */
  private readonly abierto = signal<{ i: number; piloto: string; reinicios: number } | null>(null);

  /** La fila del panel; null si está cerrado o lo que se abrió ya no es lo mismo. */
  protected readonly filaAbierta = computed(() => {
    const abierto = this.abierto();
    const sala = this.abierta();
    if (!abierto || !sala || this.servicio.problema() === 'sala_llena') {
      return null;
    }
    const fila = this.filas().find((fila) => fila.i === abierto.i);
    return sala.reinicios === abierto.reinicios && fila?.piloto === abierto.piloto ? fila : null;
  });

  /** El feed ocupa el lugar del panel: hay uno solo abierto (RF-22). */
  protected readonly eventos = signal(false);

  /** Si en el lugar de la tabla se ve la sesión anterior (rama 15). */
  protected readonly viendoAnterior = signal(false);

  constructor() {
    effect(() => {
      if (!this.abierta() || this.servicio.problema() === 'sala_llena') {
        this.eventos.set(false);
      }
      if (!this.abierta()?.anterior || this.servicio.problema() === 'sala_llena') {
        this.viendoAnterior.set(false);
      }
    });
    // Lo que se cerró solo queda cerrado, aunque la sala vuelva a verse como antes.
    effect(() => {
      if (!this.filaAbierta()) {
        this.abierto.set(null);
      }
    });
    effect(() => this.seguimiento.lugar.set(leerLugar(this.piloto())));
    effect(() => {
      if (this.codigoValido()) {
        this.servicio.abrir(this.codigo()!);
      }
    });
  }

  protected esSeguido(fila: AutoEstado): boolean {
    const seguido = this.seguimiento.seguido();
    return seguido?.i === fila.i && seguido.piloto === fila.piloto;
  }

  protected verEventos(): void {
    this.cerrar();
    this.eventos.set(true);
  }

  protected verAnterior(): void {
    this.cerrar();
    this.eventos.set(false);
    this.viendoAnterior.set(true);
  }

  protected abrir(fila: AutoEstado): void {
    this.eventos.set(false);
    this.abierto.set({ i: fila.i, piloto: fila.piloto, reinicios: this.abierta()!.reinicios });
  }

  protected cerrar(): void {
    this.abierto.set(null);
  }

  protected estadoDeLaSala(sala: EstadoSala): string {
    if (sala.estado === 'sin_datos') {
      return TEXTOS.sinDatos(Math.floor((sala.sinDatosMs ?? 0) / 1000));
    }
    return sala.estado === 'activa' ? TEXTOS.activa : TEXTOS.finalizada;
  }
}
