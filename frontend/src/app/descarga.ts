import { HttpClient } from '@angular/common/http';
import { Component, DestroyRef, InjectionToken, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { timeout } from 'rxjs';

import { armarCsv, armarJson, nombreArchivo } from './exportar';
import { TEXTOS } from './textos';
import { RespuestaVueltas } from './vueltas-sala';

/** Si el archivo completo no está en este tiempo, la descarga falló (RF-26). */
const ESPERA_MAXIMA_MS = 10_000;

/** Entrega un archivo al navegador; los tests lo reemplazan. */
export const GUARDAR_ARCHIVO = new InjectionToken('GUARDAR_ARCHIVO', {
  providedIn: 'root',
  factory: () => (nombre: string, contenido: string, tipo: string) => {
    const enlace = document.createElement('a');
    enlace.href = URL.createObjectURL(new Blob([contenido], { type: tipo }));
    enlace.download = nombre;
    enlace.click();
    // Soltarlo en el acto puede cortar la descarga en algunos navegadores.
    setTimeout(() => URL.revokeObjectURL(enlace.href), 1_000);
  },
});

const FORMATOS = {
  csv: { armar: armarCsv, tipo: 'text/csv;charset=utf-8' },
  json: { armar: armarJson, tipo: 'application/json' },
};

/** Los botones para bajar las vueltas de todos los autos. El archivo se arma en el navegador. */
@Component({
  selector: 'app-descarga',
  templateUrl: './descarga.html',
  styleUrl: './descarga.css',
})
export class Descarga {
  private readonly http = inject(HttpClient);
  private readonly guardar = inject(GUARDAR_ARCHIVO);
  private readonly destroyRef = inject(DestroyRef);

  readonly codigo = input.required<string>();

  protected readonly textos = TEXTOS;
  protected readonly bajando = signal(false);
  protected readonly fallo = signal(false);

  protected bajar(formato: 'csv' | 'json'): void {
    this.bajando.set(true);
    this.fallo.set(false);
    this.http
      .get<RespuestaVueltas>(`/api/salas/${this.codigo()}/vueltas`)
      .pipe(timeout(ESPERA_MAXIMA_MS), takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (respuesta) => {
          this.bajando.set(false);
          // La sala dejó de estar activa: no hay nada que guardar.
          if ('estado' in respuesta) {
            this.fallo.set(true);
            return;
          }
          const hoy = new Date();
          const { armar, tipo } = FORMATOS[formato];
          this.guardar(nombreArchivo(respuesta, hoy, formato), armar(respuesta, hoy), tipo);
        },
        error: () => {
          this.bajando.set(false);
          this.fallo.set(true);
        },
      });
  }
}
