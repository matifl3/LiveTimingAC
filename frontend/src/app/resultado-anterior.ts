import { HttpClient } from '@angular/common/http';
import { Component, DestroyRef, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { Subscription, timeout } from 'rxjs';

import { ResultadoSesion } from './estado-sala';
import { formatearGap, formatearTiempo } from './formatos';
import { TEXTOS } from './textos';

/** Un pedido que no responde en este tiempo se da por perdido. */
const ESPERA_MAXIMA_MS = 10_000;

/** El resultado de la sesión anterior, en el lugar de la tabla (rama 15). */
@Component({
  selector: 'app-resultado-anterior',
  templateUrl: './resultado-anterior.html',
  styleUrl: './resultado-anterior.css',
})
export class ResultadoAnterior {
  readonly codigo = input.required<string>();
  /** El de la foto: cuando cambia, hay otro resultado. */
  readonly numero = input.required<number>();
  readonly volver = output<void>();

  private readonly http = inject(HttpClient);
  private pedido?: Subscription;

  protected readonly textos = TEXTOS;
  protected readonly tiempo = formatearTiempo;
  protected readonly gap = formatearGap;
  protected readonly resultado = signal<ResultadoSesion | null>(null);
  protected readonly fallo = signal(false);

  protected readonly titulo = computed(() => {
    const resultado = this.resultado();
    if (!resultado) {
      return TEXTOS.anterior.titulo;
    }
    const partes = [TEXTOS.tipos[resultado.tipo], resultado.pista || TEXTOS.sinDato, resultado.layout];
    return `${TEXTOS.anterior.titulo}: ${partes.filter(Boolean).join(' · ')}`;
  });

  constructor() {
    effect(() => {
      this.codigo();
      this.numero();
      untracked(() => this.pedir());
    });
    inject(DestroyRef).onDestroy(() => this.pedido?.unsubscribe());
  }

  protected pedir(): void {
    this.pedido?.unsubscribe();
    this.fallo.set(false);
    this.pedido = this.http
      .get<ResultadoSesion | { estado: 'inactiva' }>(`/api/salas/${this.codigo()}/anterior`)
      .pipe(timeout(ESPERA_MAXIMA_MS))
      .subscribe({
        next: (respuesta) => ('estado' in respuesta ? this.fallar() : this.resultado.set(respuesta)),
        error: () => this.fallar(),
      });
  }

  /** Lo que se veía era de otra sesión: no se deja. */
  private fallar(): void {
    this.resultado.set(null);
    this.fallo.set(true);
  }
}
