import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Home } from './home';
import { provideRouter } from '@angular/router';

describe('Home', () => {
  let component: Home;
  let fixture: ComponentFixture<Home>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Home],
      providers: [provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(Home);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('shows featured stories and the library call to action', () => {
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelectorAll('app-experience-card')).toHaveLength(3);
    expect(element.querySelector('.hero a')?.getAttribute('href')).toBe('/experiences');
    expect(element.querySelector('#how-it-works')).toBeTruthy();
  });
});
