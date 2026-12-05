import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { beforeEach, describe, expect, it } from 'vitest';
import { DemoSolveResponse } from '../../core/models';
import { DemoPlanner } from './demo-planner';

describe('DemoPlanner', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
  });

  async function render() {
    const fixture = TestBed.createComponent(DemoPlanner);
    await fixture.whenStable();
    // protected members, reached the way the template does
    const page = fixture.componentInstance as unknown as {
      pickOnMap(at: { latitude: number; longitude: number }): void;
      plan(): void;
      setVehicles(count: number): void;
    };
    return { fixture, page, element: fixture.nativeElement as HTMLElement };
  }

  it('makes the first point the depot and the rest stops, then sends only coordinates', async () => {
    const { fixture, page, element } = await render();
    page.pickOnMap({ latitude: 43.6, longitude: -79.4 });
    page.pickOnMap({ latitude: 43.7, longitude: -79.3 });
    page.setVehicles(3);
    await fixture.whenStable();
    expect(element.textContent).toContain('Depot (pinned)');
    expect(element.textContent).toContain('1 of 25 stops');

    page.plan();
    const request = TestBed.inject(HttpTestingController).expectOne('/api/v1/demo/solve');
    expect(request.request.body).toEqual({
      depot: { latitude: 43.6, longitude: -79.4 },
      stops: [{ latitude: 43.7, longitude: -79.3 }],
      vehicles: 3,
    });
  });

  it('explains when it used fewer vans, and flags overtime', async () => {
    const { fixture, page, element } = await render();
    page.pickOnMap({ latitude: 43.6, longitude: -79.4 });
    page.pickOnMap({ latitude: 43.7, longitude: -79.3 });
    page.setVehicles(3);
    page.plan();
    const result: DemoSolveResponse = {
      routes: [{ vehicle: 1, stops: [0], arrivals: ['08:20'], leaves: '08:00', returns: '10:15', distanceKm: 12.34, minutes: 135, geometry: null }],
      unassigned: [], shiftStart: '08:00', shiftEnd: '10:00', serviceMinutes: 5,
    };
    TestBed.inject(HttpTestingController).expectOne('/api/v1/demo/solve').flush(result);
    await fixture.whenStable();

    expect(element.textContent).toContain('1 van, 12.3 km, all back by 10:15');
    expect(element.textContent).toContain('used 1 of 3 vans');
    expect(element.textContent).toContain('One van works past 10:00');
  });

  it('forgets the routes as soon as the stops change', async () => {
    const { fixture, page, element } = await render();
    page.pickOnMap({ latitude: 43.6, longitude: -79.4 });
    page.pickOnMap({ latitude: 43.7, longitude: -79.3 });
    page.plan();
    TestBed.inject(HttpTestingController).expectOne('/api/v1/demo/solve').flush({
      routes: [{ vehicle: 1, stops: [0], arrivals: ['08:20'], leaves: '08:00', returns: '08:40', distanceKm: 5, minutes: 40, geometry: null }],
      unassigned: [], shiftStart: '08:00', shiftEnd: '10:00', serviceMinutes: 5,
    });
    await fixture.whenStable();
    expect(element.textContent).toContain('all back by 08:40');

    page.pickOnMap({ latitude: 43.65, longitude: -79.35 });
    await fixture.whenStable();
    expect(element.textContent).not.toContain('all back by');
  });
});
