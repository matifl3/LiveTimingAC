# -*- coding: utf-8 -*-
"""Chequeo estatico de sintaxis que Python 3.3 NO soporta (para correr con un Python moderno).

Detecta: f-strings, type hints, async/await, walrus, match, operador @, unpacking
generalizado (PEP 448), parametros solo-posicionales y '_' en literales numericos.
No detecta APIs de stdlib posteriores a 3.3: eso se revisa a mano.

Uso: python tests/check_py33.py [carpeta]   (por defecto, la app)
"""
import ast
import io
import os
import sys
import tokenize

AQUI = os.path.dirname(os.path.abspath(__file__))
APP = os.path.join(os.path.dirname(AQUI), 'apps', 'python', 'LiveTiming')


def problemas(ruta):
    with open(ruta, 'rb') as f:
        fuente = f.read()
    arbol = ast.parse(fuente, ruta)
    out = []

    def p(nodo, msg):
        out.append('{0}:{1}: {2}'.format(ruta, getattr(nodo, 'lineno', '?'), msg))

    for n in ast.walk(arbol):
        nombre = type(n).__name__
        if nombre == 'JoinedStr':
            p(n, 'f-string')
        elif nombre in ('AsyncFunctionDef', 'AsyncFor', 'AsyncWith', 'Await'):
            p(n, 'async/await')
        elif nombre == 'AnnAssign':
            p(n, 'anotacion de variable')
        elif nombre == 'NamedExpr':
            p(n, 'walrus :=')
        elif nombre == 'Match':
            p(n, 'match')
        elif isinstance(n, ast.BinOp) and isinstance(n.op, ast.MatMult):
            p(n, 'operador @')
        elif isinstance(n, (ast.FunctionDef, ast.Lambda)):
            args = n.args
            if getattr(args, 'posonlyargs', None):
                p(n, 'parametros solo-posicionales')
            todos = list(args.args) + list(args.kwonlyargs) + [x for x in (args.vararg, args.kwarg) if x]
            if any(getattr(x, 'annotation', None) is not None for x in todos):
                p(n, 'type hint en parametro')
            if isinstance(n, ast.FunctionDef) and n.returns is not None:
                p(n, 'type hint de retorno')
        elif isinstance(n, (ast.List, ast.Tuple, ast.Set)) and isinstance(getattr(n, 'ctx', ast.Load()), ast.Load):
            if any(isinstance(e, ast.Starred) for e in n.elts):
                p(n, 'unpacking * en literal (3.5+)')
        elif isinstance(n, ast.Dict) and any(k is None for k in n.keys):
            p(n, 'unpacking ** en dict (3.5+)')
        elif isinstance(n, ast.Call):
            starred = [x for x in n.args if isinstance(x, ast.Starred)]
            dobles = [k for k in n.keywords if k.arg is None]
            if len(starred) > 1 or len(dobles) > 1:
                p(n, 'varios */** en llamada (3.5+)')

    for tok in tokenize.tokenize(io.BytesIO(fuente).readline):
        if tok.type == tokenize.NUMBER and '_' in tok.string:
            out.append('{0}:{1}: _ en literal numerico'.format(ruta, tok.start[0]))
    return out


def main():
    base = sys.argv[1] if len(sys.argv) > 1 else APP
    archivos = []
    for raiz, _dirs, nombres in os.walk(base):
        archivos += [os.path.join(raiz, n) for n in nombres if n.endswith('.py')]
    todos = []
    for r in sorted(archivos):
        todos += problemas(r)
    for x in todos:
        print(x)
    print('{0} archivos revisados, {1} problemas'.format(len(archivos), len(todos)))
    return 1 if todos else 0


if __name__ == '__main__':
    sys.exit(main())
