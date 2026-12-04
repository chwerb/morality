import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { PlayerLayout } from './player-layout';

describe('PlayerLayout', () => {
  let component: PlayerLayout;
  let fixture: ComponentFixture<PlayerLayout>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PlayerLayout],
      providers: [provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(PlayerLayout);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('provides an exit back to the catalogue', () => {
    const exit = (fixture.nativeElement as HTMLElement).querySelector('.player-header a');
    expect(exit?.textContent).toContain('Exit experience');
    expect(exit?.getAttribute('href')).toBe('/experiences');
  });
});
