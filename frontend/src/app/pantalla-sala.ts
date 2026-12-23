import { Component, computed, input } from '@angular/core';

import { TEXTOS } from './textos';

const CODIGO = /^[0-9a-f]{16}$/;

/** La única pantalla: la sala de `/s/{código}`. Cualquier otra URL llega sin un código válido. */
@Component({
  selector: 'app-pantalla-sala',
  template: `
    @if (codigoValido()) {
      <p>{{ textos.cargando }}</p>
    } @else {
      <p>{{ textos.linkInvalido }}</p>
    }
  `,
})
export class PantallaSala {
  readonly codigo = input<string>();
  protected readonly codigoValido = computed(() => CODIGO.test(this.codigo() ?? ''));
  protected readonly textos = TEXTOS;
}
