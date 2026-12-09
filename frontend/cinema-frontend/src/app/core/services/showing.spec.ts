import { TestBed } from '@angular/core/testing';

import { Showing } from './showing';

describe('Showing', () => {
  let service: Showing;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(Showing);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });
});
