import { Component, computed, input } from '@angular/core';

/** Cada marca tiene color y símbolo, para no depender solo del color (RF-7). Contraste 4,5:1 o más. */
const MARCAS = {
  global: { color: '#7b1fa2', simbolo: '◆' },
  personal: { color: '#1b5e20', simbolo: '▲' },
};

@Component({
  selector: 'app-marca-vuelta',
  // Un solo <ng-content>: con dos, Angular pone el contenido solo en el último.
  template: `
    <span [class.marca]="estilo()" [style.color]="estilo()?.color">
      @if (estilo(); as estilo) {
        {{ estilo.simbolo }}
      }
      <ng-content />
    </span>
  `,
  styles: '.marca { font-weight: 600; white-space: nowrap; }',
})
export class MarcaVuelta {
  readonly marca = input<keyof typeof MARCAS | null>(null);
  protected readonly estilo = computed(() => {
    const marca = this.marca();
    return marca ? MARCAS[marca] : null;
  });
}
