import { Component, computed, effect, inject, output, signal } from '@angular/core';

import { Evento, visibles } from './eventos';
import { ServicioSeguimiento } from './servicio-seguimiento';
import { TEXTOS } from './textos';

const conDos = (n: number) => String(n).padStart(2, '0');

/** Lo que fue pasando en la sala desde que se abrió la página. */
@Component({
  selector: 'app-feed-eventos',
  templateUrl: './feed-eventos.html',
  // Ocupa el mismo lugar que el panel del piloto y se dispone igual.
  styleUrls: ['./panel-piloto.css', './feed-eventos.css'],
})
export class FeedEventos {
  readonly cerrar = output<void>();

  private readonly seguimiento = inject(ServicioSeguimiento);
  protected readonly textos = TEXTOS;
  protected readonly seguido = computed(() => {
    const seguido = this.seguimiento.seguido();
    return seguido?.piloto ? seguido : null;
  });
  protected readonly solo = signal(false);
  protected readonly eventos = computed(() =>
    visibles(this.seguimiento.registro(), this.solo() ? this.seguido() : null),
  );

  constructor() {
    effect(() => {
      if (!this.seguido()) {
        this.solo.set(false);
      }
    });
  }

  protected esDelSeguido(evento: Evento): boolean {
    const seguido = this.seguido();
    return seguido?.i === evento.i && seguido.piloto === evento.piloto;
  }

  protected hora(ms: number): string {
    const fecha = new Date(ms);
    return [fecha.getHours(), fecha.getMinutes(), fecha.getSeconds()].map(conDos).join(':');
  }
}
