import { TestBed } from '@angular/core/testing';
import { ExperienceForm } from './experience-form';
import { CharacterForm } from './character-form';
import { ChapterForm } from './chapter-form';

describe('Studio reactive forms', () => {
  it('shows accessible errors and rejects whitespace-only experience titles', () => {
    const fixture = TestBed.createComponent(ExperienceForm);
    fixture.detectChanges();
    fixture.componentInstance.form.patchValue({
      title: '   ',
      summary: 'A sufficiently long introduction.',
      theme: 'Truth & care',
      estimatedMinutes: 10,
    });
    const saved = vi.fn();
    fixture.componentInstance.saved.subscribe(saved);
    fixture.nativeElement
      .querySelector('form')
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    fixture.detectChanges();
    expect(saved).not.toHaveBeenCalled();
    expect(
      fixture.nativeElement.querySelector('#experience-title').getAttribute('aria-invalid'),
    ).toBe('true');
    expect(fixture.nativeElement.querySelector('#title-error').textContent).toContain(
      '3 non-padding characters',
    );
  });

  it('binds input events, emits trimmed values and preserves edits when saving fails', () => {
    const fixture = TestBed.createComponent(ExperienceForm);
    fixture.componentRef.setInput('value', {
      title: 'A promise',
      summary: 'A sufficiently long introduction.',
      description: '',
      theme: 'Truth & care',
      estimatedMinutes: 10,
    });
    fixture.detectChanges();
    const title = fixture.nativeElement.querySelector('#experience-title') as HTMLInputElement;
    title.value = '  A revised promise  ';
    title.dispatchEvent(new Event('input'));
    const saved = vi.fn();
    fixture.componentInstance.saved.subscribe(saved);
    fixture.componentInstance.submit();
    expect(saved).toHaveBeenCalledWith(expect.objectContaining({ title: 'A revised promise' }));
    fixture.componentRef.setInput('saving', true);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('fieldset').disabled).toBe(true);
    fixture.componentInstance.submit();
    expect(saved).toHaveBeenCalledTimes(1);
    fixture.componentRef.setInput('saving', false);
    fixture.detectChanges();
    expect(fixture.componentInstance.form.controls.title.value).toBe('  A revised promise  ');
  });

  it('rejects fractional duration and values outside the allowed range', () => {
    const form = TestBed.createComponent(ExperienceForm).componentInstance.form;
    for (const duration of [0, 241, 1.5]) {
      form.controls.estimatedMinutes.setValue(duration);
      expect(form.controls.estimatedMinutes.invalid).toBe(true);
    }
  });

  it('requires the writer to supply missing legacy metadata instead of inventing a duration', () => {
    const fixture = TestBed.createComponent(ExperienceForm);
    fixture.componentRef.setInput('value', {
      title: 'An existing story',
      summary: '',
      description: 'A previously saved description.',
      theme: '',
      estimatedMinutes: null,
    });
    fixture.detectChanges();
    const saved = vi.fn();
    fixture.componentInstance.saved.subscribe(saved);
    fixture.componentInstance.submit();
    expect(fixture.componentInstance.form.controls.estimatedMinutes.value).toBeNull();
    expect(saved).not.toHaveBeenCalled();
    fixture.componentInstance.form.patchValue({
      summary: 'A writer supplied introduction.',
      theme: 'Care and responsibility',
      estimatedMinutes: 15,
    });
    fixture.componentInstance.submit();
    expect(saved).toHaveBeenCalledWith(expect.objectContaining({ estimatedMinutes: 15 }));
  });

  it('requires a deliberate role for legacy characters whose role is unset', () => {
    const fixture = TestBed.createComponent(CharacterForm);
    fixture.componentRef.setInput('value', {
      id: 'legacy-character',
      name: 'Noor',
      description: 'A traveller with a difficult promise.',
      role: null,
    });
    fixture.detectChanges();
    const saved = vi.fn();
    fixture.componentInstance.saved.subscribe(saved);
    fixture.componentInstance.submit();
    fixture.detectChanges();
    expect(saved).not.toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('#character-role-error').textContent).toContain(
      'required',
    );
    fixture.componentInstance.form.controls.role.setValue('supporting');
    fixture.componentInstance.submit();
    expect(saved).toHaveBeenCalledWith(expect.objectContaining({ role: 'supporting' }));
  });

  it('validates character descriptions and emits an edited narrative role', () => {
    const fixture = TestBed.createComponent(CharacterForm);
    fixture.detectChanges();
    const saved = vi.fn();
    fixture.componentInstance.saved.subscribe(saved);
    fixture.componentInstance.form.setValue({
      name: 'Noor',
      role: 'supporting',
      description: '  ',
    });
    fixture.componentInstance.submit();
    expect(saved).not.toHaveBeenCalled();
    fixture.componentInstance.form.patchValue({
      role: 'protagonist',
      description: 'A traveller with a difficult promise.',
    });
    fixture.componentInstance.submit();
    expect(saved).toHaveBeenCalledWith(expect.objectContaining({ role: 'protagonist' }));
  });

  it('validates chapter names and emits cancellation without saving', () => {
    const fixture = TestBed.createComponent(ChapterForm);
    fixture.detectChanges();
    const saved = vi.fn();
    const cancelled = vi.fn();
    fixture.componentInstance.saved.subscribe(saved);
    fixture.componentInstance.cancelled.subscribe(cancelled);
    fixture.componentInstance.form.controls.title.setValue('  ');
    fixture.componentInstance.submit();
    expect(saved).not.toHaveBeenCalled();
    fixture.nativeElement.querySelector('button[type="button"]').click();
    expect(cancelled).toHaveBeenCalledTimes(1);
  });
});
