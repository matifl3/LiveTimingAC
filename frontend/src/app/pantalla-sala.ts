import { Component, computed, effect, inject, input } from '@angular/core';

import { ServicioSala } from './servicio-sala';
import { TEXTOS } from './textos';

const CODIGO = /^[0-9a-f]{16}$/;

/** La única pantalla: la sala de `/s/{código}`. Cualquier otra URL llega sin un código válido. */
@Component({
  selector: 'app-pantalla-sala',
  providers: [ServicioSala],
  template: `
    @if (!codigoValido() || sala.problema() === 'link_invalido') {
      <p>{{ textos.linkInvalido }}</p>
    } @else if (sala.problema() === 'sin_conexion') {
      <p>{{ textos.sinConexion }}</p>
    } @else if (!sala.foto()) {
      <p>{{ textos.cargando }}</p>
    }
  `,
})
export class PantallaSala {
  readonly codigo = input<string>();
  protected readonly codigoValido = computed(() => CODIGO.test(this.codigo() ?? ''));
  protected readonly sala = inject(ServicioSala);
  protected readonly textos = TEXTOS;

  constructor() {
    effect(() => {
      if (this.codigoValido()) {
        this.sala.abrir(this.codigo()!);
      }
    });
  }
}
