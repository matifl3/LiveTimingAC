import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ResultadoAuto, ResultadoSesion } from './estado-sala';
import { CODIGO } from './pantalla-falsa';
import { ResultadoAnterior } from './resultado-anterior';

const URL = `/api/salas/${CODIGO}/anterior`;

const fila = (cambios: Partial<ResultadoAuto> = {}): ResultadoAuto => ({
  posicion: 1,
  piloto: 'Ana',
  auto: 'tcr',
  vueltas: 5,
  mejor: 82000,
  gapLider: null,
  vueltasDoblado: null,
  ...cambios,
});

const qualy = (cambios: Partial<ResultadoSesion> = {}): ResultadoSesion => ({
  numero: 1,
  pista: 'monza',
  layout: 'gp',
  tipo: 1,
  cierre: null,
  autos: [fila(), fila({ posicion: 2, piloto: 'Beto', auto: null, mejor: null, gapLider: 1234 })],
  ...cambios,
});

describe('resultado-anterior', () => {
  let fixture: ComponentFixture<ResultadoAnterior>;
  let rest: HttpTestingController;

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    rest = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ResultadoAnterior);
    fixture.componentRef.setInput('codigo', CODIGO);
    fixture.componentRef.setInput('numero', 1);
    fixture.detectChanges();
  });

  afterEach(() => vi.useRealTimers());

  const responder = (datos: ResultadoSesion | { estado: 'inactiva' }) => {
    rest.expectOne(URL).flush(datos);
    fixture.detectChanges();
  };
  const fallar = (status: number) => {
    rest.expectOne(URL).flush(null, { status, statusText: 'error' });
    fixture.detectChanges();
  };
  const dom = () => fixture.nativeElement as HTMLElement;
  const texto = (selector: string) =>
    [...dom().querySelectorAll(selector)].map((e) => e.textContent!.replace(/\s+/g, ' ').trim());
  const tocar = (selector: string) => {
    dom().querySelector<HTMLElement>(selector)!.click();
    fixture.detectChanges();
  };

  it('muestra la qualy tal como quedó', () => {
    responder(qualy());

    expect(texto('h2')).toEqual(['Sesión anterior: Qualy · monza · gp']);
    expect(texto('tbody tr:nth-child(1) td')).toEqual(['1', 'Ana', 'tcr', '5', '1:22.000', '—']);
    expect(texto('tbody tr:nth-child(2) td')).toEqual(['2', 'Beto', '—', '5', '—', '+1.2']);
    expect(texto('.cierre')).toEqual([]);
  });

  it('sin layout ni pista no deja separadores sueltos', () => {
    responder(qualy({ pista: null, layout: '' }));

    expect(texto('h2')).toEqual(['Sesión anterior: Qualy · —']);
  });

  it('en una carrera sin datos de llegada lo aclara, y un doblado muestra sus vueltas', () => {
    responder(qualy({ tipo: 2, cierre: 'sin_datos', autos: [fila({ vueltasDoblado: 2 })] }));

    expect(texto('.cierre')).toEqual(['sin datos de llegada']);
    expect(texto('tbody .gap')).toEqual(['+2 vueltas']);
  });

  it('si falla avisa y permite reintentar', () => {
    fallar(500);

    expect(texto('[role=alert]')).toEqual(['no se pudo cargar']);
    expect(dom().querySelector('table')).toBeNull();
    expect(dom().querySelector('.volver')).not.toBeNull();

    tocar('.reintentar');
    expect(texto('[role=alert]')).toEqual([]);
    responder(qualy());
    expect(texto('tbody .piloto')).toEqual(['Ana', 'Beto']);
  });

  it('si no responde en 10 s avisa', () => {
    vi.advanceTimersByTime(9_999);
    fixture.detectChanges();
    expect(texto('[role=alert]')).toEqual([]);

    vi.advanceTimersByTime(1);
    fixture.detectChanges();
    expect(texto('[role=alert]')).toEqual(['no se pudo cargar']);
  });

  it('una respuesta de sala inactiva también es no poder cargar', () => {
    responder({ estado: 'inactiva' });

    expect(texto('[role=alert]')).toEqual(['no se pudo cargar']);
  });

  it('si cambia el número pide el resultado nuevo, y si no, nada', () => {
    responder(qualy());
    fixture.detectChanges();
    rest.expectNone(URL);

    fixture.componentRef.setInput('numero', 2);
    fixture.detectChanges();
    responder(qualy({ numero: 2, pista: 'spa' }));

    expect(texto('h2')).toEqual(['Sesión anterior: Qualy · spa · gp']);
  });

  it('«Volver» avisa a la pantalla', () => {
    let volvio = 0;
    fixture.componentInstance.volver.subscribe(() => volvio++);

    tocar('.volver');

    expect(volvio).toBe(1);
  });
});
