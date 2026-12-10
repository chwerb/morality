import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Choice, Scene } from '../models/story-builder.models';
import { StoryGraphPage } from './story-graph-page';
import { STORY_GRAPH_ROUTES } from './story-graph.routes';

describe('Story graph authoring', () => {
  const experienceId = '11111111-1111-4111-8111-111111111111';
  const chapterId = '22222222-2222-4222-8222-222222222222';
  const decision: Scene = {
    id: '33333333-3333-4333-8333-333333333333',
    experienceId,
    chapterId,
    title: 'The crossroads',
    type: 'DECISION',
    positionX: 30,
    positionY: 20,
    nextSceneId: null,
    appearance: null,
  };
  const ending: Scene = {
    ...decision,
    id: '44444444-4444-4444-8444-444444444444',
    title: 'The end',
    type: 'ENDING',
    positionY: 260,
  };
  const choice: Choice = {
    id: '55555555-5555-4555-8555-555555555555',
    sceneId: decision.id,
    label: 'Wait',
    position: 3,
    destinationSceneId: null,
  };
  const branch: Choice = {
    ...choice,
    id: '66666666-6666-4666-8666-666666666666',
    label: 'Leave',
    position: 7,
    destinationSceneId: ending.id,
  };
  const url = `/api/experiences/${experienceId}`;
  const decisionUrl = `${url}/scenes/${decision.id}`;
  let http: HttpTestingController;
  let harness: RouterTestingHarness;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: 'studio', children: STORY_GRAPH_ROUTES }]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
  });
  afterEach(() => http.verify());

  async function open(scenes: Scene[] = [decision, ending], choices: Choice[] = [choice, branch]) {
    const page = await harness.navigateByUrl(
      `/studio/experiences/${experienceId}/graph`,
      StoryGraphPage,
    );
    http.expectOne(`${url}/story-graph`).flush({ startSceneId: null, scenes, choices });
    http.expectOne(url).flush({
      id: experienceId,
      title: 'A difficult promise',
      status: 'DRAFT',
      chapterCount: 1,
      characterCount: 0,
    });
    http.expectOne(`${url}/chapters`).flush([{ id: chapterId, title: 'Opening', position: 1 }]);
    http.expectOne(`${url}/characters`).flush([]);
    harness.detectChanges();
    return page;
  }

  it('keeps a graph with no start and an incomplete choice editable and opens the offending choice', async () => {
    const page = await open();
    const root = harness.routeNativeElement!;
    expect(root.querySelectorAll('.scene')).toHaveLength(2);
    expect(root.querySelectorAll('.edges > path.branch')).toHaveLength(1);
    page.validate();
    http.expectOne({ method: 'POST', url: `${url}/story-graph/validate` }).flush({
      ready: false,
      issues: [
        {
          code: 'MISSING_CHOICE_DESTINATION',
          sceneId: decision.id,
          relatedId: choice.id,
          message: 'Connect this choice to a destination scene.',
        },
      ],
    });
    harness.detectChanges();
    root.querySelector<HTMLButtonElement>('.validation button')!.click();
    harness.detectChanges();
    expect(root.querySelector<HTMLInputElement>('#graph-choice-label')?.value).toBe('Wait');
    page.choiceForm.controls.destinationSceneId.setValue(ending.id);
    page.saveChoice();
    const request = http.expectOne({ method: 'PUT', url: `${decisionUrl}/choices/${choice.id}` });
    expect(request.request.body).toEqual({
      label: 'Wait',
      position: 3,
      destinationSceneId: ending.id,
    });
    request.flush({ ...choice, destinationSceneId: ending.id });
    harness.detectChanges();
    expect(root.querySelectorAll('.edges > path.branch')).toHaveLength(2);
    expect(root.querySelector('a[href$="/scenes/' + decision.id + '"]')).not.toBeNull();
  });

  it('creates an unconnected scene before the writer has chosen a start scene', async () => {
    const page = await open([], []);
    page.addScene();
    page.sceneForm.controls.title.setValue('  A new scene  ');
    page.saveScene();
    const request = http.expectOne({ method: 'POST', url: `${url}/scenes` });
    expect(request.request.body).toEqual({
      chapterId,
      title: 'A new scene',
      type: 'NARRATIVE',
      nextSceneId: null,
      appearance: null,
      positionX: 32,
      positionY: 30,
    });
    request.flush({ id: decision.id, experienceId, ...request.request.body });
    page.setStart(decision.id);
    const start = http.expectOne({ method: 'PUT', url: `${url}/story-graph/start-scene` });
    expect(start.request.body).toEqual({ startSceneId: decision.id });
    start.flush({ experienceId, startSceneId: decision.id });
    harness.detectChanges();
    expect(
      harness.routeNativeElement!.querySelector<HTMLSelectElement>('#graph-start')?.value,
    ).toBe(decision.id);
  });

  it('saves moved coordinates with the latest appearance and default edge, and rolls back on failure', async () => {
    const narrative: Scene = { ...decision, type: 'NARRATIVE' };
    const page = await open([narrative, ending], []);
    page.select(narrative.id);
    const point = { positionX: -120, positionY: 70 };
    page.moveScene(narrative.id, point);
    const fresh = {
      ...narrative,
      appearance: { backgroundColor: '#161719' },
      nextSceneId: ending.id,
    };
    http.expectOne({ method: 'GET', url: decisionUrl }).flush(fresh);
    const save = http.expectOne({ method: 'PUT', url: decisionUrl });
    expect(save.request.body).toEqual({
      ...point,
      chapterId,
      title: narrative.title,
      type: 'NARRATIVE',
      appearance: fresh.appearance,
      nextSceneId: ending.id,
    });
    save.flush({ detail: 'Scene was updated elsewhere.' }, { status: 409, statusText: 'Conflict' });
    expect(page.selected()?.positionX).toBe(narrative.positionX);
    expect(page.error()).toBe('Scene was updated elsewhere.');
    page.moveScene(narrative.id, point);
    http.expectOne({ method: 'GET', url: decisionUrl }).flush(fresh);
    http.expectOne({ method: 'PUT', url: decisionUrl }).flush({ ...fresh, ...point });
    expect(page.selected()?.positionX).toBe(point.positionX);
  });

  it('updates title and chapter without overwriting fresh coordinates, and clears the default for an ending', async () => {
    const narrative: Scene = { ...decision, type: 'NARRATIVE', nextSceneId: ending.id };
    const page = await open([narrative, ending], []);
    page.select(narrative.id);
    const movedChapter = '88888888-8888-4888-8888-888888888888';
    const { chapterId, title, type } = page.sceneForm.controls;
    chapterId.setValue(movedChapter);
    chapterId.markAsDirty();
    title.setValue('A final word');
    title.markAsDirty();
    type.setValue('ENDING');
    type.markAsDirty();
    page.saveScene();
    const fresh = { ...narrative, positionX: 1234, positionY: 567 };
    http.expectOne({ method: 'GET', url: decisionUrl }).flush(fresh);
    const request = http.expectOne({ method: 'PUT', url: decisionUrl });
    expect(request.request.body).toEqual({
      chapterId: movedChapter,
      title: 'A final word',
      type: 'ENDING',
      positionX: 1234,
      positionY: 567,
      appearance: null,
      nextSceneId: null,
    });
    request.flush({ id: narrative.id, experienceId, ...request.request.body });
    expect(page.selected()?.title).toBe('A final word');
    expect(page.edges()).toEqual([]);
  });

  it('uses all IDs to reorder and appends after the highest position rather than the count', async () => {
    const page = await open();
    page.select(decision.id);
    page.editChoice('new');
    page.choiceForm.controls.label.setValue('Try again');
    page.saveChoice();
    const add = http.expectOne({ method: 'POST', url: `${decisionUrl}/choices` });
    expect(add.request.body).toEqual({ label: 'Try again', destinationSceneId: null, position: 8 });
    const third = { ...choice, ...add.request.body, id: '77777777-7777-4777-8777-777777777777' };
    add.flush(third);
    page.reorderChoice(2, -1);
    const reorder = http.expectOne({ method: 'PUT', url: `${decisionUrl}/choices/order` });
    expect(reorder.request.body).toEqual({ ids: [choice.id, third.id, branch.id] });
    reorder.flush([choice, third, branch].map((item, index) => ({ ...item, position: index + 1 })));
    expect(page.choices().map((item) => item.id)).toEqual([choice.id, third.id, branch.id]);
  });

  it('explains incoming links and clears local start configuration after a successful deletion', async () => {
    const page = await open();
    page.select(ending.id);
    harness.detectChanges();
    const root = harness.routeNativeElement!;
    expect(root.textContent).toContain('Disconnect incoming links');
    expect(root.querySelector<HTMLButtonElement>('.inspector .btn-danger')?.disabled).toBe(true);
    page.select(decision.id);
    page.confirmRemoval(branch);
    page.remove();
    http.expectOne({ method: 'DELETE', url: `${decisionUrl}/choices/${branch.id}` }).flush(null);
    page.setStart(ending.id);
    http
      .expectOne({ method: 'PUT', url: `${url}/story-graph/start-scene` })
      .flush({ startSceneId: ending.id });
    page.select(ending.id);
    page.confirmRemoval(ending);
    page.remove();
    http.expectOne({ method: 'DELETE', url: `${url}/scenes/${ending.id}` }).flush(null);
    expect(page.graph()?.startSceneId).toBeNull();
    expect(page.byId().has(ending.id)).toBe(false);
  });
});
