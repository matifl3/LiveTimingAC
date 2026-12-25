import { DestroyRef, Injectable, effect, inject, signal, untracked } from '@angular/core';
import { Router } from '@angular/router';

import { AutoEstado, EstadoSala } from './estado-sala';
import { detectar, proximoVencimiento, Registro, SIN_EVENTOS, sinBase } from './eventos';
import { actualizarSeguido, Seguido } from './seguimiento';
import { ServicioSala } from './servicio-sala';
import { medir, SIN_TENDENCIA, Tendencia } from './tendencia';

/** A quién se sigue, su tendencia y el feed de la sala que se está mirando (rama 13). */
@Injectable()
export class ServicioSeguimiento {
  private readonly sala = inject(ServicioSala);
  private readonly router = inject(Router);

  /** El de `?piloto=N`. */
  readonly lugar = signal<number | null>(null);
  readonly seguido = signal<Seguido | null>(null);
  /** El nombre que se dejó de seguir porque en su lugar hay otro (RF-8). */
  readonly aviso = signal<string | null>(null);
  readonly tendencia = signal<Tendencia>(SIN_TENDENCIA);
  readonly registro = signal<Registro>(SIN_EVENTOS);

  /** La foto que había al empezar la última interrupción: no sirve de base (RF-24). */
  private vieja: unknown;
  private interrumpido = false;
  private reinicios: number | null = null;
  private espera?: ReturnType<typeof setTimeout>;

  constructor() {
    effect(() => {
      this.sala.foto();
      this.sala.problema();
      this.lugar();
      untracked(() => this.actualizar());
    });
    inject(DestroyRef).onDestroy(() => clearTimeout(this.espera));
  }

  seguir(fila: AutoEstado): void {
    this.aviso.set(null);
    this.seguido.set({ i: fila.i, piloto: fila.piloto });
    this.lugar.set(fila.i);
    this.navegar(fila.i);
  }

  dejar(): void {
    this.lugar.set(null);
    this.seguido.set(null);
    this.tendencia.set(SIN_TENDENCIA);
    this.navegar(null);
  }

  cerrarAviso(): void {
    this.aviso.set(null);
  }

  private navegar(piloto: number | null): void {
    const direccion = this.router.parseUrl(this.router.url);
    const { piloto: _, ...resto } = direccion.queryParams;
    direccion.queryParams = piloto === null ? resto : { ...resto, piloto };
    void this.router.navigateByUrl(direccion, { replaceUrl: true });
  }

  private actualizar(): void {
    const foto = this.sala.foto();
    const problema = this.sala.problema();
    const abierta = foto && foto.estado !== 'inactiva' ? foto : null;
    this.seguirLugar(abierta);

    const cortada = problema === 'sin_conexion' || problema === 'sala_llena';
    if (cortada || abierta?.estado !== 'activa') {
      this.interrumpir();
      return;
    }
    this.interrumpido = false;
    if (abierta === this.vieja) {
      return;
    }
    if (this.reinicios !== null && abierta.reinicios !== this.reinicios) {
      this.registro.set(SIN_EVENTOS);
      this.tendencia.set(SIN_TENDENCIA);
    }
    this.reinicios = abierta.reinicios;
    this.anotar(abierta);
    const seguido = this.seguido();
    this.tendencia.set(seguido ? medir(this.tendencia(), abierta, seguido.i) : SIN_TENDENCIA);
  }

  private seguirLugar(abierta: EstadoSala | null): void {
    const { seguido, perdido } = actualizarSeguido(this.seguido(), this.lugar(), abierta?.autos ?? []);
    if (perdido !== null) {
      this.aviso.set(perdido);
      this.dejar();
      return;
    }
    this.seguido.set(seguido);
    if (seguido) {
      this.aviso.set(null);
    }
  }

  private interrumpir(): void {
    const foto = this.sala.foto();
    // La que llegue mientras dura es nueva: esa sí sirve.
    if (!this.interrumpido) {
      this.vieja = foto;
      this.interrumpido = true;
    }
    clearTimeout(this.espera);
    this.tendencia.set(SIN_TENDENCIA);
    // Sin sala, la que venga es otra: el feed empieza de cero (RF-25).
    if (foto?.estado === 'inactiva') {
      this.reinicios = null;
      this.registro.set(SIN_EVENTOS);
    } else {
      this.registro.set(sinBase(this.registro()));
    }
  }

  private anotar(foto: EstadoSala): void {
    clearTimeout(this.espera);
    this.registro.set(detectar(this.registro(), foto.autos, Date.now()));
    const vence = proximoVencimiento(this.registro());
    // STOMP publica solo si algo cambió: el cambio de posición no puede depender de otra foto.
    if (vence !== null) {
      this.espera = setTimeout(() => this.anotar(foto), vence - Date.now());
    }
  }
}
