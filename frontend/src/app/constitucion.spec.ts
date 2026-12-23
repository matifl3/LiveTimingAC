import paquete from '../../package.json';

/** C1: stack cerrado. */
describe('Constitución', () => {
  it('dependencies solo tiene Angular, RxJS, el cliente STOMP y lo que genera ng new', () => {
    const ajenas = Object.keys(paquete.dependencies).filter(
      (nombre) =>
        !nombre.startsWith('@angular/') && !['rxjs', 'tslib', '@stomp/stompjs'].includes(nombre),
    );
    expect(ajenas).toEqual([]);
    expect(Object.keys(paquete.dependencies)).toContain('@stomp/stompjs');
  });

  it('devDependencies solo tiene lo que genera ng new', () => {
    const generadas = ['jsdom', 'prettier', 'typescript', 'vitest'];
    const ajenas = Object.keys(paquete.devDependencies).filter(
      (nombre) => !nombre.startsWith('@angular/') && !generadas.includes(nombre),
    );
    expect(ajenas).toEqual([]);
  });
});
