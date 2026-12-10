import { HttpErrorResponse, HttpEvent, HttpEventType, HttpResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';
import { MediaAsset, MediaService } from '../../../core/media/media.service';
import { STUDIO_DATA } from '../services/studio-data';
import { MediaLibraryComponent } from './media-library.component';

describe('MediaLibraryComponent', () => {
  const asset: MediaAsset = {
    id: 'image',
    experienceId: 'story',
    originalFilename: 'Portrait.png',
    contentType: 'image/png',
    size: 2048,
    createdAt: '2026-12-10T00:00:00Z',
    contentUrl: '/protected',
  };

  function setup() {
    const events = new Subject<HttpEvent<MediaAsset>>();
    const upload = vi.fn(() => events);
    const list = vi.fn(() => of([asset]));
    const remove = vi.fn(() => throwError(() => new HttpErrorResponse({ status: 409 })));
    TestBed.configureTestingModule({
      providers: [
        {
          provide: STUDIO_DATA,
          useValue: { listExperiences: () => of([{ id: 'story', title: 'Story' }]) },
        },
        {
          provide: MediaService,
          useValue: { list, upload, delete: remove, content: () => of(new Blob()) },
        },
      ],
    });
    const fixture = TestBed.createComponent(MediaLibraryComponent);
    fixture.detectChanges();
    return { fixture, events, upload, list, remove };
  }

  function choose(component: MediaLibraryComponent, file: File): void {
    const input = document.createElement('input');
    input.type = 'file';
    Object.defineProperty(input, 'files', { value: [file] });
    component.chooseFile(input);
  }

  it('rejects unsupported uploads, reports progress and reloads after success', () => {
    const { fixture, upload, events, list } = setup();
    const component = fixture.componentInstance;
    choose(component, new File(['image'], 'fake.webp', { type: 'image/webp' }));
    expect(component.uploadError()).toContain('PNG, JPEG, or GIF');
    expect(upload).not.toHaveBeenCalled();

    const file = new File(['image'], 'Portrait.png', { type: 'image/png' });
    choose(component, file);
    expect(upload).toHaveBeenCalledExactlyOnceWith('story', file);
    events.next({ type: HttpEventType.UploadProgress, loaded: 2, total: 5 });
    fixture.detectChanges();
    const element: HTMLElement = fixture.nativeElement;
    expect(element.querySelector('progress')?.value).toBe(40);
    events.next(new HttpResponse({ body: asset, status: 201 }));
    events.complete();
    fixture.detectChanges();
    expect(component.uploading()).toBe(false);
    expect(component.statusMessage()).toBe('Uploaded Portrait.png.');
    expect(list).toHaveBeenCalledTimes(2);
  });

  it('requires confirmation and leaves the asset in the gallery when deletion conflicts', () => {
    const { fixture, remove, list } = setup();
    const element: HTMLElement = fixture.nativeElement;
    const dialog = element.querySelector('dialog')!;
    dialog.showModal = vi.fn();
    element.querySelector<HTMLButtonElement>('article button')!.click();
    fixture.detectChanges();
    const escape = new Event('cancel', { cancelable: true });
    dialog.dispatchEvent(escape);
    expect(escape.defaultPrevented).toBe(false);
    const deleteButton = () => dialog.querySelector<HTMLButtonElement>('.btn-danger')!;
    deleteButton().click();
    fixture.detectChanges();
    expect(remove).not.toHaveBeenCalled();
    deleteButton().click();
    fixture.detectChanges();
    expect(remove).toHaveBeenCalledExactlyOnceWith('story', 'image');
    expect(dialog.querySelector('[role="alert"]')?.textContent).toContain('still referenced');
    expect(list).toHaveBeenCalledTimes(1);
    expect(element.querySelector('article')?.textContent).toContain('Portrait.png');
  });
});
