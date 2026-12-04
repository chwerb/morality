import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of, Subject, throwError } from 'rxjs';
import { ChapterManager } from '../chapters/chapter-manager';
import { CharacterManager } from '../characters/character-manager';
import { StudioExperience, StudioRepository } from '../models/studio.models';
import { STUDIO_DATA } from '../services/studio-data';
import { ExperienceWorkspace } from '../workspace/experience-workspace';

@Component({ template: 'Writer collection' })
class CollectionPage {}

describe('Studio destructive operation controls', () => {
  let harness: RouterTestingHarness;
  let experience: StudioExperience;
  let data: Pick<
    StudioRepository,
    'getExperience' | 'deleteExperience' | 'deleteCharacter' | 'deleteChapter'
  >;
  const showModal = Object.getOwnPropertyDescriptor(HTMLDialogElement.prototype, 'showModal');
  const close = Object.getOwnPropertyDescriptor(HTMLDialogElement.prototype, 'close');

  beforeAll(() => {
    // jsdom does not implement modal rendering; browser focus behavior is checked manually.
    Object.defineProperty(HTMLDialogElement.prototype, 'showModal', {
      configurable: true,
      value() {
        this.setAttribute('open', '');
      },
    });
    Object.defineProperty(HTMLDialogElement.prototype, 'close', {
      configurable: true,
      value() {
        this.removeAttribute('open');
      },
    });
  });
  afterAll(() => {
    if (showModal) Object.defineProperty(HTMLDialogElement.prototype, 'showModal', showModal);
    else delete (HTMLDialogElement.prototype as Partial<HTMLDialogElement>).showModal;
    if (close) Object.defineProperty(HTMLDialogElement.prototype, 'close', close);
    else delete (HTMLDialogElement.prototype as Partial<HTMLDialogElement>).close;
  });

  beforeEach(async () => {
    experience = {
      id: '42',
      title: 'A difficult promise',
      summary: 'A visitor asks for one last favour.',
      description: '',
      theme: 'Duty and care',
      estimatedMinutes: 12,
      status: 'draft',
      updatedAt: '2026-12-04T10:00:00Z',
      chapterCount: 1,
      characterCount: 1,
      sceneCount: null,
      chapters: [{ id: '7', title: 'The arrival', description: '', position: 1, sceneCount: null }],
      characters: [
        {
          id: '8',
          name: 'Noor',
          role: null,
          description: 'A friend carrying a difficult promise.',
        },
      ],
    };
    data = {
      getExperience: vi.fn(() => of(structuredClone(experience))),
      deleteExperience: vi.fn(() => of(undefined)),
      deleteCharacter: vi.fn(() => of({ ...experience, characters: [], characterCount: 0 })),
      deleteChapter: vi.fn(() => of({ ...experience, chapters: [], chapterCount: 0 })),
    };
    TestBed.configureTestingModule({
      providers: [
        { provide: STUDIO_DATA, useValue: data },
        provideRouter([
          { path: 'studio/experiences', component: CollectionPage },
          { path: 'studio/experiences/:experienceId', component: ExperienceWorkspace },
          { path: 'studio/experiences/:experienceId/characters', component: CharacterManager },
          { path: 'studio/experiences/:experienceId/chapters', component: ChapterManager },
        ]),
      ],
    });
    harness = await RouterTestingHarness.create();
  });

  function button(label: string, selector = 'button'): HTMLButtonElement {
    return [...harness.routeNativeElement!.querySelectorAll<HTMLButtonElement>(selector)].find(
      (candidate) => candidate.textContent?.trim() === label,
    )!;
  }
  function page<T>(type: new (...args: any[]) => T): T {
    return harness.fixture.debugElement.query(By.directive(type)).componentInstance;
  }
  async function open(path: string) {
    await harness.navigateByUrl(`/studio/experiences/42${path}`);
    harness.detectChanges();
  }
  function click(label: string, selector?: string) {
    button(label, selector).click();
    harness.detectChanges();
  }

  it('requires confirmation, supports cancel and navigates only after successful experience deletion', async () => {
    await open('');
    click('Delete experience');
    expect(harness.routeNativeElement!.querySelector('dialog[open]')).toBeTruthy();
    expect(data.deleteExperience).not.toHaveBeenCalled();
    click('Keep experience');
    expect(harness.routeNativeElement!.querySelector('dialog')).toBeNull();
    expect(data.deleteExperience).not.toHaveBeenCalled();
    click('Delete experience');
    click('Delete experience', 'dialog button');
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/studio/experiences'));
    expect(data.deleteExperience).toHaveBeenCalledExactlyOnceWith('42');
  });

  it('keeps a failed experience deletion visible and permits retry without losing details', async () => {
    vi.mocked(data.deleteExperience).mockReturnValueOnce(throwError(() => new Error('conflict')));
    await open('');
    click('Delete experience');
    click('Delete experience', 'dialog button');
    expect(TestBed.inject(Router).url).toBe('/studio/experiences/42');
    expect(harness.routeNativeElement!.querySelector('dialog [role="alert"]')).toBeTruthy();
    expect(page(ExperienceWorkspace).state.experience()?.title).toBe('A difficult promise');
    expect(page(ExperienceWorkspace).state.busy()).toBe(false);
    click('Delete experience', 'dialog button');
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/studio/experiences'));
  });

  it('dismisses a chapter confirmation with Escape without deleting the chapter', async () => {
    await open('/chapters');
    click('Remove');
    const dialog = harness.routeNativeElement!.querySelector('dialog')!;
    const escape = new KeyboardEvent('keydown', {
      key: 'Escape',
      bubbles: true,
      cancelable: true,
    });
    dialog.querySelector('button')!.dispatchEvent(escape);
    harness.detectChanges();
    expect(escape.defaultPrevented).toBe(true);
    expect(harness.routeNativeElement!.querySelector('dialog')).toBeNull();
    expect(data.deleteChapter).not.toHaveBeenCalled();
    expect(page(ChapterManager).state.experience()?.chapterCount).toBe(1);
  });

  it('prevents repeated confirmation and Escape dismissal while deletion is pending', async () => {
    const pending = new Subject<void>();
    vi.mocked(data.deleteExperience).mockReturnValue(pending);
    await open('');
    click('Delete experience');
    click('Delete experience', 'dialog button');
    expect(button('Removing…', 'dialog button').disabled).toBe(true);
    const dialog = harness.routeNativeElement!.querySelector('dialog')!;
    dialog.dispatchEvent(new Event('cancel', { cancelable: true }));
    dialog.dispatchEvent(
      new KeyboardEvent('keydown', { key: 'Escape', bubbles: true, cancelable: true }),
    );
    harness.detectChanges();
    expect(dialog.open).toBe(true);
    expect(data.deleteExperience).toHaveBeenCalledTimes(1);
    pending.next();
    pending.complete();
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/studio/experiences'));
  });

  it('confirms character removal, shows failure and updates the count only on success', async () => {
    vi.mocked(data.deleteCharacter).mockReturnValueOnce(throwError(() => new Error('forbidden')));
    await open('/characters');
    expect(harness.routeNativeElement!.textContent).toContain('Role not set');
    click('Remove character');
    click('Keep character', 'dialog button');
    expect(data.deleteCharacter).not.toHaveBeenCalled();
    click('Remove character');
    click('Remove character', 'dialog button');
    expect(page(CharacterManager).state.experience()?.characterCount).toBe(1);
    expect(harness.routeNativeElement!.querySelector('dialog [role="alert"]')).toBeTruthy();
    click('Remove character', 'dialog button');
    expect(data.deleteCharacter).toHaveBeenLastCalledWith('42', '8');
    expect(page(CharacterManager).state.experience()?.characterCount).toBe(0);
    expect(harness.routeNativeElement!.querySelector('dialog')).toBeNull();
    expect(harness.routeNativeElement!.textContent).toContain('Character removed.');
  });

  it('shows unavailable scene counts without inventing zero and confirms chapter deletion', async () => {
    await open('');
    expect(harness.routeNativeElement!.textContent).toContain('Not available');
    await open('/chapters');
    expect(harness.routeNativeElement!.textContent).toContain('Scenes unavailable');
    click('Remove');
    expect(data.deleteChapter).not.toHaveBeenCalled();
    click('Remove chapter', 'dialog button');
    expect(data.deleteChapter).toHaveBeenCalledExactlyOnceWith('42', '7');
    expect(page(ChapterManager).state.experience()?.chapterCount).toBe(0);
    expect(harness.routeNativeElement!.querySelector('dialog')).toBeNull();
  });
});
