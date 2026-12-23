import { TestBed } from '@angular/core/testing';
import { App } from './app';

describe('App', () => {
  it('se crea', () => {
    expect(TestBed.createComponent(App).componentInstance).toBeTruthy();
  });
});
