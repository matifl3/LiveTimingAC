import { Component, computed, inject, input } from '@angular/core';

import { EstadoSala } from './estado-sala';
import { formatearGap } from './formatos';
import { vecinos } from './seguimiento';
import { ServicioSeguimiento } from './servicio-seguimiento';
import { describir, Lado } from './tendencia';
import { TEXTOS } from './textos';

const CARRERA = 2;

/** Arriba de la tabla: a quién se sigue, sus vecinos en carrera y el aviso de que se dejó de seguir. */
@Component({
  selector: 'app-barra-seguimiento',
  templateUrl: './barra-seguimiento.html',
  styleUrl: './barra-seguimiento.css',
})
export class BarraSeguimiento {
  readonly sala = input.required<EstadoSala>();
  protected readonly seguimiento = inject(ServicioSeguimiento);
  protected readonly textos = TEXTOS;

  /** El nombre del seguido; null mientras se espera que aparezca en su lugar. */
  protected readonly nombre = computed(() => {
    const seguido = this.seguimiento.seguido();
    const esta = this.sala().autos.some((auto) => auto.i === seguido?.i && auto.piloto);
    return esta ? seguido!.piloto : null;
  });

  protected readonly renglones = computed(() => {
    const seguido = this.seguimiento.seguido();
    if (!seguido || this.sala().tipo !== CARRERA) {
      return [];
    }
    const actuales = vecinos(this.sala().autos, seguido.i);
    const tendencia = this.seguimiento.tendencia();
    return (['adelante', 'atras'] as Lado[]).flatMap((lado) => {
      const vecino = actuales[lado];
      return vecino
        ? [
            {
              lado,
              piloto: vecino.fila.piloto,
              intervalo: formatearGap(vecino.intervalo),
              tendencia: describir(lado, tendencia[lado]?.cambio ?? null),
            },
          ]
        : [];
    });
  });
}
