import { TEXTOS } from './textos';

// Los tests corren en Node: se lee el disco sin sumar @types/node (C1).
const fs = (globalThis as any).process.getBuiltinModule('node:fs');

/** Lo que un usuario leería en una plantilla y está escrito a mano en ella. */
function textoEscrito(plantilla: string): string[] {
  const sinComentarios = plantilla.replace(/<!--[\s\S]*?-->/g, '');
  const atributos = [
    ...sinComentarios.matchAll(/\s(?:title|alt|placeholder|aria-label)="([^"]*)"/g),
  ];
  const literales = [...sinComentarios.matchAll(/\{\{([\s\S]*?)\}\}/g)].flatMap((m) => [
    ...m[1].matchAll(/'([^']*)'|"([^"]*)"|`([^`]*)`/g),
  ]);
  const sueltos = sinComentarios
    .replace(/\{\{[\s\S]*?\}\}/g, ' ')
    .replace(/<\/?[a-zA-Z][^\s/>]*(?:\s+[^\s=/>]+(?:="[^"]*"|='[^']*')?)*\s*\/?>/g, '\n')
    .replace(/@(?:else if|[a-z]+)\s*(?:\((?:[^()]|\((?:[^()]|\([^()]*\))*\))*\))?\s*\{/g, '\n')
    .split(/[\n{}]/);
  return [...sueltos, ...atributos.map((m) => m[1]), ...literales.map((m) => m[1] ?? m[2] ?? m[3])]
    .map((t) => t.trim())
    .filter((t) => /\p{L}/u.test(t));
}

describe('Textos', () => {
  it('tiene los textos de la spec, en español', () => {
    expect(TEXTOS.linkInvalido).toBe('link inválido');
    expect(TEXTOS.cargando).toBe('cargando');
    expect(TEXTOS.sinConexion).toBe('sin conexión, reintentando');
    expect(TEXTOS.salaLlena).toBe('sala llena');
    expect(TEXTOS.salaInactiva).toBe('sala no activa, esperando datos');
    expect(TEXTOS.sinPilotos).toBe('sin pilotos todavía');
    expect(TEXTOS.tipos).toEqual({ [-1]: '—', 0: 'Práctica', 1: 'Qualy', 2: 'Carrera' });
    expect(TEXTOS.estadosAuto).toEqual({
      en_pista: 'En pista',
      boxes: 'Boxes',
      desconectado: 'Desconectado',
    });
    expect(TEXTOS.sinDatos(4)).toBe('sin datos hace 4 s');
    expect(TEXTOS.vueltasDoblado(1)).toBe('+1 vuelta');
    expect(TEXTOS.vueltasDoblado(2)).toBe('+2 vueltas');
  });

  it('el detector de texto escrito encuentra lo que se ve y deja pasar lo demás', () => {
    expect(textoEscrito('<h1>Hola</h1>')).toEqual(['Hola']);
    expect(textoEscrito('<img alt="Logo">')).toEqual(['Logo']);
    expect(textoEscrito("<p>{{ activa ? 'Activa' : x }}</p>")).toEqual(['Activa']);
    expect(
      textoEscrito('@if (a.b() > 1) {<td [class.viejo]="x > 2">{{ t.piloto }}</td>} @else {—}'),
    ).toEqual([]);
    expect(textoEscrito('@for (a of autos(); track a.i) {<tr></tr>} @empty {<p>nada</p>}')).toEqual(
      ['nada'],
    );
  });

  it('ninguna plantilla tiene texto visible escrito', () => {
    const archivos: string[] = fs.readdirSync('src/app', { recursive: true });
    const plantillas = archivos.flatMap((archivo) => {
      const contenido = () => fs.readFileSync(`src/app/${archivo}`, 'utf-8') as string;
      if (archivo.endsWith('.html')) {
        return [{ archivo, plantilla: contenido() }];
      }
      if (!archivo.endsWith('.ts') || archivo.endsWith('.spec.ts')) {
        return [];
      }
      return [...contenido().matchAll(/template:\s*`([^`]*)`|template:\s*'([^']*)'/g)].map((m) => ({
        archivo,
        plantilla: m[1] ?? m[2],
      }));
    });

    expect(plantillas.length).toBeGreaterThan(0);
    for (const { archivo, plantilla } of plantillas) {
      expect(textoEscrito(plantilla), archivo).toEqual([]);
    }
  });
});
