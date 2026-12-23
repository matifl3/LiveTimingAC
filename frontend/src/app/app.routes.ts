import { Routes } from '@angular/router';

import { PantallaSala } from './pantalla-sala';

export const routes: Routes = [
  { path: 's/:codigo', component: PantallaSala },
  { path: '**', component: PantallaSala },
];
