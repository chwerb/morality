import { provideHttpClient } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PublicLayout } from './public-layout';

describe('PublicLayout', () => {
  let component: PublicLayout;
  let fixture: ComponentFixture<PublicLayout>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PublicLayout],
      providers: [provideRouter([]), provideHttpClient()],
    }).compileComponents();

    fixture = TestBed.createComponent(PublicLayout);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('links visitors to the catalogue and Studio', () => {
    const element = fixture.nativeElement as HTMLElement;
    const destinations = [...element.querySelectorAll('nav a')].map((link) =>
      link.getAttribute('href'),
    );
    expect(destinations).toEqual(['/experiences', '/login?returnUrl=%2Fexperiences', '/studio']);
    expect(element.querySelector('.logo')?.getAttribute('href')).toBe('/');
  });
});
