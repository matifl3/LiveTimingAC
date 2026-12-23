import { Routes } from '@angular/router';

import { PantallaSala } from './pantalla-sala';

export const routes: Routes = [
  { path: 's/:codigo', component: PantallaSala },
  // El `codigo` vacío gana sobre el que venga como parámetro de la URL.
  { path: '**', component: PantallaSala, data: { codigo: '' } },
];
