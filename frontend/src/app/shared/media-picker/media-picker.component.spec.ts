import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { MediaAsset, MediaService } from '../../core/media/media.service';
import { MediaPickerComponent } from './media-picker.component';

describe('MediaPickerComponent', () => {
  const asset: MediaAsset = {
    id: 'image',
    experienceId: 'story',
    originalFilename: 'Portrait.png',
    contentType: 'image/png',
    size: 2048,
    createdAt: '2026-12-10T00:00:00Z',
    contentUrl: '/protected',
  };

  it('lists the scoped assets, filters by search, and emits selection and cancel', () => {
    const list = vi.fn(() => of([asset]));
    TestBed.configureTestingModule({ providers: [{ provide: MediaService, useValue: { list } }] });
    const fixture = TestBed.createComponent(MediaPickerComponent);
    const selected = vi.fn();
    const cancelled = vi.fn();
    fixture.componentInstance.mediaSelected.subscribe(selected);
    fixture.componentInstance.cancelled.subscribe(cancelled);
    fixture.componentRef.setInput('experienceId', 'story');
    fixture.componentRef.setInput('selectedMediaId', asset.id);
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;
    expect(list).toHaveBeenCalledWith('story');
    expect(element.querySelector('.selected')?.textContent).toContain('Portrait.png');

    const search = element.querySelector('input')!;
    search.value = 'missing';
    search.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    expect(element.textContent).toContain('No images match');

    search.value = 'PORT';
    search.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    element.querySelector<HTMLButtonElement>('article button')!.click();
    expect(selected).toHaveBeenCalledExactlyOnceWith(asset);
    element.querySelector<HTMLButtonElement>('header button')!.click();
    expect(cancelled).toHaveBeenCalledTimes(1);
  });
});
