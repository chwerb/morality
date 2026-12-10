import { TestBed } from '@angular/core/testing';
import { Observable, of, Subject } from 'rxjs';
import { MediaService } from '../../core/media/media.service';
import { MediaImageComponent } from './media-image.component';

describe('MediaImageComponent', () => {
  it('cancels stale requests and revokes URLs when the media changes or is destroyed', () => {
    const slow = new Subject<Blob>();
    const file = new Blob(['image'], { type: 'image/png' });
    const content = vi.fn((_experienceId: string, id: string): Observable<Blob> =>
      id === 'slow' ? slow : of(file),
    );
    const create = vi
      .spyOn(URL, 'createObjectURL')
      .mockReturnValueOnce('blob:preview-one')
      .mockReturnValueOnce('blob:preview-two');
    const revoke = vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => {});
    try {
      TestBed.configureTestingModule({
        providers: [{ provide: MediaService, useValue: { content } }],
      });
      const fixture = TestBed.createComponent(MediaImageComponent);
      fixture.componentRef.setInput('experienceId', 'experience');
      fixture.componentRef.setInput('mediaId', 'slow');
      fixture.componentRef.setInput('alt', 'A house in the distance');
      fixture.detectChanges();

      fixture.componentRef.setInput('mediaId', 'first');
      fixture.detectChanges();
      slow.next(file);
      expect(create).toHaveBeenCalledTimes(1);
      expect(content).toHaveBeenLastCalledWith('experience', 'first');
      const image = fixture.nativeElement.querySelector('img') as HTMLImageElement;
      expect(image.getAttribute('src')).toBe('blob:preview-one');
      expect(image.alt).toBe('A house in the distance');

      fixture.componentRef.setInput('experienceId', 'other-experience');
      fixture.detectChanges();
      expect(content).toHaveBeenLastCalledWith('other-experience', 'first');
      expect(revoke).toHaveBeenCalledExactlyOnceWith('blob:preview-one');
      fixture.destroy();
      expect(revoke).toHaveBeenLastCalledWith('blob:preview-two');
    } finally {
      create.mockRestore();
      revoke.mockRestore();
    }
  });
});
