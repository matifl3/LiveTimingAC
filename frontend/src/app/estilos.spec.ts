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
  const celular = '@container (width < 600px)';
  const intermedio = '@container (600px <= width < 1000px)';
  const base = css.slice(0, css.indexOf('@container'));
  const enCelular = css.slice(css.indexOf(celular), css.indexOf(intermedio));
  const enIntermedio = css.slice(css.indexOf(intermedio));

  it('los rangos de ancho no dejan huecos para anchos fraccionarios', () => {
    expect(css.match(/@(media|container)[^{]*/g)!.map((m) => m.trim())).toEqual([
      celular,
      intermedio,
    ]);
  });

  it('la tabla se adapta al ancho de su contenedor y no al de la ventana', () => {
    expect(base).toContain('.sala { container-type: inline-size; }');
  });

  it('con sin conexión las filas viejas y desconectadas se siguen distinguiendo', () => {
    expect(base).toContain('.atenuada .viejo, .atenuada .desconectado { color: inherit; }');
    expect(base).toContain('.atenuada .desconectado { background: #f5f5f5; }');
  });

  it('el posible incidente lleva color además del símbolo y el texto', () => {
    expect(base).toContain('.incidente { color: #a01818; font-weight: 700; }');
  });

  it('un layout largo se parte', () => {
    expect(base).toContain('h1, .layout { overflow-wrap: anywhere; }');
  });

  it('en escritorio los nombres tienen un tope relativo al ancho', () => {
    expect(base).toContain('max-width: min(14rem, 18cqw);');
  });

  it('en celular los nombres usan todo el lugar de su celda', () => {
    expect(enCelular).toContain('.piloto, .auto { max-width: none; }');
  });

  it('entre 600 y 999 px los nombres se cortan antes', () => {
    expect(enIntermedio).toContain('.piloto { max-width: 16cqw; }');
    expect(enIntermedio).toContain('.auto { max-width: 8cqw; }');
  });
});
