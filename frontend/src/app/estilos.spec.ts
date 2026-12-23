// Los tests corren en Node: se lee el disco sin sumar @types/node (C1).
const fs = (globalThis as any).process.getBuiltinModule('node:fs');

/**
 * jsdom no calcula el diseño: se comprueba que las reglas estén escritas. El efecto se mide a mano en
 * un navegador.
 */
describe('pantalla-sala: estilos', () => {
  const css: string = fs
    .readFileSync('src/app/pantalla-sala.css', 'utf-8')
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .replace(/\s+/g, ' ');
  const celular = '@media (width < 600px)';
  const intermedio = '@media (600px <= width < 1000px)';
  const base = css.slice(0, css.indexOf('@media'));
  const enCelular = css.slice(css.indexOf(celular), css.indexOf(intermedio));
  const enIntermedio = css.slice(css.indexOf(intermedio));

  it('los rangos de ancho no dejan huecos para anchos fraccionarios', () => {
    expect(css.match(/@media[^{]*/g)!.map((m) => m.trim())).toEqual([celular, intermedio]);
  });

  it('con sin conexión las filas viejas y desconectadas se siguen distinguiendo', () => {
    expect(base).toContain('.atenuada .viejo, .atenuada .desconectado { color: inherit; }');
    expect(base).toContain('.atenuada .desconectado { background: #f5f5f5; }');
  });

  it('un layout largo se parte', () => {
    expect(base).toContain('h1, .layout { overflow-wrap: anywhere; }');
  });

  it('en escritorio los nombres tienen un tope relativo al ancho', () => {
    expect(base).toContain('max-width: min(14rem, 18vw);');
  });

  it('en celular los nombres usan todo el lugar de su celda', () => {
    expect(enCelular).toContain('.piloto, .auto { max-width: none; }');
  });

  it('entre 600 y 999 px los nombres se cortan antes', () => {
    expect(enIntermedio).toContain('.piloto, .auto { max-width: 9vw; }');
  });
});
