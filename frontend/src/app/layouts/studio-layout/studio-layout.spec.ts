import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { StudioLayout } from './studio-layout';
import { signal } from '@angular/core';
import { AuthService } from '../../core/auth/auth.service';

describe('StudioLayout', () => {
  let component: StudioLayout;
  let fixture: ComponentFixture<StudioLayout>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [StudioLayout],
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            account: signal({
              id: 'writer',
              displayName: 'Alex',
              email: 'alex@example.com',
              role: 'WRITER',
            }),
            logout: vi.fn(),
          },
        },
      ],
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
    const destinations = [...element.querySelectorAll('.sidebar-nav a')].map((link) =>
      link.getAttribute('href'),
    );
    expect(destinations).toEqual(['/studio', '/studio/experiences', '/studio/media']);
    expect(element.querySelector('.header-actions a')?.getAttribute('href')).toBe('/');
  });

  it('displays the current account and signs out through the auth service', () => {
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('app-studio-account')?.textContent).toContain('Alex');
    expect(element.querySelector('app-studio-account')?.textContent).toContain('alex@example.com');
    expect(element.querySelector('app-studio-account')?.textContent).toContain('WRITER');
    (element.querySelector('app-studio-account button') as HTMLButtonElement).click();
    expect(TestBed.inject(AuthService).logout).toHaveBeenCalledOnce();
  });
});
