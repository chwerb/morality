import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { StudioLayout } from './studio-layout';

describe('StudioLayout', () => {
  let component: StudioLayout;
  let fixture: ComponentFixture<StudioLayout>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [StudioLayout],
      providers: [provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(StudioLayout);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('links writer sections and provides a return to the public website', () => {
    const element = fixture.nativeElement as HTMLElement;
    const destinations = [...element.querySelectorAll('.sidebar-nav a')].map((link) => link.getAttribute('href'));
    expect(destinations).toEqual(['/studio', '/studio/experiences', '/studio/media']);
    expect(element.querySelector('.header-actions a')?.getAttribute('href')).toBe('/');
  });
});
