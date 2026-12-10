import { TestBed } from '@angular/core/testing';
import { SceneRendererComponent } from './scene-renderer.component';

describe('SceneRendererComponent', () => {
  it('renders all block types in input order, escapes text, and emits image failures', () => {
    const fixture = TestBed.createComponent(SceneRendererComponent);
    const imageUnavailable = vi.fn();
    fixture.componentInstance.imageUnavailable.subscribe(imageUnavailable);
    fixture.componentRef.setInput('blocks', [
      { id: '1', type: 'TITLE', content: '<script>alert(1)</script>' },
      { id: '2', type: 'TEXT', content: 'Two lines\nof narration' },
      { id: '3', type: 'DIALOGUE', content: 'Wait!', speaker: 'Noor' },
      { id: '4', type: 'IMAGE', content: 'A bridge', imageUrl: '/media/bridge.png' },
      { id: '5', type: 'QUOTE', content: 'Know thyself.' },
      { id: '6', type: 'DIVIDER', content: null },
    ]);
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    expect([...host.querySelectorAll('.block > *')].map((node) => node.tagName)).toEqual([
      'H2',
      'P',
      'DIV',
      'IMG',
      'BLOCKQUOTE',
      'HR',
    ]);
    expect(host.querySelector('script')).toBeNull();
    expect(host.querySelector('h2')?.textContent).toBe('<script>alert(1)</script>');
    expect(host.querySelector('.speaker')?.textContent).toBe('Noor');
    const image = host.querySelector('img')!;
    expect(image.alt).toBe('A bridge');
    image.dispatchEvent(new Event('error'));
    expect(imageUnavailable).toHaveBeenCalledWith('4');
  });

  it('uses only allowable appearance values and ignores unsafe image URLs', () => {
    const fixture = TestBed.createComponent(SceneRendererComponent);
    fixture.componentRef.setInput('appearance', {
      backgroundColor: '#0d0d0d',
      textColor: 'var(--external)',
      fontSize: 999,
      spacing: 0,
      alignment: 'CENTER',
    });
    fixture.componentRef.setInput('blocks', [
      { id: '1', type: 'IMAGE', content: 'Alternative text', imageUrl: 'javascript:alert(1)' },
      { id: '2', type: 'TEXT', content: 'Text', appearance: { alignment: 'RIGHT', fontSize: 24 } },
    ]);
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    const styles = host.querySelector('article')!.style;
    expect(styles.backgroundColor).toBe('rgb(13, 13, 13)');
    expect(styles.color).toBe('');
    expect(styles.fontSize).toBe('');
    expect(styles.gap).toBe('0px');
    expect(styles.textAlign).toBe('center');
    expect(host.querySelector('img')).toBeNull();
    expect(host.querySelector('.missing-image')?.textContent).toBe('Alternative text');
    expect(host.querySelectorAll<HTMLElement>('.block')[1].style.fontSize).toBe('24px');
  });
});
