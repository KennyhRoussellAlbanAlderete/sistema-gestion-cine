import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Showings } from './showings';

describe('Showings', () => {
  let component: Showings;
  let fixture: ComponentFixture<Showings>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Showings],
    }).compileComponents();

    fixture = TestBed.createComponent(Showings);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
